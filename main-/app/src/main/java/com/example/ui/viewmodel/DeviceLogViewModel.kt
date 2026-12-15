package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DeviceRepository
import com.example.data.model.DateUtils
import com.example.data.model.Device
import com.example.data.model.DeviceCategory
import com.example.data.model.MaintenanceStatus
import com.example.data.model.UserSettings
import com.example.data.model.WarrantyStatus
import com.example.data.toFriendlyMessage
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.ArabicStrings
import com.example.ui.state.AlertItem
import com.example.ui.state.AlertKind
import com.example.ui.state.DashboardSummary
import com.example.ui.state.HomeFilterState
import com.example.ui.state.QuickStatusFilter
import com.example.ui.state.UiState
import com.example.ui.state.matchesFilters
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DeviceLogViewModel(
    private val repository: DeviceRepository,
    val currentUserId: String
) : ViewModel() {

    private var activeStrings: AppStrings = ArabicStrings

    fun updateStrings(strings: AppStrings) {
        activeStrings = strings
    }

    private val _filterState = MutableStateFlow(HomeFilterState())
    val filterState: StateFlow<HomeFilterState> = _filterState.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val settingsState: StateFlow<UserSettings> = repository.observeSettings(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing settings", firestoreError ?: error)
            emit(UserSettings(userId = currentUserId))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UserSettings(userId = currentUserId)
        )

    val devicesState: StateFlow<UiState<List<Device>>> = repository.observeDevices(currentUserId)
        .map<List<Device>, UiState<List<Device>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing devices", rootError)
            emit(UiState.Error(rootError.toFriendlyMessage(activeStrings, activeStrings.errLoadDevices)))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val filteredDevices: StateFlow<UiState<List<Device>>> = combine(
        devicesState,
        filterState,
        settingsState
    ) { state, filter, settings ->
        when (state) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> state
            is UiState.Success -> UiState.Success(
                state.data.filter {
                    it.matchesFilters(
                        filter = filter,
                        warrantyAlertDays = settings.warrantyAlertDays.toInt(),
                        maintenanceAlertDays = settings.maintenanceAlertDays.toInt()
                    )
                }
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    val summaryState: StateFlow<DashboardSummary> = combine(
        devicesState,
        settingsState
    ) { state, settings ->
        val devices = (state as? UiState.Success)?.data ?: return@combine DashboardSummary()
        val wThreshold = settings.warrantyAlertDays.toInt()
        val mThreshold = settings.maintenanceAlertDays.toInt()
        val today = DateUtils.todayEpochDay()
        DashboardSummary(
            totalDevices = devices.size,
            activeWarranties = devices.count { it.warrantyStatus(wThreshold, today) == WarrantyStatus.ACTIVE },
            expiringWarranties = devices.count {
                it.warrantyStatus(wThreshold, today) == WarrantyStatus.EXPIRING_SOON
            },
            maintenanceDueCount = devices.count {
                val ms = it.maintenanceStatus(mThreshold, today)
                ms == MaintenanceStatus.DUE_SOON || ms == MaintenanceStatus.OVERDUE
            },
            totalPurchaseValue = devices.sumOf { it.purchasePrice },
            totalRepairSpend = devices.sumOf { it.totalRepairCost }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DashboardSummary()
    )

    val alertsState: StateFlow<List<AlertItem>> = combine(
        devicesState,
        settingsState
    ) { state, settings ->
        val devices = (state as? UiState.Success)?.data ?: return@combine emptyList()
        val wThreshold = settings.warrantyAlertDays.toInt()
        val mThreshold = settings.maintenanceAlertDays.toInt()
        val today = DateUtils.todayEpochDay()
        val alerts = mutableListOf<AlertItem>()

        devices.forEach { device ->
            val wDays = device.warrantyDaysRemaining(today)
            val wExpiry = device.warrantyExpiryEpochDay()
            if (wDays != null && wExpiry != null) {
                when (device.warrantyStatus(wThreshold, today)) {
                    WarrantyStatus.EXPIRED -> alerts.add(
                        AlertItem(
                            id = "w_exp_${device.id}",
                            device = device,
                            kind = AlertKind.WARRANTY_EXPIRED,
                            daysRemaining = wDays,
                            targetEpochDay = wExpiry
                        )
                    )
                    WarrantyStatus.EXPIRING_SOON -> alerts.add(
                        AlertItem(
                            id = "w_soon_${device.id}",
                            device = device,
                            kind = AlertKind.WARRANTY_EXPIRING,
                            daysRemaining = wDays,
                            targetEpochDay = wExpiry
                        )
                    )
                    else -> Unit
                }
            }

            val mDays = device.maintenanceDaysRemaining(today)
            val mDue = device.nextMaintenanceEpochDay()
            if (mDays != null && mDue != null) {
                when (device.maintenanceStatus(mThreshold, today)) {
                    MaintenanceStatus.OVERDUE -> alerts.add(
                        AlertItem(
                            id = "m_over_${device.id}",
                            device = device,
                            kind = AlertKind.MAINTENANCE_OVERDUE,
                            daysRemaining = mDays,
                            targetEpochDay = mDue
                        )
                    )
                    MaintenanceStatus.DUE_SOON -> alerts.add(
                        AlertItem(
                            id = "m_soon_${device.id}",
                            device = device,
                            kind = AlertKind.MAINTENANCE_DUE,
                            daysRemaining = mDays,
                            targetEpochDay = mDue
                        )
                    )
                    else -> Unit
                }
            }
        }
        alerts.sortedBy { it.daysRemaining }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    fun updateSearchQuery(query: String) {
        _filterState.value = _filterState.value.copy(searchQuery = query)
    }

    fun selectCategory(category: DeviceCategory?) {
        val current = _filterState.value.selectedCategory
        _filterState.value = _filterState.value.copy(
            selectedCategory = if (current == category) null else category
        )
    }

    fun selectStatusFilter(status: QuickStatusFilter) {
        _filterState.value = _filterState.value.copy(statusFilter = status)
    }

    fun clearFilters() {
        _filterState.value = HomeFilterState()
    }

    fun createDevice(device: Device, onCreated: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.createDevice(device)
            _isSaving.value = false
            result.onSuccess { newId ->
                _messages.tryEmit(activeStrings.msgDeviceAdded(device.name.trim()))
                onCreated(newId)
            }.onFailure { err ->
                _messages.tryEmit(err.toFriendlyMessage(activeStrings, activeStrings.errSaveDevice))
            }
        }
    }

    fun updateDevice(device: Device, onUpdated: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateDevice(device)
            _isSaving.value = false
            result.onSuccess {
                _messages.tryEmit(activeStrings.msgDeviceUpdated)
                onUpdated()
            }.onFailure { err ->
                _messages.tryEmit(err.toFriendlyMessage(activeStrings, activeStrings.errUpdateDevice))
            }
        }
    }

    fun deleteDevice(device: Device, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.deleteDevice(device.id)
            result.onSuccess {
                _messages.tryEmit(activeStrings.msgDeviceDeleted(device.name))
                onDeleted()
            }.onFailure { err ->
                _messages.tryEmit(err.toFriendlyMessage(activeStrings, activeStrings.errDeleteDevice))
            }
        }
    }

    fun completeMaintenance(device: Device, notes: String, cost: Double, epochDay: Long = DateUtils.todayEpochDay()) {
        viewModelScope.launch {
            val result = repository.completePeriodicMaintenance(device, epochDay, notes, cost)
            result.onSuccess {
                _messages.tryEmit(activeStrings.msgMaintenanceLogged)
            }.onFailure { err ->
                _messages.tryEmit(err.toFriendlyMessage(activeStrings, activeStrings.errSaveMaintenance))
            }
        }
    }

    fun saveSettings(
        warrantyAlertDays: Int,
        maintenanceAlertDays: Int,
        notificationsEnabled: Boolean
    ) {
        viewModelScope.launch {
            val result = repository.saveSettings(
                userId = currentUserId,
                warrantyAlertDays = warrantyAlertDays,
                maintenanceAlertDays = maintenanceAlertDays,
                notificationsEnabled = notificationsEnabled
            )
            result.onSuccess {
                _messages.tryEmit(activeStrings.msgSettingsSaved)
            }.onFailure { err ->
                _messages.tryEmit(err.toFriendlyMessage(activeStrings, activeStrings.errSaveSettings))
            }
        }
    }

    fun emitMessage(message: String) {
        _messages.tryEmit(message)
    }

    private companion object {
        const val TAG = "DeviceLogVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}

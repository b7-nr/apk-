package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DeviceRepository
import com.example.data.model.Device
import com.example.data.model.RepairLog
import com.example.data.model.TechNote
import com.example.data.toFriendlyMessage
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.ArabicStrings
import com.example.ui.state.UiState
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DeviceDetailViewModel(
    private val repository: DeviceRepository,
    val currentUserId: String,
    val deviceId: String
) : ViewModel() {

    private var activeStrings: AppStrings = ArabicStrings

    fun updateStrings(strings: AppStrings) {
        activeStrings = strings
    }

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val deviceState: StateFlow<UiState<Device?>> = repository.observeDevice(currentUserId, deviceId)
        .map<Device?, UiState<Device?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing device $deviceId", rootError)
            emit(UiState.Error(rootError.toFriendlyMessage(activeStrings, activeStrings.errLoadDevice)))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val repairsState: StateFlow<UiState<List<RepairLog>>> = repository.observeRepairs(currentUserId, deviceId)
        .map<List<RepairLog>, UiState<List<RepairLog>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing repairs for $deviceId", rootError)
            emit(UiState.Error(rootError.toFriendlyMessage(activeStrings, activeStrings.errLoadRepairs)))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val notesState: StateFlow<UiState<List<TechNote>>> = repository.observeNotes(currentUserId, deviceId)
        .map<List<TechNote>, UiState<List<TechNote>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing notes for $deviceId", rootError)
            emit(UiState.Error(rootError.toFriendlyMessage(activeStrings, activeStrings.errLoadNotes)))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    fun saveRepair(log: RepairLog, existingLog: RepairLog?, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (existingLog == null) {
                repository.addRepairLog(deviceId, log)
            } else {
                repository.updateRepairLog(deviceId, existingLog.cost, log.copy(id = existingLog.id))
            }
            _isSaving.value = false
            result.onSuccess {
                _messages.tryEmit(if (existingLog == null) activeStrings.msgRepairAdded else activeStrings.msgRepairUpdated)
                onDone()
            }.onFailure { err ->
                _messages.tryEmit(err.toFriendlyMessage(activeStrings, activeStrings.errSaveRepair))
            }
        }
    }

    fun deleteRepair(log: RepairLog, currentCount: Long, currentTotalCost: Double) {
        viewModelScope.launch {
            val result = repository.deleteRepairLog(deviceId, log, currentCount, currentTotalCost)
            result.onSuccess {
                _messages.tryEmit(activeStrings.msgRepairDeleted)
            }.onFailure { err ->
                _messages.tryEmit(err.toFriendlyMessage(activeStrings, activeStrings.errDeleteRepair))
            }
        }
    }

    fun saveNote(note: TechNote, existingNote: TechNote?, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (existingNote == null) {
                repository.addTechNote(deviceId, note)
            } else {
                repository.updateTechNote(deviceId, note.copy(id = existingNote.id))
            }
            _isSaving.value = false
            result.onSuccess {
                _messages.tryEmit(if (existingNote == null) activeStrings.msgNoteAdded else activeStrings.msgNoteUpdated)
                onDone()
            }.onFailure { err ->
                _messages.tryEmit(err.toFriendlyMessage(activeStrings, activeStrings.errSaveNote))
            }
        }
    }

    fun deleteNote(noteId: String, currentCount: Long) {
        viewModelScope.launch {
            val result = repository.deleteTechNote(deviceId, noteId, currentCount)
            result.onSuccess {
                _messages.tryEmit(activeStrings.msgNoteDeleted)
            }.onFailure { err ->
                _messages.tryEmit(err.toFriendlyMessage(activeStrings, activeStrings.errDeleteNote))
            }
        }
    }

    fun updatePhoto(isReceipt: Boolean, fileName: String) {
        viewModelScope.launch {
            val result = repository.updateDevicePhoto(deviceId, isReceipt, fileName)
            result.onSuccess {
                val msg = when {
                    fileName.isBlank() && isReceipt -> activeStrings.msgReceiptRemoved
                    fileName.isBlank() -> activeStrings.msgBarcodeRemoved
                    isReceipt -> activeStrings.msgReceiptSaved
                    else -> activeStrings.msgBarcodeSaved
                }
                _messages.tryEmit(msg)
            }.onFailure { err ->
                _messages.tryEmit(err.toFriendlyMessage(activeStrings, activeStrings.errUpdatePhoto))
            }
        }
    }

    fun updateDevice(device: Device, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateDevice(device)
            _isSaving.value = false
            result.onSuccess {
                _messages.tryEmit(activeStrings.msgDeviceUpdated)
                onDone()
            }.onFailure { err ->
                _messages.tryEmit(err.toFriendlyMessage(activeStrings, activeStrings.errUpdateDevice))
            }
        }
    }

    fun deleteDevice(device: Device, onDeleted: () -> Unit) {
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

    fun completeMaintenance(device: Device, notes: String, cost: Double, epochDay: Long) {
        viewModelScope.launch {
            val result = repository.completePeriodicMaintenance(device, epochDay, notes, cost)
            result.onSuccess {
                _messages.tryEmit(activeStrings.msgMaintenanceLogged)
            }.onFailure { err ->
                _messages.tryEmit(err.toFriendlyMessage(activeStrings, activeStrings.errSaveMaintenance))
            }
        }
    }

    fun emitMessage(message: String) {
        _messages.tryEmit(message)
    }

    private companion object {
        const val TAG = "DeviceDetailVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}

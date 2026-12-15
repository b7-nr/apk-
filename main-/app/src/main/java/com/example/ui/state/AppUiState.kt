package com.example.ui.state

import com.example.data.model.Device
import com.example.data.model.DeviceCategory
import com.example.data.model.MaintenanceStatus
import com.example.data.model.WarrantyStatus
import com.example.ui.i18n.EnglishStrings

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class MainTab {
    DEVICES,
    ALERTS,
    SETTINGS
}

enum class QuickStatusFilter(val labelAr: String) {
    ALL("الكل"),
    ACTIVE_WARRANTY("تحت الضمان"),
    EXPIRING_SOON("ضمان قريب"),
    MAINTENANCE_DUE("صيانة مستحقة"),
    EXPIRED("منتهي الضمان")
}

data class DashboardSummary(
    val totalDevices: Int = 0,
    val activeWarranties: Int = 0,
    val expiringWarranties: Int = 0,
    val maintenanceDueCount: Int = 0,
    val totalPurchaseValue: Double = 0.0,
    val totalRepairSpend: Double = 0.0
)

enum class AlertKind {
    WARRANTY_EXPIRED,
    WARRANTY_EXPIRING,
    MAINTENANCE_OVERDUE,
    MAINTENANCE_DUE
}

data class AlertItem(
    val id: String,
    val device: Device,
    val kind: AlertKind,
    val daysRemaining: Long,
    val targetEpochDay: Long
)

data class HomeFilterState(
    val searchQuery: String = "",
    val selectedCategory: DeviceCategory? = null,
    val statusFilter: QuickStatusFilter = QuickStatusFilter.ALL
)

fun Device.matchesFilters(
    filter: HomeFilterState,
    warrantyAlertDays: Int,
    maintenanceAlertDays: Int
): Boolean {
    if (filter.selectedCategory != null && categoryEnum != filter.selectedCategory) return false

    val statusMatch = when (filter.statusFilter) {
        QuickStatusFilter.ALL -> true
        QuickStatusFilter.ACTIVE_WARRANTY ->
            warrantyStatus(warrantyAlertDays) == WarrantyStatus.ACTIVE
        QuickStatusFilter.EXPIRING_SOON ->
            warrantyStatus(warrantyAlertDays) == WarrantyStatus.EXPIRING_SOON
        QuickStatusFilter.MAINTENANCE_DUE -> {
            val ms = maintenanceStatus(maintenanceAlertDays)
            ms == MaintenanceStatus.DUE_SOON || ms == MaintenanceStatus.OVERDUE
        }
        QuickStatusFilter.EXPIRED ->
            warrantyStatus(warrantyAlertDays) == WarrantyStatus.EXPIRED
    }
    if (!statusMatch) return false

    val q = filter.searchQuery.trim().lowercase()
    if (q.isEmpty()) return true
    return name.lowercase().contains(q) ||
        brand.lowercase().contains(q) ||
        model.lowercase().contains(q) ||
        serialNumber.lowercase().contains(q) ||
        barcode.lowercase().contains(q) ||
        location.lowercase().contains(q) ||
        categoryEnum.labelAr.contains(q) ||
        EnglishStrings.categoryLabelOf(categoryEnum).lowercase().contains(q)
}

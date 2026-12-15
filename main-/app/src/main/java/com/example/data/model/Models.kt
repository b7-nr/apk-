package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.ceil

data class QuickDateLabels(
    val formatDaysDelta: (Long) -> String,
    val formatMaintenanceDelta: (Long) -> String,
    val formatInterval: (Long) -> String
)

enum class DeviceCategory(val labelAr: String) {
    APPLIANCE("أجهزة منزلية"),
    NETWORK("راوترات وشبكات"),
    SMART_HOME("تحكم ذكي"),
    PHONE_PC("هواتف وحواسيب"),
    EQUIPMENT("معدات وأدوات"),
    OTHER("أخرى");

    companion object {
        fun fromRaw(raw: String): DeviceCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class RepairEntryType(val labelAr: String) {
    FAULT("عطل"),
    REPAIR("إصلاح"),
    PART_CHANGE("استبدال قطعة"),
    MAINTENANCE("صيانة دورية"),
    MODIFICATION("تعديل / ترقية");

    companion object {
        fun fromRaw(raw: String): RepairEntryType =
            entries.firstOrNull { it.name == raw } ?: REPAIR
    }
}

enum class NoteType(val labelAr: String) {
    NETWORK("إعدادات شبكة"),
    FACTORY_RESET("ضبط مصنعي"),
    MAINTENANCE("صيانة دورية"),
    CONFIG("ضبط وإعدادات"),
    GENERAL("ملاحظة عامة");

    companion object {
        fun fromRaw(raw: String): NoteType =
            entries.firstOrNull { it.name == raw } ?: GENERAL
    }
}

enum class WarrantyStatus {
    NO_WARRANTY,
    ACTIVE,
    EXPIRING_SOON,
    EXPIRED
}

enum class MaintenanceStatus {
    NONE,
    UPCOMING,
    DUE_SOON,
    OVERDUE
}

@Keep
@IgnoreExtraProperties
data class UserSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val warrantyAlertDays: Long = 30L,
    val maintenanceAlertDays: Long = 7L,
    val notificationsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Device(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = DeviceCategory.OTHER.name,
    val brand: String = "",
    val model: String = "",
    val serialNumber: String = "",
    val barcode: String = "",
    val location: String = "",
    val storeName: String = "",
    val purchaseDateEpochDay: Long = DateUtils.todayEpochDay(),
    val warrantyMonths: Long = 12L,
    val purchasePrice: Double = 0.0,
    val maintenanceIntervalDays: Long = 0L,
    val lastMaintenanceEpochDay: Long? = null,
    val receiptFileName: String = "",
    val barcodeFileName: String = "",
    val summary: String = "",
    val repairsCount: Long = 0L,
    val notesCount: Long = 0L,
    val totalRepairCost: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: DeviceCategory
        get() = DeviceCategory.fromRaw(category)

    fun warrantyExpiryEpochDay(): Long? {
        if (warrantyMonths <= 0L) return null
        return DateUtils.addMonths(purchaseDateEpochDay, warrantyMonths.toInt())
    }

    fun warrantyDaysRemaining(today: Long = DateUtils.todayEpochDay()): Long? {
        val expiry = warrantyExpiryEpochDay() ?: return null
        return expiry - today
    }

    fun warrantyStatus(
        alertThresholdDays: Int,
        today: Long = DateUtils.todayEpochDay()
    ): WarrantyStatus {
        val remaining = warrantyDaysRemaining(today) ?: return WarrantyStatus.NO_WARRANTY
        return when {
            remaining < 0 -> WarrantyStatus.EXPIRED
            remaining <= alertThresholdDays -> WarrantyStatus.EXPIRING_SOON
            else -> WarrantyStatus.ACTIVE
        }
    }

    fun warrantyProgress(today: Long = DateUtils.todayEpochDay()): Float {
        val expiry = warrantyExpiryEpochDay() ?: return 0f
        val totalDays = (expiry - purchaseDateEpochDay).coerceAtLeast(1L)
        val elapsed = (today - purchaseDateEpochDay).coerceIn(0L, totalDays)
        return (1f - elapsed.toFloat() / totalDays.toFloat()).coerceIn(0f, 1f)
    }

    fun nextMaintenanceEpochDay(): Long? {
        if (maintenanceIntervalDays <= 0L) return null
        val anchor = lastMaintenanceEpochDay ?: purchaseDateEpochDay
        return anchor + maintenanceIntervalDays
    }

    fun maintenanceDaysRemaining(today: Long = DateUtils.todayEpochDay()): Long? {
        val next = nextMaintenanceEpochDay() ?: return null
        return next - today
    }

    fun maintenanceStatus(
        alertThresholdDays: Int,
        today: Long = DateUtils.todayEpochDay()
    ): MaintenanceStatus {
        val remaining = maintenanceDaysRemaining(today) ?: return MaintenanceStatus.NONE
        return when {
            remaining < 0 -> MaintenanceStatus.OVERDUE
            remaining <= alertThresholdDays -> MaintenanceStatus.DUE_SOON
            else -> MaintenanceStatus.UPCOMING
        }
    }
}

@Keep
@IgnoreExtraProperties
data class RepairLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceId: String = "",
    val title: String = "",
    val entryType: String = RepairEntryType.REPAIR.name,
    val eventEpochDay: Long = DateUtils.todayEpochDay(),
    val cost: Double = 0.0,
    val technician: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val entryTypeEnum: RepairEntryType
        get() = RepairEntryType.fromRaw(entryType)
}

@Keep
@IgnoreExtraProperties
data class TechNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceId: String = "",
    val title: String = "",
    val noteType: String = NoteType.GENERAL.name,
    val content: String = "",
    val quickValue: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val noteTypeEnum: NoteType
        get() = NoteType.fromRaw(noteType)
}

/**
 * Timezone-safe UTC epoch-day date helpers compatible with minSdk 24 (no java.time desugaring needed).
 */
object DateUtils {
    private const val MILLIS_PER_DAY = 86_400_000L

    private fun utcCalendar(): Calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"))

    fun todayEpochDay(): Long {
        val local = Calendar.getInstance()
        return ymdToEpochDay(
            local.get(Calendar.YEAR),
            local.get(Calendar.MONTH) + 1,
            local.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun ymdToEpochDay(year: Int, month1Based: Int, dayOfMonth: Int): Long {
        val cal = utcCalendar()
        cal.clear()
        cal.set(year, month1Based - 1, dayOfMonth, 0, 0, 0)
        return Math.floorDiv(cal.timeInMillis, MILLIS_PER_DAY)
    }

    fun epochDayToMillis(epochDay: Long): Long = epochDay * MILLIS_PER_DAY

    fun millisToEpochDay(utcMillis: Long): Long {
        val cal = utcCalendar()
        cal.timeInMillis = utcMillis
        return ymdToEpochDay(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun addMonths(epochDay: Long, months: Int): Long {
        val cal = utcCalendar()
        cal.timeInMillis = epochDayToMillis(epochDay)
        cal.add(Calendar.MONTH, months)
        return ymdToEpochDay(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun formatDate(epochDay: Long): String {
        val cal = utcCalendar()
        cal.timeInMillis = epochDayToMillis(epochDay)
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d/%02d/%02d", y, m, d)
    }

    fun formatCurrency(amount: Double): String {
        if (amount <= 0.0) return "—"
        return if (amount % 1.0 == 0.0) {
            String.format(Locale.US, "%,.0f ر.س", amount)
        } else {
            String.format(Locale.US, "%,.2f ر.س", amount)
        }
    }

    fun formatDaysDelta(days: Long): String = when {
        days < 0 -> {
            val abs = -days
            when {
                abs >= 365 -> "منتهي منذ ${ceil(abs / 30.0).toInt()} شهر"
                abs >= 30 -> "منتهي منذ ${abs / 30} شهر"
                abs == 1L -> "منتهي منذ يوم"
                abs == 2L -> "منتهي منذ يومين"
                else -> "منتهي منذ $abs يوم"
            }
        }
        days == 0L -> "اليوم"
        days == 1L -> "غداً"
        days == 2L -> "بعد يومين"
        days >= 365 -> "متبقٍ ${days / 365} سنة و${(days % 365) / 30} شهر"
        days >= 60 -> "متبقٍ ${days / 30} شهر"
        else -> "متبقٍ $days يوم"
    }

    fun formatMaintenanceDelta(days: Long): String = when {
        days < 0 -> {
            val abs = -days
            when (abs) {
                1L -> "متأخر يوم واحد"
                2L -> "متأخر يومين"
                else -> "متأخر $abs يوم"
            }
        }
        days == 0L -> "مستحقة اليوم"
        days == 1L -> "مستحقة غداً"
        days == 2L -> "بعد يومين"
        days >= 60 -> "خلال ${days / 30} شهر"
        else -> "خلال $days يوم"
    }

    fun formatInterval(days: Long): String = when {
        days <= 0L -> "بدون صيانة دورية"
        days == 30L -> "شهرياً"
        days == 60L -> "كل شهرين"
        days == 90L -> "كل 3 أشهر"
        days == 180L -> "كل 6 أشهر"
        days == 365L -> "سنوياً"
        days % 30L == 0L -> "كل ${days / 30L} أشهر"
        else -> "كل $days يوم"
    }
}

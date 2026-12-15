package com.example.data

import android.content.Context
import com.example.R
import com.example.data.model.Device
import com.example.data.model.RepairEntryType
import com.example.data.model.RepairLog
import com.example.data.model.TechNote
import com.example.data.model.UserSettings
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Single repository backing devices, fault/repair logs, technical notes, and user reminder settings.
 * Always connects to the provisioned named database ID (`R.string.firestore_database_id`).
 */
class DeviceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun devicesCollection(uid: String) =
        db.collection("users").document(uid).collection("devices")

    private fun settingsDocument(uid: String) =
        db.collection("users").document(uid).collection("profile").document("settings")

    private fun <T> Flow<T>.logAndRethrow(
        uid: String,
        operationType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    fun observeDevices(userId: String): Flow<List<Device>> = flow {
        val path = "users/$userId/devices"
        emitAll(
            devicesCollection(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Device::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeDevice(userId: String, deviceId: String): Flow<Device?> = flow {
        val path = "users/$userId/devices/$deviceId"
        emitAll(
            devicesCollection(userId).document(deviceId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(Device::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logAndRethrow(userId, OperationType.GET, path)
        )
    }

    fun observeRepairs(userId: String, deviceId: String): Flow<List<RepairLog>> = flow {
        val path = "users/$userId/devices/$deviceId/repairs"
        emitAll(
            devicesCollection(userId).document(deviceId).collection("repairs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(RepairLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<RepairLog> { it.eventEpochDay }
                                .thenByDescending { it.createdAt?.seconds ?: 0L }
                        )
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeNotes(userId: String, deviceId: String): Flow<List<TechNote>> = flow {
        val path = "users/$userId/devices/$deviceId/notes"
        emitAll(
            devicesCollection(userId).document(deviceId).collection("notes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(TechNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(userId, OperationType.LIST, path)
        )
    }

    fun observeSettings(userId: String): Flow<UserSettings> = flow {
        val path = "users/$userId/profile/settings"
        emitAll(
            settingsDocument(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: UserSettings(userId = userId)
                }
                .logAndRethrow(userId, OperationType.GET, path)
        )
    }

    suspend fun saveSettings(
        userId: String,
        warrantyAlertDays: Int,
        maintenanceAlertDays: Int,
        notificationsEnabled: Boolean
    ): Result<Unit> {
        val path = "users/$userId/profile/settings"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val safeWarranty = warrantyAlertDays.coerceIn(1, 365).toLong()
            val safeMaintenance = maintenanceAlertDays.coerceIn(1, 180).toLong()
            val ref = settingsDocument(uid)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "warrantyAlertDays" to safeWarranty,
                        "maintenanceAlertDays" to safeMaintenance,
                        "notificationsEnabled" to notificationsEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "warrantyAlertDays" to safeWarranty,
                        "maintenanceAlertDays" to safeMaintenance,
                        "notificationsEnabled" to notificationsEnabled,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createDevice(device: Device): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/devices"
        return try {
            val uid = requireUserId()
            val trimmedName = device.name.trim()
            require(trimmedName.isNotEmpty() && trimmedName.length <= 100) {
                "اسم الجهاز مطلوب (حتى 100 حرف)."
            }
            val ref = devicesCollection(uid).document()
            docPath = ref.path
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "name" to trimmedName,
                "category" to device.category,
                "brand" to device.brand.trim().take(60),
                "model" to device.model.trim().take(80),
                "serialNumber" to device.serialNumber.trim().take(80),
                "barcode" to device.barcode.trim().take(80),
                "location" to device.location.trim().take(60),
                "storeName" to device.storeName.trim().take(80),
                "purchaseDateEpochDay" to device.purchaseDateEpochDay.coerceIn(0L, 100000L),
                "warrantyMonths" to device.warrantyMonths.coerceIn(0L, 240L),
                "purchasePrice" to device.purchasePrice.coerceIn(0.0, 10_000_000.0),
                "maintenanceIntervalDays" to device.maintenanceIntervalDays.coerceIn(0L, 1825L),
                "lastMaintenanceEpochDay" to device.lastMaintenanceEpochDay?.coerceIn(0L, 100000L),
                "receiptFileName" to device.receiptFileName.trim().take(160),
                "barcodeFileName" to device.barcodeFileName.trim().take(160),
                "summary" to device.summary.trim().take(300),
                "repairsCount" to 0L,
                "notesCount" to 0L,
                "totalRepairCost" to 0.0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            @Suppress("UNCHECKED_CAST")
            ref.set(payload as Map<String, Any>).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateDevice(device: Device): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/devices/${device.id}"
        return try {
            val uid = requireUserId()
            require(device.id.isNotBlank()) { "معرّف الجهاز مفقود." }
            val trimmedName = device.name.trim()
            require(trimmedName.isNotEmpty() && trimmedName.length <= 100) {
                "اسم الجهاز مطلوب (حتى 100 حرف)."
            }
            val ref = devicesCollection(uid).document(device.id)
            docPath = ref.path
            val payload = mutableMapOf<String, Any?>(
                "name" to trimmedName,
                "category" to device.category,
                "brand" to device.brand.trim().take(60),
                "model" to device.model.trim().take(80),
                "serialNumber" to device.serialNumber.trim().take(80),
                "barcode" to device.barcode.trim().take(80),
                "location" to device.location.trim().take(60),
                "storeName" to device.storeName.trim().take(80),
                "purchaseDateEpochDay" to device.purchaseDateEpochDay.coerceIn(0L, 100000L),
                "warrantyMonths" to device.warrantyMonths.coerceIn(0L, 240L),
                "purchasePrice" to device.purchasePrice.coerceIn(0.0, 10_000_000.0),
                "maintenanceIntervalDays" to device.maintenanceIntervalDays.coerceIn(0L, 1825L),
                "lastMaintenanceEpochDay" to device.lastMaintenanceEpochDay?.coerceIn(0L, 100000L),
                "receiptFileName" to device.receiptFileName.trim().take(160),
                "barcodeFileName" to device.barcodeFileName.trim().take(160),
                "summary" to device.summary.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            @Suppress("UNCHECKED_CAST")
            ref.update(payload as Map<String, Any>).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateDevicePhoto(
        deviceId: String,
        isReceipt: Boolean,
        fileName: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/devices/$deviceId"
        return try {
            val uid = requireUserId()
            require(deviceId.isNotBlank())
            val ref = devicesCollection(uid).document(deviceId)
            docPath = ref.path
            val field = if (isReceipt) "receiptFileName" else "barcodeFileName"
            ref.update(
                mapOf(
                    field to fileName.trim().take(160),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDevice(deviceId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/devices/$deviceId"
        return try {
            val uid = requireUserId()
            require(deviceId.isNotBlank())
            val deviceRef = devicesCollection(uid).document(deviceId)
            docPath = deviceRef.path
            // Clean up subcollections first so no orphaned records remain
            val repairs = deviceRef.collection("repairs").get().await()
            val notes = deviceRef.collection("notes").get().await()
            val batch = db.batch()
            repairs.documents.forEach { batch.delete(it.reference) }
            notes.documents.forEach { batch.delete(it.reference) }
            batch.delete(deviceRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addRepairLog(deviceId: String, log: RepairLog, alsoUpdateLastMaintenance: Boolean = false): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/devices/$deviceId/repairs"
        return try {
            val uid = requireUserId()
            require(deviceId.isNotBlank())
            val trimmedTitle = log.title.trim()
            require(trimmedTitle.isNotEmpty() && trimmedTitle.length <= 120) {
                "عنوان السجل مطلوب."
            }
            val safeCost = log.cost.coerceIn(0.0, 10_000_000.0)
            val deviceRef = devicesCollection(uid).document(deviceId)
            val repairRef = deviceRef.collection("repairs").document()
            docPath = repairRef.path

            val repairPayload = mapOf(
                "userId" to uid,
                "deviceId" to deviceId,
                "title" to trimmedTitle,
                "entryType" to log.entryType,
                "eventEpochDay" to log.eventEpochDay.coerceIn(0L, 100000L),
                "cost" to safeCost,
                "technician" to log.technician.trim().take(80),
                "details" to log.details.trim().take(1000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val deviceUpdates = mutableMapOf<String, Any>(
                "repairsCount" to FieldValue.increment(1L),
                "totalRepairCost" to FieldValue.increment(safeCost),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (alsoUpdateLastMaintenance || log.entryType == RepairEntryType.MAINTENANCE.name) {
                deviceUpdates["lastMaintenanceEpochDay"] = log.eventEpochDay.coerceIn(0L, 100000L)
            }

            db.runBatch { batch ->
                batch.set(repairRef, repairPayload)
                batch.update(deviceRef, deviceUpdates)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateRepairLog(deviceId: String, oldCost: Double, log: RepairLog): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/devices/$deviceId/repairs/${log.id}"
        return try {
            val uid = requireUserId()
            require(deviceId.isNotBlank() && log.id.isNotBlank())
            val trimmedTitle = log.title.trim()
            require(trimmedTitle.isNotEmpty() && trimmedTitle.length <= 120)
            val safeCost = log.cost.coerceIn(0.0, 10_000_000.0)
            val costDelta = safeCost - oldCost.coerceAtLeast(0.0)

            val deviceRef = devicesCollection(uid).document(deviceId)
            val repairRef = deviceRef.collection("repairs").document(log.id)
            docPath = repairRef.path

            val repairPayload = mapOf(
                "title" to trimmedTitle,
                "entryType" to log.entryType,
                "eventEpochDay" to log.eventEpochDay.coerceIn(0L, 100000L),
                "cost" to safeCost,
                "technician" to log.technician.trim().take(80),
                "details" to log.details.trim().take(1000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.runBatch { batch ->
                batch.update(repairRef, repairPayload)
                if (costDelta != 0.0) {
                    batch.update(
                        deviceRef,
                        mapOf(
                            "totalRepairCost" to FieldValue.increment(costDelta),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRepairLog(deviceId: String, log: RepairLog, currentCount: Long, currentTotalCost: Double): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/devices/$deviceId/repairs/${log.id}"
        return try {
            val uid = requireUserId()
            val deviceRef = devicesCollection(uid).document(deviceId)
            val repairRef = deviceRef.collection("repairs").document(log.id)
            docPath = repairRef.path
            val nextCount = (currentCount - 1L).coerceAtLeast(0L)
            val nextTotal = (currentTotalCost - log.cost).coerceAtLeast(0.0)
            db.runBatch { batch ->
                batch.delete(repairRef)
                batch.update(
                    deviceRef,
                    mapOf(
                        "repairsCount" to nextCount,
                        "totalRepairCost" to nextTotal,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addTechNote(deviceId: String, note: TechNote): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/devices/$deviceId/notes"
        return try {
            val uid = requireUserId()
            require(deviceId.isNotBlank())
            val trimmedTitle = note.title.trim()
            require(trimmedTitle.isNotEmpty() && trimmedTitle.length <= 100) {
                "عنوان الملاحظة مطلوب."
            }
            val deviceRef = devicesCollection(uid).document(deviceId)
            val noteRef = deviceRef.collection("notes").document()
            docPath = noteRef.path
            val payload = mapOf(
                "userId" to uid,
                "deviceId" to deviceId,
                "title" to trimmedTitle,
                "noteType" to note.noteType,
                "content" to note.content.trim().take(1500),
                "quickValue" to note.quickValue.trim().take(200),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.runBatch { batch ->
                batch.set(noteRef, payload)
                batch.update(
                    deviceRef,
                    mapOf(
                        "notesCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTechNote(deviceId: String, note: TechNote): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/devices/$deviceId/notes/${note.id}"
        return try {
            val uid = requireUserId()
            require(deviceId.isNotBlank() && note.id.isNotBlank())
            val trimmedTitle = note.title.trim()
            require(trimmedTitle.isNotEmpty() && trimmedTitle.length <= 100)
            val noteRef = devicesCollection(uid).document(deviceId).collection("notes").document(note.id)
            docPath = noteRef.path
            noteRef.update(
                mapOf(
                    "title" to trimmedTitle,
                    "noteType" to note.noteType,
                    "content" to note.content.trim().take(1500),
                    "quickValue" to note.quickValue.trim().take(200),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTechNote(deviceId: String, noteId: String, currentCount: Long): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/devices/$deviceId/notes/$noteId"
        return try {
            val uid = requireUserId()
            val deviceRef = devicesCollection(uid).document(deviceId)
            val noteRef = deviceRef.collection("notes").document(noteId)
            docPath = noteRef.path
            val nextCount = (currentCount - 1L).coerceAtLeast(0L)
            db.runBatch { batch ->
                batch.delete(noteRef)
                batch.update(
                    deviceRef,
                    mapOf(
                        "notesCount" to nextCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun completePeriodicMaintenance(
        device: Device,
        completedEpochDay: Long,
        details: String,
        cost: Double
    ): Result<Unit> {
        val log = RepairLog(
            deviceId = device.id,
            title = "صيانة دورية: ${device.name}".take(120),
            entryType = RepairEntryType.MAINTENANCE.name,
            eventEpochDay = completedEpochDay,
            cost = cost.coerceAtLeast(0.0),
            details = details.ifBlank { "تم تنفيذ الصيانة الدورية المجدولة." }
        )
        return addRepairLog(device.id, log, alsoUpdateLastMaintenance = true)
    }
}

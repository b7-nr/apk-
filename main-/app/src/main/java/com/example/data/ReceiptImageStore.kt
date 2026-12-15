package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

/**
 * Persists receipt and barcode photos selected via Android Photo Picker into app-private storage.
 * Zero broad storage permissions required, and saved files remain readable after picker URI expires.
 */
object ReceiptImageStore {
    private const val DIR_NAME = "device_receipts"
    private const val MAX_DIMENSION = 1600

    private fun receiptsDir(context: Context): File =
        File(context.applicationContext.filesDir, DIR_NAME).apply { mkdirs() }

    suspend fun savePickedImage(
        context: Context,
        uri: Uri,
        deviceId: String,
        isReceipt: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val appContext = context.applicationContext
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: return@withContext Result.failure(IllegalStateException("تعذر قراءة الصورة."))

            val maxSide = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sampleSize = 1
            while (maxSide / sampleSize > MAX_DIMENSION) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return@withContext Result.failure(IllegalStateException("تعذر فك ترميز الصورة."))

            val kind = if (isReceipt) "receipt" else "barcode"
            val safeId = deviceId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val fileName = "${safeId}_${kind}_${System.currentTimeMillis()}.jpg"
            val target = File(receiptsDir(appContext), fileName)

            FileOutputStream(target).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            bitmap.recycle()
            Result.success(fileName)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun loadBitmap(context: Context, fileName: String, maxSize: Int = 1280): Bitmap? =
        withContext(Dispatchers.IO) {
            if (fileName.isBlank()) return@withContext null
            val safeName = File(fileName).name
            val file = File(receiptsDir(context), safeName)
            if (!file.exists()) return@withContext null
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                val maxSide = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
                var sample = 1
                while (maxSide / sample > maxSize) {
                    sample *= 2
                }
                BitmapFactory.decodeFile(
                    file.absolutePath,
                    BitmapFactory.Options().apply { inSampleSize = sample }
                )
            } catch (_: Exception) {
                null
            }
        }

    fun deleteFile(context: Context, fileName: String) {
        if (fileName.isBlank()) return
        val safeName = File(fileName).name
        runCatching {
            val file = File(receiptsDir(context), safeName)
            if (file.exists()) file.delete()
        }
    }
}

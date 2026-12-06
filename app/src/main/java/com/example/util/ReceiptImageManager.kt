package com.example.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Handles offline receipt image compression (max width 800px, JPEG 70% quality),
 * local internal file storage, Base64 encoding for JSON backups, and saving to Downloads/Pictures.
 */
object ReceiptImageManager {
    private const val RECEIPTS_DIR = "receipts"
    private const val MAX_WIDTH_PX = 800
    private const val JPEG_QUALITY = 70

    fun getReceiptsDir(context: Context): File {
        val dir = File(context.filesDir, RECEIPTS_DIR)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getReceiptFile(context: Context, fileName: String?): File? {
        if (fileName.isNullOrBlank()) return null
        val safeName = File(fileName).name
        val file = File(getReceiptsDir(context), safeName)
        return if (file.exists()) file else null
    }

    /**
     * Reads picked URI via ContentResolver (zero-permission Photo Picker), fixes EXIF orientation,
     * scales down to max width 800px, compresses as JPEG 70% quality, and writes to internal filesDir.
     */
    suspend fun compressAndSaveReceipt(context: Context, sourceUri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver

                // First pass: inspect bounds for memory-safe decoding
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(sourceUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                } ?: error("Unable to open image")

                val rawWidth = max(1, bounds.outWidth)
                var sampleSize = 1
                while (rawWidth / (sampleSize * 2) >= MAX_WIDTH_PX) {
                    sampleSize *= 2
                }

                // Read EXIF orientation if available
                val rotationDegrees = resolver.openInputStream(sourceUri)?.use { stream ->
                    runCatching {
                        val exif = ExifInterface(stream)
                        when (exif.getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL
                        )) {
                            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                            else -> 0f
                        }
                    }.getOrDefault(0f)
                } ?: 0f

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = resolver.openInputStream(sourceUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: error("Unable to decode image")

                val oriented = if (rotationDegrees != 0f) {
                    val matrix = Matrix().apply { postRotate(rotationDegrees) }
                    Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                        .also { if (it !== decoded) decoded.recycle() }
                } else {
                    decoded
                }

                val finalBitmap = if (oriented.width > MAX_WIDTH_PX) {
                    val ratio = MAX_WIDTH_PX.toFloat() / oriented.width.toFloat()
                    val targetHeight = max(1, (oriented.height * ratio).roundToInt())
                    Bitmap.createScaledBitmap(oriented, MAX_WIDTH_PX, targetHeight, true)
                        .also { if (it !== oriented) oriented.recycle() }
                } else {
                    oriented
                }

                val fileName = "receipt_${System.currentTimeMillis()}.jpg"
                val outFile = File(getReceiptsDir(context), fileName)
                FileOutputStream(outFile).use { fos ->
                    finalBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)
                }
                finalBitmap.recycle()
                fileName
            }
        }

    fun deleteReceipt(context: Context, fileName: String?) {
        val file = getReceiptFile(context, fileName)
        if (file != null && file.exists()) {
            file.delete()
        }
    }

    fun encodeToBase64(context: Context, fileName: String): String? {
        val file = getReceiptFile(context, fileName) ?: return null
        return runCatching {
            val bytes = file.readBytes()
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        }.getOrNull()
    }

    fun decodeAndSaveBase64(context: Context, fileName: String, base64Data: String): Boolean {
        return runCatching {
            val safeName = File(fileName).name
            val bytes = Base64.decode(base64Data, Base64.DEFAULT)
            val outFile = File(getReceiptsDir(context), safeName)
            outFile.writeBytes(bytes)
            true
        }.getOrDefault(false)
    }

    fun clearAllReceipts(context: Context) {
        getReceiptsDir(context).listFiles()?.forEach { it.delete() }
    }

    fun formatFileSizeKb(context: Context, fileName: String?): String {
        val file = getReceiptFile(context, fileName) ?: return ""
        val kb = max(1L, file.length() / 1024L)
        return "${kb} KB"
    }

    /**
     * Saves a copy of the receipt JPEG to the user's Pictures/GharHisob folder via MediaStore
     * on Android 10+ (zero runtime permissions required), or falls back to share/SAF target.
     */
    suspend fun saveReceiptToGallery(context: Context, fileName: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val source = getReceiptFile(context, fileName) ?: error("Receipt not found")
                val bytes = source.readBytes()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                        put(
                            MediaStore.Images.Media.RELATIVE_PATH,
                            "${Environment.DIRECTORY_PICTURES}/GharHisob"
                        )
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: error("Could not create image file")
                    resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    "Pictures/GharHisob/$fileName"
                } else {
                    val outDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
                        ?: context.filesDir
                    val dest = File(outDir, fileName)
                    dest.writeBytes(bytes)
                    dest.name
                }
            }
        }

    fun writeReceiptToUri(context: Context, fileName: String, destUri: Uri): Result<Unit> =
        runCatching {
            val source = getReceiptFile(context, fileName) ?: error("Receipt not found")
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                source.inputStream().use { input -> input.copyTo(out) }
            } ?: error("Cannot write destination file")
        }

    fun getBitmapBytes(bitmap: Bitmap): ByteArray {
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, baos)
        return baos.toByteArray()
    }
}

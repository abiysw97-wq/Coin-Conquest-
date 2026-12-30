package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.LruCache
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * In-memory LRU cache for small Expense History receipt thumbnails so LazyColumn scrolling
 * stays smooth with zero repeated disk decoding.
 */
object ReceiptThumbnailCache {
    private val cacheBytes: Int = run {
        val maxKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        (maxKb / 16).coerceIn(4 * 1024, 16 * 1024)
    }

    private val cache = object : LruCache<String, Bitmap>(cacheBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    fun get(path: String): Bitmap? = cache.get(path)?.takeUnless { it.isRecycled }

    fun evict(path: String?) {
        if (!path.isNullOrBlank()) {
            cache.remove(path)
        }
    }

    suspend fun getOrLoad(path: String, maxSizePx: Int = 160): Bitmap? {
        get(path)?.let { return it }
        return withContext(Dispatchers.IO) {
            get(path)?.let { return@withContext it }
            val decoded = ImageStorageUtils.decodeScaledBitmapFromFile(path, maxSizePx)
            if (decoded != null) {
                cache.put(path, decoded)
            }
            decoded
        }
    }
}

object ImageStorageUtils {
    const val MAX_IMAGE_DIM = 1024
    const val JPEG_QUALITY = 80
    private const val RECEIPTS_DIR = "receipts"

    /**
     * Computes target width/height preserving aspect ratio so the longest edge is at most [maxEdge].
     * Smaller images are never upscaled.
     */
    fun computeScaledDimensions(
        width: Int,
        height: Int,
        maxEdge: Int = MAX_IMAGE_DIM
    ): Pair<Int, Int> {
        if (width <= 0 || height <= 0 || maxEdge <= 0) return 0 to 0
        val longest = max(width, height)
        if (longest <= maxEdge) return width to height
        val scale = maxEdge.toFloat() / longest.toFloat()
        val targetW = (width * scale).roundToInt().coerceAtLeast(1)
        val targetH = (height * scale).roundToInt().coerceAtLeast(1)
        return targetW to targetH
    }

    fun createTempCaptureUri(context: Context): Uri {
        val dir = File(context.cacheDir, RECEIPTS_DIR).apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    /**
     * Decodes, rotates (EXIF), resizes to max 1024px longest edge, and compresses as JPEG (80%).
     */
    suspend fun readCompressedImageBytes(
        context: Context,
        uri: Uri
    ): Pair<ByteArray, String>? = withContext(Dispatchers.IO) {
        compressUriToJpegBytes(context, uri, JPEG_QUALITY)?.let { it to "image/jpeg" }
    }

    /**
     * Fast path for URIs produced by [copyUriToCache] or already resized <= 1024px JPEGs:
     * returns the existing bytes without decoding/re-compressing twice. Falls back to
     * [compressUriToJpegBytes] for external or oversized images.
     */
    suspend fun readCompressedOrCachedJpegBytes(
        context: Context,
        uri: Uri
    ): Pair<ByteArray, String>? = withContext(Dispatchers.IO) {
        runCatching {
            val isProviderCache = uri.authority == "${context.packageName}.fileprovider"
            if (isProviderCache) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                val longest = max(bounds.outWidth, bounds.outHeight)
                if (longest in 1..MAX_IMAGE_DIM && bounds.outMimeType == "image/jpeg") {
                    val existing = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    if (existing != null && existing.isNotEmpty()) {
                        return@withContext existing to "image/jpeg"
                    }
                }
            }
            compressUriToJpegBytes(context, uri, JPEG_QUALITY)?.let { it to "image/jpeg" }
        }.getOrNull()
    }

    /**
     * Compresses (<=1024px, JPEG 80%) and persists a receipt image into internal storage
     * (context.filesDir/receipts/) so it remains viewable even after cache cleanup or reboot.
     */
    suspend fun saveCompressedReceiptToInternalStorage(
        context: Context,
        sourceUri: Uri
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = compressUriToJpegBytes(context, sourceUri, JPEG_QUALITY)
                ?: return@runCatching null
            val dir = File(context.filesDir, RECEIPTS_DIR).apply { mkdirs() }
            val shortId = UUID.randomUUID().toString().take(8)
            val target = File(dir, "receipt_${System.currentTimeMillis()}_$shortId.jpg")
            FileOutputStream(target).use { out ->
                out.write(bytes)
                out.flush()
            }
            target.absolutePath
        }.getOrNull()
    }

    fun deleteSavedReceiptFile(path: String?) {
        if (path.isNullOrBlank()) return
        ReceiptThumbnailCache.evict(path)
        runCatching {
            val file = File(path)
            if (file.exists()) {
                file.delete()
            }
        }
    }

    fun getFileProviderUri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun hasReadableFile(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        return runCatching { File(path).let { it.exists() && it.length() > 0L } }.getOrDefault(false)
    }

    fun decodeScaledBitmapFromFile(path: String, maxEdge: Int = MAX_IMAGE_DIM): Bitmap? = runCatching {
        val file = File(path)
        if (!file.exists() || file.length() == 0L) return@runCatching null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

        var sampleSize = 1
        while (
            bounds.outWidth / sampleSize > maxEdge * 2 ||
            bounds.outHeight / sampleSize > maxEdge * 2
        ) {
            sampleSize *= 2
        }

        val decoded = BitmapFactory.decodeFile(
            path,
            BitmapFactory.Options().apply { inSampleSize = sampleSize }
        ) ?: return@runCatching null

        val oriented = applyExifRotation(decoded) {
            ExifInterface(path)
        }
        scaleBitmapDownIfNeeded(oriented, maxEdge)
    }.getOrNull()

    private fun compressUriToJpegBytes(
        context: Context,
        uri: Uri,
        quality: Int
    ): ByteArray? = runCatching {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        }
        if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
            return@runCatching null
        }

        var sampleSize = 1
        while (
            boundsOptions.outWidth / sampleSize > MAX_IMAGE_DIM * 2 ||
            boundsOptions.outHeight / sampleSize > MAX_IMAGE_DIM * 2
        ) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return@runCatching null

        val oriented = applyExifRotation(rawBitmap) {
            context.contentResolver.openInputStream(uri)?.use { ExifInterface(it) }
        }
        val resized = scaleBitmapDownIfNeeded(oriented, MAX_IMAGE_DIM)

        val out = ByteArrayOutputStream()
        resized.compress(Bitmap.CompressFormat.JPEG, quality, out)
        resized.recycle()
        out.toByteArray()
    }.getOrNull()

    private fun applyExifRotation(
        bitmap: Bitmap,
        openExif: () -> ExifInterface?
    ): Bitmap {
        val degrees = runCatching {
            val exif = openExif() ?: return@runCatching 0f
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)

        if (degrees == 0f) return bitmap

        return runCatching {
            val matrix = Matrix().apply { postRotate(degrees) }
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated !== bitmap) {
                bitmap.recycle()
            }
            rotated
        }.getOrDefault(bitmap)
    }

    private fun scaleBitmapDownIfNeeded(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val (targetW, targetH) = computeScaledDimensions(bitmap.width, bitmap.height, maxEdge)
        if (targetW <= 0 || targetH <= 0 || (targetW == bitmap.width && targetH == bitmap.height)) {
            return bitmap
        }
        return runCatching {
            val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
            if (scaled !== bitmap) {
                bitmap.recycle()
            }
            scaled
        }.getOrDefault(bitmap)
    }

    suspend fun copyUriToCache(context: Context, sourceUri: Uri): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, RECEIPTS_DIR).apply { mkdirs() }
            val shortId = UUID.randomUUID().toString().take(8)
            val target = File(dir, "receipt_${System.currentTimeMillis()}_$shortId.jpg")
            val compressed = compressUriToJpegBytes(context, sourceUri, JPEG_QUALITY)
            if (compressed != null) {
                FileOutputStream(target).use { output ->
                    output.write(compressed)
                    output.flush()
                }
            } else {
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    FileOutputStream(target).use { output ->
                        input.copyTo(output)
                    }
                } ?: return@runCatching null
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target)
        }.getOrNull()
    }

    fun extractClipboardImageUri(context: Context): Uri? {
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return null
        val clip: ClipData = clipboard.primaryClip ?: return null
        if (clip.itemCount == 0) return null

        val mimeDesc = clip.description
        val hasImageMime = (0 until (mimeDesc?.mimeTypeCount ?: 0)).any { idx ->
            mimeDesc?.getMimeType(idx)?.startsWith("image/") == true
        }

        for (i in 0 until clip.itemCount) {
            val item = clip.getItemAt(i)
            val uri = item.uri
            if (uri != null) {
                val resolvedMime = context.contentResolver.getType(uri)
                if (hasImageMime || resolvedMime?.startsWith("image/") == true) {
                    return uri
                }
            }
        }
        return null
    }
}

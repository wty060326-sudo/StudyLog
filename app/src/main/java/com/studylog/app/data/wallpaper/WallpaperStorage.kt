package com.studylog.app.data.wallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.math.max

/**
 * Bulletproof local image storage for custom user wallpapers and custom subject card banners.
 * Uses single-pass URI reading (with ParcelFileDescriptor + ImageDecoder fallback) to avoid
 * OEM ContentProvider double-read failures across Xiaomi, Huawei, OPPO, vivo, Samsung, and Pixel.
 */
object WallpaperStorage {

    private const val WALLPAPER_DIR = "wallpapers"
    private const val BANNER_DIR = "subject_banners"
    private const val MAX_WALLPAPER_PX = 1600
    private const val MAX_BANNER_PX = 1080

    suspend fun saveFromUri(context: Context, uri: Uri): Result<String> =
        saveResizedImage(
            context = context,
            uri = uri,
            subDir = WALLPAPER_DIR,
            filePrefix = "custom_",
            maxDimensionPx = MAX_WALLPAPER_PX,
            clearPrevious = true
        )

    suspend fun saveSubjectBannerFromUri(context: Context, uri: Uri): Result<String> =
        saveResizedImage(
            context = context,
            uri = uri,
            subDir = BANNER_DIR,
            filePrefix = "banner_",
            maxDimensionPx = MAX_BANNER_PX,
            clearPrevious = false
        )

    suspend fun clear(context: Context) = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, WALLPAPER_DIR)
        dir.listFiles()?.forEach { it.delete() }
    }

    private suspend fun saveResizedImage(
        context: Context,
        uri: Uri,
        subDir: String,
        filePrefix: String,
        maxDimensionPx: Int,
        clearPrevious: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        var tempFile: File? = null
        try {
            // Strategy 1: On Android 9+ try copying raw bytes to a local cache file FIRST so
            // any transient OEM gallery URI is read in a single atomic pass, then decode safely.
            tempFile = copyUriToTempFile(context, uri)

            val bitmap = decodeFromFileOrUri(context, tempFile, uri, maxDimensionPx)
                ?: error("无法解析所选图片格式，请尝试 JPG 或 PNG 图片")

            val finalBitmap = scaleDownIfNeeded(bitmap, maxDimensionPx)
            if (finalBitmap != bitmap) {
                bitmap.recycle()
            }

            val dir = File(context.filesDir, subDir).apply { mkdirs() }
            if (clearPrevious) {
                dir.listFiles()?.forEach { it.delete() }
            }

            val outFile = File(dir, "$filePrefix${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos)
            }
            finalBitmap.recycle()

            Result.success(outFile.absolutePath)
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            tempFile?.delete()
        }
    }

    private fun copyUriToTempFile(context: Context, uri: Uri): File? {
        val cacheFile = File(context.cacheDir, "tmp_img_${System.currentTimeMillis()}.bin")

        // Attempt 1: ContentResolver.openInputStream
        val copiedViaStream = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(cacheFile).use { output ->
                    input.copyTo(output)
                }
                cacheFile.length() > 0L
            } ?: false
        }.getOrDefault(false)
        if (copiedViaStream) return cacheFile

        // Attempt 2: ParcelFileDescriptor (works on OEM gallery providers where openInputStream returns null)
        val copiedViaPfd = runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                FileInputStream(pfd.fileDescriptor).use { input ->
                    FileOutputStream(cacheFile).use { output ->
                        input.copyTo(output)
                    }
                }
                cacheFile.length() > 0L
            } ?: false
        }.getOrDefault(false)
        if (copiedViaPfd) return cacheFile

        // Attempt 3: Direct file:// URI fallback
        if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            val copiedViaDirect = runCatching {
                val src = File(uri.path!!)
                if (src.exists() && src.canRead()) {
                    src.copyTo(cacheFile, overwrite = true)
                    cacheFile.length() > 0L
                } else false
            }.getOrDefault(false)
            if (copiedViaDirect) return cacheFile
        }

        cacheFile.delete()
        return null
    }

    private fun decodeFromFileOrUri(
        context: Context,
        tempFile: File?,
        originalUri: Uri,
        maxDimensionPx: Int
    ): Bitmap? {
        // Primary: ImageDecoder on Android 9+ handles HEIC, WebP, EXIF rotation & scaling natively
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decodedWithImageDecoder = runCatching {
                val source = if (tempFile != null && tempFile.exists()) {
                    ImageDecoder.createSource(tempFile)
                } else {
                    ImageDecoder.createSource(context.contentResolver, originalUri)
                }
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val longest = max(w, h)
                    if (longest > maxDimensionPx && longest > 0) {
                        val scale = maxDimensionPx.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (w * scale).toInt().coerceAtLeast(1),
                            (h * scale).toInt().coerceAtLeast(1)
                        )
                    }
                }
            }.getOrNull()
            if (decodedWithImageDecoder != null) return decodedWithImageDecoder
        }

        // Fallback: BitmapFactory two-pass sampled decode from local temp file
        if (tempFile != null && tempFile.exists()) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tempFile.absolutePath, bounds)
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW > 0 && srcH > 0) {
                var sample = 1
                val longest = max(srcW, srcH)
                while (longest / (sample * 2) >= maxDimensionPx) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                return BitmapFactory.decodeFile(tempFile.absolutePath, opts)
            }
        }
        return null
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimensionPx: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDimensionPx || longest <= 0) return bitmap
        val scale = maxDimensionPx.toFloat() / longest.toFloat()
        val targetW = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}

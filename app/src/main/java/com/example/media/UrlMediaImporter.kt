package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URI

private const val TAG = "UrlMediaImporter"
private const val MAX_URL_DOWNLOAD_BYTES = 80L * 1024L * 1024L // 80 MB safety cap
private const val CONNECT_TIMEOUT_MS = 15_000
private const val READ_TIMEOUT_MS = 30_000

sealed class UrlValidationResult {
    data class Valid(val normalizedUrl: String) : UrlValidationResult()
    data class Invalid(val reasonThai: String) : UrlValidationResult()
}

object UrlMediaImporter {

    /**
     * Validates that the URL is a direct http/https link and blocks obvious private/local targets.
     */
    fun validateMediaUrl(rawUrl: String): UrlValidationResult {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return UrlValidationResult.Invalid("กรุณาวางลิงก์วิดีโอที่ได้รับอนุญาต")
        }
        val uri = runCatching { URI(trimmed) }.getOrNull()
            ?: return UrlValidationResult.Invalid("รูปแบบลิงก์ไม่ถูกต้อง")

        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme != "https" && scheme != "http") {
            return UrlValidationResult.Invalid("รองรับเฉพาะลิงก์ https:// หรือ http:// เท่านั้น")
        }
        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank()) {
            return UrlValidationResult.Invalid("ไม่พบชื่อโฮสต์ในลิงก์")
        }
        if (isBlockedHost(host)) {
            return UrlValidationResult.Invalid("ไม่สามารถนำเข้าจากที่อยู่เครือข่ายภายในได้")
        }
        return UrlValidationResult.Valid(trimmed)
    }

    private fun isBlockedHost(host: String): Boolean {
        if (host == "localhost" || host.endsWith(".local") || host == "0.0.0.0") return true
        return runCatching {
            val addr = InetAddress.getByName(host)
            addr.isLoopbackAddress || addr.isSiteLocalAddress || addr.isLinkLocalAddress
        }.getOrDefault(false)
    }

    /**
     * Downloads an authorized direct video URL into app-internal imports directory.
     */
    suspend fun downloadVideoFromUrl(
        context: Context,
        rawUrl: String,
        onProgress: (Int) -> Unit = {},
    ): ImportedMediaInfo = withContext(Dispatchers.IO) {
        val valid = when (val result = validateMediaUrl(rawUrl)) {
            is UrlValidationResult.Valid -> result.normalizedUrl
            is UrlValidationResult.Invalid -> error(result.reasonThai)
        }

        val timestamp = System.currentTimeMillis()
        val dir = MediaStorageHelper.tempImportDir(context)
        val destFile = File(dir, "url_video_$timestamp.mp4")

        val conn = (URI(valid).toURL().openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty("User-Agent", "ThaiDubAI-Android/1.0")
        }

        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                error("ดาวน์โหลดไม่สำเร็จ (HTTP $code) กรุณาตรวจสอบว่าลิงก์เข้าถึงได้โดยตรง")
            }

            val contentType = conn.contentType?.lowercase().orEmpty()
            if (contentType.contains("text/html") || contentType.contains("application/json")) {
                error("ลิงก์นี้ไม่ใช่ไฟล์วิดีโอโดยตรง กรุณาใช้ลิงก์ไฟล์ .mp4 / .mov / .webm ที่ได้รับอนุญาต")
            }

            val expectedLen = conn.contentLengthLong
            if (expectedLen > MAX_URL_DOWNLOAD_BYTES) {
                error("ไฟล์วิดีโอจากลิงก์มีขนาดใหญ่เกิน 80 MB")
            }

            conn.inputStream.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var totalRead = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        totalRead += read
                        if (totalRead > MAX_URL_DOWNLOAD_BYTES) {
                            error("ไฟล์วิดีโอจากลิงก์มีขนาดใหญ่เกิน 80 MB")
                        }
                        output.write(buffer, 0, read)
                        if (expectedLen > 0L) {
                            onProgress(((totalRead * 100L) / expectedLen).toInt().coerceIn(0, 99))
                        }
                    }
                }
            }
            if (destFile.length() < 1024L) {
                error("ไฟล์ที่ดาวน์โหลดว่างเปล่าหรือไม่ใช่วิดีโอที่ใช้งานได้")
            }
        } catch (e: Exception) {
            runCatching { destFile.delete() }
            throw e
        } finally {
            conn.disconnect()
        }

        var durationMs = 0L
        var thumbPath: String? = null
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(destFile.absolutePath)
            durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L

            val frame = retriever.getFrameAtTime(
                minOf(500_000L, durationMs * 500L),
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            )
            if (frame != null) {
                val thumbFile = File(dir, "thumb_url_$timestamp.jpg")
                FileOutputStream(thumbFile).use { out ->
                    frame.compress(Bitmap.CompressFormat.JPEG, 82, out)
                }
                frame.recycle()
                thumbPath = thumbFile.absolutePath
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to inspect downloaded URL video metadata", e)
        } finally {
            runCatching { retriever.release() }
        }

        onProgress(100)
        ImportedMediaInfo(
            sourcePath = destFile.absolutePath,
            thumbnailPath = thumbPath,
            durationMs = durationMs.coerceAtLeast(3_000L),
        )
    }
}

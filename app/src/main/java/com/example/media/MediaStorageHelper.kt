package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer

private const val TAG = "MediaStorageHelper"
const val MAX_INLINE_MEDIA_BYTES = 12 * 1024 * 1024 // Safe margin under 20MB Gemini inline limit

data class ImportedMediaInfo(
    val sourcePath: String,
    val thumbnailPath: String?,
    val durationMs: Long,
)

object MediaStorageHelper {

    fun projectDir(context: Context, projectId: Long): File =
        File(context.filesDir, "projects/p_$projectId").apply { mkdirs() }

    fun tempImportDir(context: Context): File =
        File(context.filesDir, "imports").apply { mkdirs() }

    suspend fun copyVideoFromUri(context: Context, uri: Uri): ImportedMediaInfo =
        withContext(Dispatchers.IO) {
            val timestamp = System.currentTimeMillis()
            val dir = tempImportDir(context)
            val destFile = File(dir, "video_$timestamp.mp4")

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: error("ไม่สามารถอ่านไฟล์วิดีโอที่เลือกได้")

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
                    val thumbFile = File(dir, "thumb_$timestamp.jpg")
                    FileOutputStream(thumbFile).use { out ->
                        frame.compress(Bitmap.CompressFormat.JPEG, 82, out)
                    }
                    frame.recycle()
                    thumbPath = thumbFile.absolutePath
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to inspect video metadata", e)
            } finally {
                runCatching { retriever.release() }
            }

            ImportedMediaInfo(
                sourcePath = destFile.absolutePath,
                thumbnailPath = thumbPath,
                durationMs = durationMs.coerceAtLeast(3_000L),
            )
        }

    suspend fun copyImageFromUri(context: Context, uri: Uri): ImportedMediaInfo =
        withContext(Dispatchers.IO) {
            val timestamp = System.currentTimeMillis()
            val dir = tempImportDir(context)
            val destFile = File(dir, "image_$timestamp.jpg")

            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("ไม่สามารถอ่านไฟล์รูปภาพที่เลือกได้")

            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                ?: error("รูปแบบรูปภาพไม่รองรับ")

            val scaled = scaleBitmapDown(decoded, maxDimension = 1280)
            FileOutputStream(destFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            if (scaled !== decoded) decoded.recycle()
            scaled.recycle()

            ImportedMediaInfo(
                sourcePath = destFile.absolutePath,
                thumbnailPath = destFile.absolutePath,
                durationMs = 10_000L,
            )
        }

    /**
     * Loads media bytes for Gemini inline analysis.
     * - If video <= 12MB: sends full video so AI hears speech AND sees speakers/lips.
     * - If video > 12MB: extracts audio track into a compact M4A clip to fit cleanly under 20MB.
     */
    suspend fun prepareVideoPayloadForAi(context: Context, videoPath: String): Pair<ByteArray, String> =
        withContext(Dispatchers.IO) {
            val file = File(videoPath)
            require(file.exists()) { "ไม่พบไฟล์วิดีโอในเครื่อง" }

            if (file.length() <= MAX_INLINE_MEDIA_BYTES) {
                return@withContext file.readBytes() to "video/mp4"
            }

            // Try extracting compressed audio track (fits long clips under 20MB!)
            val extractedAudio = File(context.cacheDir, "ai_audio_${System.currentTimeMillis()}.m4a")
            try {
                val ok = extractAudioTrack(videoPath, extractedAudio.absolutePath)
                if (ok && extractedAudio.exists() && extractedAudio.length() in 1..18_000_000L) {
                    val bytes = extractedAudio.readBytes()
                    return@withContext bytes to "audio/mp4"
                }
            } catch (e: Exception) {
                Log.w(TAG, "Audio track extraction failed", e)
            } finally {
                runCatching { extractedAudio.delete() }
            }

            error("ไฟล์วิดีโอมีขนาดใหญ่เกิน 20 MB และไม่สามารถแยกเสียงได้ กรุณาเลือกคลิปที่สั้นลง (แนะนำไม่เกิน 2 นาที)")
        }

    suspend fun loadScaledBitmap(imagePath: String, maxDimension: Int = 1024): Bitmap =
        withContext(Dispatchers.IO) {
            val bitmap = BitmapFactory.decodeFile(imagePath)
                ?: error("ไม่สามารถเปิดรูปภาพที่นำเข้าได้")
            scaleBitmapDown(bitmap, maxDimension)
        }

    fun bitmapToJpegBytes(bitmap: Bitmap, quality: Int = 85): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return out.toByteArray()
    }

    private fun scaleBitmapDown(src: Bitmap, maxDimension: Int): Bitmap {
        val maxSide = maxOf(src.width, src.height)
        if (maxSide <= maxDimension) return src
        val ratio = maxDimension.toFloat() / maxSide.toFloat()
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    private fun extractAudioTrack(inputPath: String, outputPath: String): Boolean {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        return try {
            extractor.setDataSource(inputPath)
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) return false

            extractor.selectTrack(audioTrackIndex)
            muxer = MediaMuxer(outputPath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxerTrack = muxer.addTrack(audioFormat)
            muxer.start()

            val buffer = ByteBuffer.allocate(256 * 1024)
            val info = android.media.MediaCodec.BufferInfo()
            while (true) {
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                info.offset = 0
                info.size = sampleSize
                info.presentationTimeUs = extractor.sampleTime
                info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    android.media.MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else 0
                muxer.writeSampleData(muxerTrack, buffer, info)
                extractor.advance()
            }
            muxer.stop()
            true
        } catch (e: Exception) {
            Log.e(TAG, "extractAudioTrack error", e)
            false
        } finally {
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    fun deleteFileQuietly(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }

    fun getPrivateStorageBytes(context: Context): Long {
        val dirs = listOf(
            File(context.filesDir, "imports"),
            File(context.filesDir, "projects"),
            File(context.filesDir, "exports"),
            File(context.cacheDir, "voice_samples"),
        )
        return dirs.sumOf { dir ->
            if (!dir.exists()) 0L
            else dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }
    }

    fun deleteAllUserMedia(context: Context): Long {
        val freed = getPrivateStorageBytes(context)
        listOf("imports", "projects", "exports").forEach { name ->
            runCatching { File(context.filesDir, name).deleteRecursively() }
        }
        runCatching { File(context.cacheDir, "voice_samples").deleteRecursively() }
        return freed
    }
}

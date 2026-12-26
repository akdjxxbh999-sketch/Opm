package com.example.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import com.example.data.DialogueSegmentEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.Locale

private const val TAG = "SubtitleExporter"

data class ExportedSubtitleInfo(
    val internalFilePath: String,
    val mediaStoreUri: String,
    val cueCount: Int,
)

object SubtitleExporter {

    /**
     * Formats milliseconds into standard SRT timestamp HH:MM:SS,mmm.
     */
    fun formatSrtTimestamp(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val hours = safe / 3_600_000L
        val minutes = (safe % 3_600_000L) / 60_000L
        val seconds = (safe % 60_000L) / 1_000L
        val millis = safe % 1_000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, seconds, millis)
    }

    /**
     * Generates valid UTF-8 SubRip (.srt) text from ordered Thai dialogue segments.
     */
    fun buildSrtContent(segments: List<DialogueSegmentEntity>): String {
        val ordered = segments
            .filter { it.thaiText.isNotBlank() }
            .sortedWith(compareBy({ it.startMs }, { it.orderIndex }))

        if (ordered.isEmpty()) return ""

        val sb = StringBuilder()
        ordered.forEachIndexed { idx, seg ->
            val start = seg.startMs.coerceAtLeast(0L)
            val end = seg.endMs.coerceAtLeast(start + 500L)
            sb.append(idx + 1).append("\r\n")
            sb.append(formatSrtTimestamp(start))
                .append(" --> ")
                .append(formatSrtTimestamp(end))
                .append("\r\n")
            sb.append(seg.thaiText.trim()).append("\r\n\r\n")
        }
        return sb.toString()
    }

    suspend fun exportSrtFile(
        context: Context,
        projectTitle: String,
        segments: List<DialogueSegmentEntity>,
    ): ExportedSubtitleInfo = withContext(Dispatchers.IO) {
        val content = buildSrtContent(segments)
        require(content.isNotBlank()) { "ยังไม่มีบทพากย์ภาษาไทยสำหรับสร้างไฟล์ซับไตเติล" }

        val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }
        val safeName = projectTitle
            .replace(Regex("[^a-zA-Z0-9ก-๙_-]"), "_")
            .take(28)
            .ifBlank { "ThaiDub" }
        val srtFile = File(exportsDir, "${safeName}_${System.currentTimeMillis()}.srt")
        srtFile.writeText(content, Charsets.UTF_8)

        val uri = saveToDownloads(context, srtFile, srtFile.name)
        ExportedSubtitleInfo(
            internalFilePath = srtFile.absolutePath,
            mediaStoreUri = uri.toString(),
            cueCount = segments.count { it.thaiText.isNotBlank() },
        )
    }

    private fun saveToDownloads(
        context: Context,
        srtFile: File,
        displayName: String,
    ): Uri {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return Uri.fromFile(srtFile)
        }
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, displayName)
            put(MediaStore.Downloads.MIME_TYPE, "application/x-subrip")
            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/ThaiDubAI")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: return Uri.fromFile(srtFile)

        return try {
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(srtFile).use { input ->
                    input.copyTo(out, bufferSize = 32 * 1024)
                }
            }
            val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
            uri
        } catch (e: Exception) {
            Log.w(TAG, "Failed saving SRT to Downloads", e)
            runCatching { resolver.delete(uri, null, null) }
            Uri.fromFile(srtFile)
        }
    }

    fun shareSrtFile(context: Context, internalFilePath: String, title: String) {
        val file = File(internalFilePath)
        if (!file.exists()) return
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/x-subrip"
            putExtra(Intent.EXTRA_STREAM, contentUri)
            putExtra(Intent.EXTRA_SUBJECT, "$title.srt")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "แชร์ไฟล์ซับไตเติล (.srt)"))
    }
}

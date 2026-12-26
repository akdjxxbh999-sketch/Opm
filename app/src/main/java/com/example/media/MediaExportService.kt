package com.example.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.content.FileProvider
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.data.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.roundToInt

private const val TAG = "MediaExportService"

data class ExportedVideoInfo(
    val internalFilePath: String,
    val mediaStoreUri: String,
    val includedOriginalAudio: Boolean = false,
)

data class ExportedAudioInfo(
    val internalFilePath: String,
    val mediaStoreUri: String,
)

/**
 * Scales 16-bit PCM audio samples by [gain] so original video music/ambience
 * can be preserved under the Thai dub track during Media3 Transformer export.
 */
@OptIn(UnstableApi::class)
private class VolumeScalingAudioProcessor(private val gain: Float) : BaseAudioProcessor() {
    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            return AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        val output = replaceOutputBuffer(remaining).order(ByteOrder.LITTLE_ENDIAN)
        val input = inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        val clampedGain = gain.coerceIn(0f, 1.5f)
        while (input.remaining() >= 2) {
            val sample = input.short
            val scaled = (sample * clampedGain).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
            output.putShort(scaled)
        }
        output.flip()
    }
}

@OptIn(UnstableApi::class)
object MediaExportService {

    /**
     * Checks whether a local video file actually contains an audio track.
     */
    private fun hasAudioTrack(filePath: String): Boolean {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(filePath)
            (0 until extractor.trackCount).any { idx ->
                val mime = extractor.getTrackFormat(idx).getString(MediaFormat.KEY_MIME).orEmpty()
                mime.startsWith("audio/")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to inspect audio tracks for $filePath", e)
            false
        } finally {
            runCatching { extractor.release() }
        }
    }

    /**
     * Merges the user's video (or imported image) with the generated Thai dubbed WAV audio
     * into a real MP4 video using Media3 Transformer (with selectable height resolution,
     * optional trim range, and preserved original audio mix), then saves it to Movies/ThaiDubAI.
     */
    suspend fun exportDubbedMp4(
        context: Context,
        projectTitle: String,
        mediaType: MediaType,
        sourcePath: String,
        masterDubWavPath: String,
        durationMs: Long,
        resolutionHeight: Int = 720,
        trimStartMs: Long = 0L,
        trimEndMs: Long = 0L,
        originalVolume: Float = 0.0f,
        audioQuality: String = "HIGH",
        onProgress: (Int) -> Unit,
    ): ExportedVideoInfo {
        val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }
        val safeName = sanitizeName(projectTitle)
        val outputFile = File(exportsDir, "${safeName}_${resolutionHeight}p_${System.currentTimeMillis()}.mp4")
        if (outputFile.exists()) outputFile.delete()

        val mainHandler = Handler(Looper.getMainLooper())
        val actualDurationMs = durationMs.coerceAtLeast(3_000L)
        val safeHeight = when (resolutionHeight) {
            480, 720, 1080 -> resolutionHeight
            else -> 720
        }
        val safeOrigVol = originalVolume.coerceIn(0f, 1f)
        val shouldKeepOriginalAudio = mediaType == MediaType.VIDEO &&
            safeOrigVol > 0.01f &&
            withContext(Dispatchers.IO) { hasAudioTrack(sourcePath) }

        val hasTrim = mediaType == MediaType.VIDEO &&
            trimEndMs > trimStartMs + 500L &&
            trimEndMs <= actualDurationMs

        // Execute Transformer on main thread (Media3 requirement)
        withContext(Dispatchers.Main.immediate) {
            suspendCancellableCoroutine<Unit> { cont ->
                val visualMediaItem = if (mediaType == MediaType.IMAGE) {
                    MediaItem.Builder()
                        .setUri(Uri.fromFile(File(sourcePath)))
                        .setImageDurationMs(actualDurationMs)
                        .build()
                } else {
                    val builder = MediaItem.Builder()
                        .setUri(Uri.fromFile(File(sourcePath)))
                    if (hasTrim) {
                        builder.setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(trimStartMs.coerceAtLeast(0L))
                                .setEndPositionMs(trimEndMs)
                                .build()
                        )
                    }
                    builder.build()
                }

                val videoEffects = if (mediaType == MediaType.VIDEO) {
                    listOf(Presentation.createForHeight(safeHeight))
                } else {
                    emptyList()
                }
                val origAudioEffects = if (shouldKeepOriginalAudio) {
                    listOf(VolumeScalingAudioProcessor(safeOrigVol))
                } else {
                    emptyList()
                }

                val editedVisual = EditedMediaItem.Builder(visualMediaItem)
                    .setRemoveAudio(!shouldKeepOriginalAudio)
                    .setEffects(Effects(origAudioEffects, videoEffects))
                    .build()

                val audioBuilder = MediaItem.Builder()
                    .setUri(Uri.fromFile(File(masterDubWavPath)))
                if (hasTrim) {
                    audioBuilder.setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(trimStartMs.coerceAtLeast(0L))
                            .setEndPositionMs(trimEndMs)
                            .build()
                    )
                }
                val editedAudio = EditedMediaItem.Builder(audioBuilder.build())
                    .setRemoveVideo(true)
                    .build()

                val visualSeq = EditedMediaItemSequence.Builder(editedVisual).build()
                val audioSeq = EditedMediaItemSequence.Builder(editedAudio).build()

                val composition = Composition.Builder(listOf(visualSeq, audioSeq)).build()

                var finished = false
                val progressHolder = ProgressHolder()
                lateinit var transformer: Transformer

                val progressRunnable = object : Runnable {
                    override fun run() {
                        if (finished) return
                        val state = transformer.getProgress(progressHolder)
                        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                            onProgress(progressHolder.progress.coerceIn(0, 95))
                        }
                        mainHandler.postDelayed(this, 250L)
                    }
                }

                val listener = object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        finished = true
                        mainHandler.removeCallbacks(progressRunnable)
                        onProgress(98)
                        if (cont.isActive) cont.resume(Unit)
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException,
                    ) {
                        finished = true
                        mainHandler.removeCallbacks(progressRunnable)
                        Log.e(TAG, "Transformer export error (audioQuality=$audioQuality)", exportException)
                        if (cont.isActive) {
                            cont.resumeWithException(
                                IllegalStateException(
                                    "ส่งออกวิดีโอไม่สำเร็จ: ${exportException.localizedMessage ?: exportException.errorCodeName}",
                                    exportException
                                )
                            )
                        }
                    }
                }

                transformer = Transformer.Builder(context)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(listener)
                    .build()

                cont.invokeOnCancellation {
                    finished = true
                    mainHandler.removeCallbacks(progressRunnable)
                    mainHandler.post { runCatching { transformer.cancel() } }
                }

                transformer.start(composition, outputFile.absolutePath)
                mainHandler.post(progressRunnable)
            }
        }

        // Save into device Gallery (Movies/ThaiDubAI) via MediaStore — zero storage permissions on Android 10+
        val mediaStoreUri = saveVideoToMediaStore(context, outputFile, outputFile.name)
        onProgress(100)
        return ExportedVideoInfo(
            internalFilePath = outputFile.absolutePath,
            mediaStoreUri = mediaStoreUri.toString(),
            includedOriginalAudio = shouldKeepOriginalAudio,
        )
    }

    /**
     * Copies the mixed Thai dubbed WAV track to Music/ThaiDubAI for audio-only download.
     */
    suspend fun exportAudioOnly(
        context: Context,
        projectTitle: String,
        masterDubWavPath: String,
    ): ExportedAudioInfo = withContext(Dispatchers.IO) {
        val source = File(masterDubWavPath)
        require(source.exists()) { "ยังไม่มีไฟล์เสียงพากย์ไทยให้ส่งออก" }

        val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }
        val safeName = sanitizeName(projectTitle)
        val outFile = File(exportsDir, "${safeName}_audio_${System.currentTimeMillis()}.wav")
        source.copyTo(outFile, overwrite = true)

        val uri = saveAudioToMediaStore(context, outFile, outFile.name)
        ExportedAudioInfo(
            internalFilePath = outFile.absolutePath,
            mediaStoreUri = uri.toString(),
        )
    }

    private fun sanitizeName(title: String): String =
        title.replace(Regex("[^a-zA-Z0-9ก-๙_-]"), "_")
            .take(28)
            .ifBlank { "ThaiDub" }

    private suspend fun saveVideoToMediaStore(
        context: Context,
        mp4File: File,
        displayName: String,
    ): Uri = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/ThaiDubAI")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }

        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            ?: return@withContext Uri.fromFile(mp4File)

        try {
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(mp4File).use { input ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
            }
            uri
        } catch (e: Exception) {
            Log.w(TAG, "Failed writing video to MediaStore, returning internal uri", e)
            runCatching { resolver.delete(uri, null, null) }
            Uri.fromFile(mp4File)
        }
    }

    private fun saveAudioToMediaStore(
        context: Context,
        wavFile: File,
        displayName: String,
    ): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/ThaiDubAI")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
        }

        val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
            ?: return Uri.fromFile(wavFile)

        return try {
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(wavFile).use { input ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
            }
            uri
        } catch (e: Exception) {
            Log.w(TAG, "Failed writing audio to MediaStore, returning internal uri", e)
            runCatching { resolver.delete(uri, null, null) }
            Uri.fromFile(wavFile)
        }
    }

    fun shareExportedVideo(context: Context, internalFilePath: String, title: String) {
        val file = File(internalFilePath)
        if (!file.exists()) return
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, contentUri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "แชร์วิดีโอพากย์ไทย"))
    }

    fun shareExportedAudio(context: Context, internalFilePath: String, title: String) {
        val file = File(internalFilePath)
        if (!file.exists()) return
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "audio/wav"
            putExtra(Intent.EXTRA_STREAM, contentUri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "แชร์ไฟล์เสียงพากย์ไทย"))
    }
}

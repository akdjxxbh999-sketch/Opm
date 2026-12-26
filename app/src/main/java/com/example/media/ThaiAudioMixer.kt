package com.example.media

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val TAG = "ThaiAudioMixer"
const val MASTER_SAMPLE_RATE = 24000

data class TimelineAudioClip(
    val segmentId: Long,
    val wavPath: String,
    val startMs: Long,
    val endMs: Long,
    val speedOverride: Float = 1.0f,
    val volumeGain: Float = 1.0f,
)

data class MixedMasterResult(
    val masterWavPath: String,
    val totalDurationMs: Long,
    val lipSyncEnvelope: List<Float>,
    val segmentAdjustments: Map<Long, Pair<Long, Float>>, // segmentId -> (audioDurationMs, speedRatio)
)

object ThaiAudioMixer {

    /**
     * Wraps raw PCM 16-bit little-endian mono bytes into a playable WAV file.
     * If bytes already have a RIFF/WAVE header, writes them directly.
     */
    fun writePcmOrWav(bytes: ByteArray, sampleRate: Int, outputFile: File): Long {
        outputFile.parentFile?.mkdirs()
        val isWav = bytes.size >= 44 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte()

        if (isWav) {
            FileOutputStream(outputFile).use { it.write(bytes) }
            val parsed = readWavAsMonoPcm(outputFile)
            return if (parsed != null && parsed.sampleRate > 0) {
                (parsed.samples.size * 1000L) / parsed.sampleRate
            } else 0L
        }

        // Raw 16-bit signed LE PCM
        val safeSize = bytes.size - (bytes.size % 2)
        val wavBytes = createWavBytes(bytes.copyOf(safeSize), sampleRate, channels = 1, bitsPerSample = 16)
        FileOutputStream(outputFile).use { it.write(wavBytes) }
        val numSamples = safeSize / 2
        return (numSamples * 1000L) / sampleRate
    }

    suspend fun mixTimeline(
        clips: List<TimelineAudioClip>,
        videoDurationMs: Long,
        outputFile: File,
        isImageProject: Boolean,
        dubGain: Float = 1.0f,
    ): MixedMasterResult = withContext(Dispatchers.Default) {
        val decodedClips = clips.mapNotNull { clip ->
            val file = File(clip.wavPath)
            if (!file.exists()) return@mapNotNull null
            val pcm = readWavAsMonoPcm(file) ?: return@mapNotNull null
            val mono24k = if (pcm.sampleRate != MASTER_SAMPLE_RATE) {
                resampleLinear(pcm.samples, pcm.sampleRate.toFloat() / MASTER_SAMPLE_RATE.toFloat())
            } else {
                pcm.samples
            }
            Triple(clip, mono24k, (mono24k.size * 1000L) / MASTER_SAMPLE_RATE)
        }

        val adjustments = mutableMapOf<Long, Pair<Long, Float>>()

        // Compute aligned clips (speed up gently if Thai line slightly exceeds mouth window)
        var currentCursorMs = 0L
        val placedClips = decodedClips.map { (clip, samples, rawDurationMs) ->
            val targetStartMs = if (isImageProject) {
                maxOf(clip.startMs, currentCursorMs)
            } else {
                clip.startMs.coerceAtLeast(0L)
            }
            val targetWindowMs = (clip.endMs - clip.startMs).coerceAtLeast(800L)

            val autoSpeed = if (!isImageProject && rawDurationMs > targetWindowMs + 150L) {
                (rawDurationMs.toFloat() / targetWindowMs.toFloat()).coerceIn(1.0f, 1.45f)
            } else {
                1.0f
            }
            val speedRatio = (autoSpeed * clip.speedOverride.coerceIn(0.75f, 1.4f)).coerceIn(0.75f, 1.55f)

            val alignedSamples = if (kotlin.math.abs(speedRatio - 1.0f) > 0.03f) {
                resampleLinear(samples, speedRatio)
            } else {
                samples
            }
            val alignedDurationMs = (alignedSamples.size * 1000L) / MASTER_SAMPLE_RATE
            adjustments[clip.segmentId] = alignedDurationMs to speedRatio
            currentCursorMs = targetStartMs + alignedDurationMs + 350L

            PlacedClip(targetStartMs, alignedSamples, alignedDurationMs, clip.volumeGain.coerceIn(0.2f, 1.6f))
        }

        val maxEndMs = placedClips.maxOfOrNull { it.startMs + it.durationMs + 300L } ?: 0L
        val totalMs = if (isImageProject) {
            maxOf(maxEndMs, 3_500L)
        } else {
            maxOf(videoDurationMs, maxEndMs, 2_000L)
        }

        val totalSamples = ((totalMs * MASTER_SAMPLE_RATE) / 1000L).toInt().coerceAtLeast(MASTER_SAMPLE_RATE)
        val mixBuffer = FloatArray(totalSamples)

        val fadeSamples = (MASTER_SAMPLE_RATE * 0.012f).toInt() // 12ms anti-click fade

        for (placed in placedClips) {
            val startIndex = ((placed.startMs * MASTER_SAMPLE_RATE) / 1000L).toInt()
            val samples = placed.samples
            val gain = dubGain * placed.volumeGain
            for (i in samples.indices) {
                val dest = startIndex + i
                if (dest !in mixBuffer.indices) break
                val env = when {
                    i < fadeSamples -> i.toFloat() / fadeSamples.coerceAtLeast(1)
                    i > samples.size - fadeSamples -> (samples.size - i).coerceAtLeast(0).toFloat() / fadeSamples.coerceAtLeast(1)
                    else -> 1f
                }
                mixBuffer[dest] += samples[i] * env * gain
            }
        }

        // Convert float mix to 16-bit PCM with soft clipping
        val pcmOut = ByteArray(totalSamples * 2)
        val bb = ByteBuffer.wrap(pcmOut).order(ByteOrder.LITTLE_ENDIAN)
        for (s in mixBuffer) {
            val clamped = s.coerceIn(-1.0f, 1.0f)
            bb.putShort((clamped * 32767f).roundToInt().toShort())
        }

        outputFile.parentFile?.mkdirs()
        val wavBytes = createWavBytes(pcmOut, MASTER_SAMPLE_RATE, channels = 1, bitsPerSample = 16)
        FileOutputStream(outputFile).use { it.write(wavBytes) }

        // Compute 50ms RMS envelope for live AI lip-sync visualization
        val envelope = computeRmsEnvelope(mixBuffer, windowSamples = MASTER_SAMPLE_RATE / 20)

        Log.d(TAG, "Mixed ${placedClips.size} clips -> ${outputFile.name} (${totalMs}ms)")
        MixedMasterResult(
            masterWavPath = outputFile.absolutePath,
            totalDurationMs = totalMs,
            lipSyncEnvelope = envelope,
            segmentAdjustments = adjustments,
        )
    }

    fun envelopeToJson(envelope: List<Float>): String {
        val arr = JSONArray()
        envelope.forEach { arr.put(it.coerceIn(0f, 1f).toDouble()) }
        return arr.toString()
    }

    fun parseEnvelope(json: String?): List<Float> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { i -> arr.optDouble(i, 0.0).toFloat().coerceIn(0f, 1f) }
        }.getOrDefault(emptyList())
    }

    fun parseSampleRateFromMime(mimeType: String?): Int {
        if (mimeType.isNullOrBlank()) return MASTER_SAMPLE_RATE
        val match = Regex("rate=(\\d+)").find(mimeType)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: MASTER_SAMPLE_RATE
    }

    private fun computeRmsEnvelope(samples: FloatArray, windowSamples: Int): List<Float> {
        if (samples.isEmpty() || windowSamples <= 0) return emptyList()
        val list = ArrayList<Float>((samples.size / windowSamples) + 1)
        var maxRms = 0.001f
        var idx = 0
        while (idx < samples.size) {
            val end = minOf(idx + windowSamples, samples.size)
            var sumSq = 0.0
            for (i in idx until end) {
                val v = samples[i].toDouble()
                sumSq += v * v
            }
            val rms = sqrt(sumSq / (end - idx).coerceAtLeast(1)).toFloat()
            list.add(rms)
            if (rms > maxRms) maxRms = rms
            idx = end
        }
        return list.map { (it / maxRms).coerceIn(0f, 1f) }
    }

    private fun resampleLinear(input: FloatArray, speedFactor: Float): FloatArray {
        if (input.isEmpty() || speedFactor <= 0f) return input
        val outLen = (input.size / speedFactor).roundToInt().coerceAtLeast(1)
        val out = FloatArray(outLen)
        for (i in 0 until outLen) {
            val srcPos = i * speedFactor
            val i0 = srcPos.toInt().coerceIn(0, input.lastIndex)
            val i1 = (i0 + 1).coerceIn(0, input.lastIndex)
            val frac = srcPos - i0
            out[i] = input[i0] * (1f - frac) + input[i1] * frac
        }
        return out
    }

    private data class PlacedClip(
        val startMs: Long,
        val samples: FloatArray,
        val durationMs: Long,
        val volumeGain: Float,
    )

    private data class DecodedWav(val sampleRate: Int, val samples: FloatArray)

    private fun readWavAsMonoPcm(file: File): DecodedWav? {
        return runCatching {
            val bytes = file.readBytes()
            if (bytes.size < 44) return null
            val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

            // Locate fmt and data chunks safely
            var pos = 12
            var channels = 1
            var sampleRate = MASTER_SAMPLE_RATE
            var bitsPerSample = 16
            var dataStart = -1
            var dataLen = 0

            while (pos + 8 <= bytes.size) {
                val chunkId = String(bytes, pos, 4, Charsets.US_ASCII)
                val chunkSize = bb.getInt(pos + 4)
                val payloadPos = pos + 8
                when (chunkId) {
                    "fmt " -> {
                        if (payloadPos + 16 <= bytes.size) {
                            channels = bb.getShort(payloadPos + 2).toInt().coerceAtLeast(1)
                            sampleRate = bb.getInt(payloadPos + 4).coerceAtLeast(8000)
                            bitsPerSample = bb.getShort(payloadPos + 14).toInt().coerceAtLeast(8)
                        }
                    }
                    "data" -> {
                        dataStart = payloadPos
                        dataLen = minOf(chunkSize, bytes.size - payloadPos)
                        break
                    }
                }
                pos = payloadPos + chunkSize + (chunkSize and 1)
            }

            if (dataStart < 0 || dataLen <= 0) return null
            val bytesPerSample = bitsPerSample / 8
            val frameSize = bytesPerSample * channels
            val frames = dataLen / frameSize
            val out = FloatArray(frames)

            for (f in 0 until frames) {
                var sum = 0f
                for (c in 0 until channels) {
                    val off = dataStart + f * frameSize + c * bytesPerSample
                    val sample = when (bitsPerSample) {
                        16 -> bb.getShort(off) / 32768f
                        8 -> ((bytes[off].toInt() and 0xFF) - 128) / 128f
                        else -> bb.getShort(off) / 32768f
                    }
                    sum += sample
                }
                out[f] = (sum / channels).coerceIn(-1f, 1f)
            }
            DecodedWav(sampleRate, out)
        }.getOrNull()
    }

    private fun createWavBytes(
        pcmData: ByteArray,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int,
    ): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val dataSize = pcmData.size
        val totalSize = 36 + dataSize

        val out = ByteArrayOutputStream(44 + dataSize)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(totalSize)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1) // PCM
        header.putShort(channels.toShort())
        header.putInt(sampleRate)
        header.putInt(byteRate)
        header.putShort(blockAlign.toShort())
        header.putShort(bitsPerSample.toShort())
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataSize)
        out.write(header.array())
        out.write(pcmData)
        return out.toByteArray()
    }
}

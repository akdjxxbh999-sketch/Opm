package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.ThaiVoiceProfile
import com.example.data.VoiceGender
import com.example.media.ThaiAudioMixer
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File

private const val TAG = "ThaiDubAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val TTS_MODEL = "gemini-3.1-flash-tts-preview"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val TTS_TIMEOUT_MS = 30_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AnalyzedSpeaker(
    val speakerKey: String,
    val displayName: String,
    val gender: VoiceGender,
)

data class AnalyzedSegment(
    val speakerKey: String,
    val startMs: Long,
    val endMs: Long,
    val originalText: String,
    val thaiText: String,
    val emotion: String,
    val lipSyncHint: String,
)

data class DubbingAnalysisResult(
    val detectedLanguage: String,
    val speakers: List<AnalyzedSpeaker>,
    val segments: List<AnalyzedSegment>,
)

data class SynthesizedAudioResult(
    val wavFilePath: String,
    val durationMs: Long,
)

class ThaiDubAiService {

    private val dubbingSchema = Schema.obj(
        properties = mapOf(
            "detectedLanguage" to Schema.string(description = "Detected source spoken language in Thai, e.g. อังกฤษ, เกาหลี, ญี่ปุ่น, จีน"),
            "speakers" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "speakerKey" to Schema.string(description = "Short unique key like S1, S2, S3"),
                        "displayName" to Schema.string(description = "Character label in Thai, e.g. ตัวละครชาย 1, นางเอก"),
                        "gender" to Schema.enumeration(
                            values = listOf("MALE", "FEMALE"),
                            description = "Estimated vocal gender of speaker"
                        ),
                    )
                ),
                description = "List of distinct speaking characters separated from the media"
            ),
            "segments" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "speakerKey" to Schema.string(description = "Matching speakerKey from speakers list"),
                        "startMs" to Schema.integer(description = "Start timestamp in milliseconds"),
                        "endMs" to Schema.integer(description = "End timestamp in milliseconds"),
                        "originalText" to Schema.string(description = "Original spoken dialogue line or scene description"),
                        "thaiText" to Schema.string(description = "Natural, emotional Thai drama dubbing translation matched in syllable length to fit lip-sync timing"),
                        "emotion" to Schema.string(description = "Short emotion label in Thai such as ปกติ, ตื่นเต้น, เศร้า, โกรธ, อ่อนโยน"),
                        "lipSyncHint" to Schema.string(description = "Short pacing cue in Thai such as พูดช้าชัดเจน, จังหวะปกติ, กระชับเร็ว"),
                    )
                ),
                description = "Ordered list of dialogue segments"
            ),
        )
    )

    private val analysisSystemInstruction = content {
        text(
            """
            คุณคือผู้กำกับบทพากย์ละครไทยมืออาชีพสำหรับแอป ThaiDub AI
            งานของคุณคือ:
            1. ฟังเสียงพูดและดูภาพตัวละคร (ถ้ามี) เพื่อแยกแยะตัวละครแต่ละคนออกจากกัน (speaker diarization)
            2. ระบุเพศเสียงของแต่ละตัวละคร (MALE หรือ FEMALE) ให้แม่นยำ
            3. จับช่วงเวลา startMs และ endMs ให้ตรงกับจังหวะเริ่มพูดและหยุดพูดจริงของตัวละคร
            4. แปลบทสนทนาเป็นภาษาไทยที่เป็นธรรมชาติเหมือนบทพากย์ละครโทรทัศน์ ไม่แปลตรงตัวทื่อๆ
            5. ปรับความยาวพยางค์ของประโยคภาษาไทยให้ใกล้เคียงความยาวช่วงเวลาพูด เพื่อให้เสียงพากย์ตรงจังหวะและการขยับปาก (Lip Sync) มากที่สุด
            """.trimIndent()
        )
    }

    private fun createAnalysisModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = analysisSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = dubbingSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryAnalysisModel by lazy {
        createAnalysisModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackAnalysisModel by lazy {
        createAnalysisModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryAnalysisModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; failing over to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackAnalysisModel) }
    }

    /**
     * Analyzes video/audio media inline via Gemini to separate speakers,
     * extract timestamps, and produce lip-sync-friendly Thai dubbing dialogue.
     */
    suspend fun analyzeVideoOrAudio(
        mediaBytes: ByteArray,
        mimeType: String,
        durationMs: Long,
        trimStartMs: Long = 0L,
        trimEndMs: Long = 0L,
    ): DubbingAnalysisResult {
        val effectiveEnd = if (trimEndMs > trimStartMs + 500L) trimEndMs.coerceAtMost(durationMs) else durationMs
        val rangeHint = if (trimStartMs > 0L || (trimEndMs > trimStartMs + 500L && effectiveEnd < durationMs)) {
            "- วิเคราะห์และแปลเฉพาะช่วงเวลา ${trimStartMs} ms ถึง ${effectiveEnd} ms เท่านั้น"
        } else {
            "- จับเวลา startMs และ endMs ไม่เกิน ${durationMs} ms"
        }
        val prompt = content {
            inlineData(mediaBytes, mimeType)
            text(
                """
                กรุณาฟังเสียงตัวละครในคลิปนี้ (ความยาวประมาณ ${durationMs} มิลลิวินาที)
                - แยกตัวละครทุกคนที่พูดจริงในคลิป
                $rangeHint
                - แปลบทพูดทุกประโยคเป็นภาษาไทยที่เป็นธรรมชาติ เหมาะแก่การพากย์เสียงละครและขยับปากตรงจังหวะ
                - หากคลิปไม่มีบทพูดชัดเจน ให้สร้างบทบรรยายฉากภาษาไทยสั้นๆ ตามภาพ/บรรยากาศของคลิป 1-2 ประโยค
                ตอบกลับเป็น JSON ตาม schema เท่านั้น
                """.trimIndent()
            )
        }

        val jsonText = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        return parseAnalysisJson(jsonText, effectiveEnd)
    }

    /**
     * Analyzes an imported character/drama image and generates natural Thai dialogue lines
     * with separated speakers for AI dubbing.
     */
    suspend fun analyzeImageForDrama(
        bitmap: Bitmap,
        userSceneHint: String = "",
    ): DubbingAnalysisResult {
        val hintSection = if (userSceneHint.isNotBlank()) {
            "บริบทเพิ่มเติมจากผู้ใช้: $userSceneHint"
        } else {
            "คิดบทละครดราม่าสั้นๆ ที่สมจริงเข้ากับอารมณ์ สีหน้า และบรรยากาศในภาพ"
        }

        val prompt = content {
            image(bitmap)
            text(
                """
                วิเคราะห์รูปภาพฉากละคร/ตัวละครนี้แล้วสร้างบทพากย์เสียงภาษาไทยสั้นๆ 2-3 ประโยค (รวมความยาวประมาณ 8-14 วินาที)
                $hintSection
                - แยกตัวละครตามจำนวนบุคคลที่เหมาะกับภาพ (ถ้ามี 1 คนใช้ S1 ถ้ามี 2 คนขึ้นไปแยก S1, S2)
                - กำหนดเพศตัวละคร (MALE/FEMALE) ให้ตรงกับบุคคลในภาพ
                - ตั้งค่า startMs และ endMs ต่อเนื่องกันอย่างสมเหตุสมผล
                ตอบกลับเป็น JSON ตาม schema เท่านั้น
                """.trimIndent()
            )
        }

        val jsonText = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        return parseAnalysisJson(jsonText, maxDurationMs = 20_000L)
    }

    /**
     * Generates REAL Thai spoken audio using Gemini TTS (gemini-3.1-flash-tts-preview)
     * and writes a playable 24kHz mono WAV file to disk.
     */
    @OptIn(PublicPreviewAPI::class)
    suspend fun synthesizeThaiSpeech(
        thaiText: String,
        voiceProfile: ThaiVoiceProfile,
        emotion: String,
        outputWavFile: File,
        toneLabel: String = "ปกติ",
        speedOverride: Float = 1.0f,
    ): SynthesizedAudioResult {
        val cleanText = thaiText.trim()
        require(cleanText.isNotEmpty()) { "ข้อความบทพากย์ว่างเปล่า" }

        val ttsModel = Firebase.ai.generativeModel(
            modelName = TTS_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(voice = Voice(voiceProfile.id))
            }
        )

        val emotionCue = if (emotion.isNotBlank() && emotion != "ปกติ") {
            "น้ำเสียงอารมณ์$emotion"
        } else {
            "น้ำเสียงธรรมชาติ"
        }
        val toneCue = if (toneLabel.isNotBlank() && toneLabel != "ปกติ") {
            ", โทน$toneLabel"
        } else ""
        val speedCue = when {
            speedOverride >= 1.15f -> ", พูดกระชับจังหวะเร็วขึ้นเล็กน้อย"
            speedOverride <= 0.88f -> ", พูดช้าลงชัดเจน"
            else -> ""
        }

        val ttsPrompt = """
            ${voiceProfile.stylePrompt} ($emotionCue$toneCue$speedCue)
            อ่านเฉพาะบทพูดภาษาไทยต่อไปนี้เท่านั้น ห้ามเพิ่มคำพูดอื่น:
            "$cleanText"
        """.trimIndent()

        val response = withTimeout(TTS_TIMEOUT_MS) {
            ttsModel.generateContent(ttsPrompt)
        }

        val audioPart = response.candidates
            .flatMap { it.content.parts }
            .filterIsInstance<InlineDataPart>()
            .firstOrNull { it.mimeType.startsWith("audio/", ignoreCase = true) || it.inlineData.isNotEmpty() }
            ?: error("โมเดลเสียงพากย์ไม่ได้ส่งข้อมูลเสียงกลับมา กรุณาลองใหม่อีกครั้ง")

        val sampleRate = ThaiAudioMixer.parseSampleRateFromMime(audioPart.mimeType)
        val durationMs = ThaiAudioMixer.writePcmOrWav(audioPart.inlineData, sampleRate, outputWavFile)
        Log.d(
            TAG,
            "Synthesized Thai dub (${voiceProfile.id}/${voiceProfile.thaiName}): ${audioPart.mimeType}, ${durationMs}ms -> ${outputWavFile.name}"
        )
        return SynthesizedAudioResult(
            wavFilePath = outputWavFile.absolutePath,
            durationMs = durationMs,
        )
    }

    private fun parseAnalysisJson(jsonText: String, maxDurationMs: Long): DubbingAnalysisResult {
        if (jsonText.isBlank()) {
            error("AI ไม่สามารถวิเคราะห์บทสนทนาได้ในขณะนี้ กรุณาลองใหม่อีกครั้ง")
        }

        val root = JSONObject(jsonText)
        val detectedLang = root.optString("detectedLanguage", "ต่างภาษา").ifBlank { "ต่างภาษา" }

        val speakersArr = root.optJSONArray("speakers")
        val speakers = mutableListOf<AnalyzedSpeaker>()
        if (speakersArr != null) {
            for (i in 0 until speakersArr.length()) {
                val obj = speakersArr.getJSONObject(i)
                val key = obj.optString("speakerKey", "S${i + 1}").ifBlank { "S${i + 1}" }
                val name = obj.optString("displayName", "ตัวละคร ${i + 1}").ifBlank { "ตัวละคร ${i + 1}" }
                val genderStr = obj.optString("gender", "MALE")
                val gender = if (genderStr.equals("FEMALE", ignoreCase = true)) VoiceGender.FEMALE else VoiceGender.MALE
                speakers.add(AnalyzedSpeaker(key, name, gender))
            }
        }
        if (speakers.isEmpty()) {
            speakers.add(AnalyzedSpeaker("S1", "ตัวละครหลัก", VoiceGender.FEMALE))
        }

        val segArr = root.optJSONArray("segments")
        val segments = mutableListOf<AnalyzedSegment>()
        if (segArr != null) {
            for (i in 0 until segArr.length()) {
                val obj = segArr.getJSONObject(i)
                val speakerKey = obj.optString("speakerKey", speakers.first().speakerKey)
                val rawStart = obj.optLong("startMs", i * 3_000L).coerceAtLeast(0L)
                val rawEnd = obj.optLong("endMs", rawStart + 2_500L)
                val clampedStart = rawStart.coerceAtMost((maxDurationMs - 500L).coerceAtLeast(0L))
                val clampedEnd = rawEnd.coerceAtLeast(clampedStart + 800L).coerceAtMost(maxDurationMs.coerceAtLeast(clampedStart + 800L))
                val orig = obj.optString("originalText", "").trim()
                val thai = obj.optString("thaiText", "").trim()
                if (thai.isNotEmpty()) {
                    segments.add(
                        AnalyzedSegment(
                            speakerKey = if (speakers.any { it.speakerKey == speakerKey }) speakerKey else speakers.first().speakerKey,
                            startMs = clampedStart,
                            endMs = clampedEnd,
                            originalText = orig.ifBlank { "—" },
                            thaiText = thai,
                            emotion = obj.optString("emotion", "ปกติ").ifBlank { "ปกติ" },
                            lipSyncHint = obj.optString("lipSyncHint", "จังหวะปกติ").ifBlank { "จังหวะปกติ" },
                        )
                    )
                }
            }
        }

        if (segments.isEmpty()) {
            error("ไม่พบบทสนทนาที่สามารถแยกได้ กรุณาลองคลิปอื่นหรือเพิ่มบทพูดเอง")
        }

        return DubbingAnalysisResult(
            detectedLanguage = detectedLang,
            speakers = speakers,
            segments = segments.sortedBy { it.startMs },
        )
    }
}

package com.example.worker

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.ai.ThaiDubAiService
import com.example.data.AppDatabase
import com.example.data.CharacterSpeakerEntity
import com.example.data.DialogueSegmentEntity
import com.example.data.MediaType
import com.example.data.ProjectRepository
import com.example.data.ProjectStatus
import com.example.data.SegmentStatus
import com.example.data.VoiceCatalog
import com.example.data.VoiceGender
import com.example.media.MediaStorageHelper
import com.example.media.ThaiAudioMixer
import com.example.media.TimelineAudioClip
import kotlinx.coroutines.CancellationException
import java.io.File

private const val TAG = "DubbingPipelineWorker"

/**
 * Background WorkManager worker executing the complete ThaiDub AI pipeline:
 * 1) Analyze media / separate speakers / translate natural Thai dialogue (10% -> 35%)
 * 2) Synthesize Thai AI voices line-by-line saving progress to Room (35% -> 85%)
 * 3) Time-align & mix master WAV + RMS Lip Sync envelope (85% -> 100%)
 * Resumes seamlessly from already-READY segments if retried after a transient network drop.
 */
class DubbingPipelineWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val projectId = inputData.getLong(KEY_PROJECT_ID, -1L)
        val sceneHint = inputData.getString(KEY_SCENE_HINT).orEmpty()
        val preferredVoiceId = inputData.getString(KEY_PREFERRED_VOICE_ID) ?: "Kore"
        val skipAnalyzeIfPresent = inputData.getBoolean(KEY_SKIP_ANALYZE, true)

        if (projectId <= 0L) return Result.failure()

        val repository = ProjectRepository(AppDatabase.getInstance(applicationContext).projectDao())
        val aiService = ThaiDubAiService()
        val notificationId = (NOTIFICATION_BASE_ID + (projectId % 1000)).toInt()

        val project = repository.getProject(projectId) ?: return Result.failure()

        suspend fun reportStage(pct: Int, stageCode: String, label: String, error: String? = null) {
            val safePct = pct.coerceIn(0, 100)
            repository.getProject(projectId)?.let { latest ->
                repository.updateProject(
                    latest.copy(
                        jobWorkId = id.toString(),
                        jobProgressPct = safePct,
                        jobStage = stageCode,
                        jobError = error,
                    )
                )
            }
            setProgress(
                workDataOf(
                    KEY_PROJECT_ID to projectId,
                    KEY_PROGRESS_PCT to safePct,
                    KEY_STAGE_LABEL to label,
                )
            )
            if (DubbingNotificationHelper.hasNotificationPermission(applicationContext)) {
                runCatching {
                    val notif = DubbingNotificationHelper.buildProgressNotification(
                        context = applicationContext,
                        title = "ThaiDub AI • ${project.title}",
                        content = label,
                        progressPct = safePct,
                    )
                    val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        ForegroundInfo(
                            notificationId,
                            notif,
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                        )
                    } else {
                        ForegroundInfo(notificationId, notif)
                    }
                    setForeground(info)
                }
            }
        }

        return try {
            // Stage 1: Analyze & Translate (skip if resuming with existing segments)
            var segments = repository.getSegments(projectId)
            var speakers = repository.getSpeakers(projectId)

            if (segments.isEmpty() || !skipAnalyzeIfPresent) {
                reportStage(10, "ANALYZING", "กำลังวิเคราะห์เสียงและแปลบทไทย… (10%)")

                val result = if (project.mediaType == MediaType.IMAGE.name) {
                    val bitmap = MediaStorageHelper.loadScaledBitmap(project.sourcePath)
                    try {
                        aiService.analyzeImageForDrama(bitmap, sceneHint)
                    } finally {
                        bitmap.recycle()
                    }
                } else {
                    val (bytes, mime) = MediaStorageHelper.prepareVideoPayloadForAi(
                        applicationContext,
                        project.sourcePath
                    )
                    aiService.analyzeVideoOrAudio(
                        mediaBytes = bytes,
                        mimeType = mime,
                        durationMs = project.durationMs,
                        trimStartMs = project.trimStartMs,
                        trimEndMs = project.trimEndMs,
                    )
                }

                val preferredProfile = VoiceCatalog.findById(preferredVoiceId)
                var usedPreferred = false
                var maleIdx = 0
                var femaleIdx = 0
                speakers = result.speakers.mapIndexed { idx, s ->
                    val defaultVoice = when {
                        !usedPreferred && s.gender == preferredProfile.gender -> {
                            usedPreferred = true
                            preferredProfile
                        }
                        s.gender == VoiceGender.FEMALE ->
                            VoiceCatalog.defaultVoiceForGender(VoiceGender.FEMALE, femaleIdx++)
                        else ->
                            VoiceCatalog.defaultVoiceForGender(VoiceGender.MALE, maleIdx++)
                    }
                    CharacterSpeakerEntity(
                        projectId = projectId,
                        speakerKey = s.speakerKey,
                        displayName = s.displayName,
                        gender = s.gender.name,
                        voiceId = defaultVoice.id,
                        colorIndex = idx,
                    )
                }

                segments = result.segments.mapIndexed { idx, seg ->
                    DialogueSegmentEntity(
                        projectId = projectId,
                        speakerKey = seg.speakerKey,
                        orderIndex = idx,
                        startMs = seg.startMs,
                        endMs = seg.endMs,
                        originalText = seg.originalText,
                        thaiText = seg.thaiText,
                        emotion = seg.emotion,
                        lipSyncHint = seg.lipSyncHint,
                        status = SegmentStatus.PENDING.name,
                    )
                }

                repository.saveAnalysisResult(
                    projectId = projectId,
                    detectedLanguage = result.detectedLanguage,
                    speakers = speakers,
                    segments = segments,
                )
                // Re-read saved segments with Room-generated IDs
                segments = repository.getSegments(projectId)
                speakers = repository.getSpeakers(projectId)
                reportStage(35, "ANALYZED", "แยกตัวละคร ${speakers.size} คน แปล ${segments.size} บทแล้ว (35%)")
            }

            // Stage 2: Chunked Thai TTS synthesis (resume from pending/error lines)
            val total = segments.size.coerceAtLeast(1)
            val dir = MediaStorageHelper.projectDir(applicationContext, projectId)
            var successCount = 0
            var lastError: String? = null

            segments.forEachIndexed { idx, seg ->
                val alreadyReady = seg.status == SegmentStatus.READY.name &&
                    !seg.audioFilePath.isNullOrBlank() &&
                    File(seg.audioFilePath).exists()

                val pct = 35 + (((idx + 1) * 50) / total)
                if (alreadyReady) {
                    successCount++
                    reportStage(pct, "DUBBING", "ข้ามบทที่พร้อมแล้ว (${idx + 1}/$total)")
                    return@forEachIndexed
                }

                reportStage(pct, "DUBBING", "กำลังพากย์เสียงไทย ${idx + 1}/$total ($pct%)")
                val speaker = speakers.firstOrNull { it.speakerKey == seg.speakerKey }
                val voice = VoiceCatalog.findById(speaker?.voiceId ?: preferredVoiceId)

                repository.updateSegment(
                    seg.copy(status = SegmentStatus.GENERATING.name, errorMessage = null)
                )

                try {
                    val outFile = File(dir, "seg_${seg.id}_${System.currentTimeMillis()}.wav")
                    val synth = aiService.synthesizeThaiSpeech(
                        thaiText = seg.thaiText,
                        voiceProfile = voice,
                        emotion = seg.emotion,
                        outputWavFile = outFile,
                        toneLabel = seg.toneLabel,
                        speedOverride = seg.speedOverride,
                    )
                    if (seg.audioFilePath != synth.wavFilePath) {
                        MediaStorageHelper.deleteFileQuietly(seg.audioFilePath)
                    }
                    repository.updateSegment(
                        seg.copy(
                            audioFilePath = synth.wavFilePath,
                            audioDurationMs = synth.durationMs,
                            status = SegmentStatus.READY.name,
                            errorMessage = null,
                        )
                    )
                    successCount++
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Worker TTS failed on segment ${seg.id}", e)
                    lastError = e.localizedMessage ?: "สร้างเสียงพากย์ไม่สำเร็จ"
                    repository.updateSegment(
                        seg.copy(
                            status = SegmentStatus.ERROR.name,
                            errorMessage = lastError,
                        )
                    )
                }
            }

            if (successCount == 0) {
                val msg = lastError ?: "ไม่สามารถสร้างเสียงพากย์ได้ กรุณาตรวจสอบอินเทอร์เน็ต"
                if (runAttemptCount < 2) {
                    reportStage(50, "RETRYING", "เครือข่ายขัดข้อง กำลังลองใหม่…", msg)
                    return Result.retry()
                }
                reportStage(0, "FAILED", msg, msg)
                return Result.failure(workDataOf(KEY_ERROR to msg))
            }

            // Stage 3: Mix master audio + Lip Sync envelope
            reportStage(90, "MIXING", "กำลังปรับจังหวะเสียง & Lip Sync AI… (90%)")
            val latestProject = repository.getProject(projectId) ?: project
            val refreshedSegments = repository.getSegments(projectId)
            val clips = refreshedSegments.mapNotNull { seg ->
                val path = seg.audioFilePath
                if (!path.isNullOrBlank() && File(path).exists()) {
                    TimelineAudioClip(
                        segmentId = seg.id,
                        wavPath = path,
                        startMs = seg.startMs,
                        endMs = seg.endMs,
                        speedOverride = seg.speedOverride,
                        volumeGain = seg.volumeGain,
                    )
                } else null
            }

            val masterFile = File(dir, "master_dub_${System.currentTimeMillis()}.wav")
            val oldMaster = latestProject.masterDubAudioPath
            val mixed = ThaiAudioMixer.mixTimeline(
                clips = clips,
                videoDurationMs = latestProject.durationMs,
                outputFile = masterFile,
                isImageProject = latestProject.mediaType == MediaType.IMAGE.name,
                dubGain = latestProject.dubVolume.coerceIn(0.2f, 1.5f),
            )

            refreshedSegments.forEach { seg ->
                mixed.segmentAdjustments[seg.id]?.let { (alignedMs, ratio) ->
                    repository.updateSegment(
                        seg.copy(audioDurationMs = alignedMs, speedRatio = ratio)
                    )
                }
            }

            val newStatus = if (latestProject.status == ProjectStatus.EXPORTED.name) {
                ProjectStatus.EXPORTED.name
            } else {
                ProjectStatus.DUBBED.name
            }

            repository.updateProject(
                latestProject.copy(
                    masterDubAudioPath = mixed.masterWavPath,
                    durationMs = if (latestProject.mediaType == MediaType.IMAGE.name) {
                        mixed.totalDurationMs
                    } else latestProject.durationMs,
                    lipSyncEnvelopeJson = ThaiAudioMixer.envelopeToJson(mixed.lipSyncEnvelope),
                    status = newStatus,
                    jobWorkId = id.toString(),
                    jobProgressPct = 100,
                    jobStage = "DONE",
                    jobError = if (successCount < refreshedSegments.size) {
                        "สำเร็จ $successCount/${refreshedSegments.size} บท สามารถกดลองใหม่ในบทที่ล้มเหลวได้"
                    } else null,
                )
            )
            MediaStorageHelper.deleteFileQuietly(oldMaster)

            DubbingNotificationHelper.notifyCompletion(
                context = applicationContext,
                notificationId = notificationId + 5000,
                title = "พากย์เสียงไทยเสร็จแล้ว!",
                content = "${latestProject.title} พร้อมรับชมและดาวน์โหลด ($successCount/${refreshedSegments.size} บท)",
            )
            Result.success(workDataOf(KEY_PROJECT_ID to projectId, KEY_PROGRESS_PCT to 100))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Pipeline worker failed", e)
            val msg = e.localizedMessage ?: "เกิดข้อผิดพลาดในการประมวลผลเบื้องหลัง"
            val transient = msg.contains("timeout", true) ||
                msg.contains("network", true) ||
                msg.contains("unavailable", true) ||
                msg.contains("429") ||
                msg.contains("503")
            if (transient && runAttemptCount < 2) {
                reportStage(30, "RETRYING", "กำลังลองเชื่อมต่อใหม่…", msg)
                return Result.retry()
            }
            reportStage(0, "FAILED", msg, msg)
            Result.failure(workDataOf(KEY_ERROR to msg))
        }
    }

    companion object {
        const val KEY_PROJECT_ID = "project_id"
        const val KEY_SCENE_HINT = "scene_hint"
        const val KEY_PREFERRED_VOICE_ID = "preferred_voice_id"
        const val KEY_SKIP_ANALYZE = "skip_analyze"
        const val KEY_PROGRESS_PCT = "progress_pct"
        const val KEY_STAGE_LABEL = "stage_label"
        const val KEY_ERROR = "error_message"
        private const val NOTIFICATION_BASE_ID = 4100

        fun uniqueWorkName(projectId: Long) = "thaidub_pipeline_$projectId"
    }
}

package com.example.ui

import android.app.Application
import android.media.MediaPlayer
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ThaiDubAiService
import com.example.data.AppDatabase
import com.example.data.CharacterSpeakerEntity
import com.example.data.DialogueSegmentEntity
import com.example.data.DubbingProjectEntity
import com.example.data.MediaType
import com.example.data.ProjectRepository
import com.example.data.ProjectStatus
import com.example.data.SegmentStatus
import com.example.data.ThaiVoiceProfile
import com.example.data.VoiceCatalog
import com.example.data.VoiceGender
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.media.MediaExportService
import com.example.media.MediaStorageHelper
import com.example.media.SubtitleExporter
import com.example.media.ThaiAudioMixer
import com.example.media.TimelineAudioClip
import com.example.media.UrlMediaImporter
import com.example.worker.DubbingNotificationHelper
import com.example.worker.DubbingPipelineWorker
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

private const val TAG = "ThaiDubViewModel"

data class StudioUiState(
    val isImporting: Boolean = false,
    val isAnalyzing: Boolean = false,
    val isDubbingAll: Boolean = false,
    val dubbingProgressCurrent: Int = 0,
    val dubbingProgressTotal: Int = 0,
    val isExporting: Boolean = false,
    val exportProgress: Int = 0,
    val activeVoicePreviewId: String? = null,
    val loadingVoicePreviewId: String? = null,
    val activeSegmentPlayId: Long? = null,
    val bannerMessage: String? = null,
    val errorMessage: String? = null,
    val exportCompletedTitle: String? = null,
    val exportCompletedPath: String? = null,
    val preferredVoiceId: String = "Kore",
    val defaultLipSyncEnabled: Boolean = true,
    val defaultOriginalVolume: Float = 0.12f,
    val activeProcessingProjectId: Long? = null,
    val activeProcessingLabel: String? = null,
    val urlImportProgress: Int = 0,
    val isExportingSrt: Boolean = false,
    val isExportingAudio: Boolean = false,
    val lastExportedSrtPath: String? = null,
    val lastExportedAudioPath: String? = null,
    val privateStorageBytes: Long = 0L,
)

class ThaiDubViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val prefs = appContext.getSharedPreferences("thaidub_prefs", android.content.Context.MODE_PRIVATE)
    private val repository = ProjectRepository(AppDatabase.getInstance(appContext).projectDao())
    private val aiService = ThaiDubAiService()

    val projects: StateFlow<List<DubbingProjectEntity>> = repository.allProjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _uiState = MutableStateFlow(
        StudioUiState(
            preferredVoiceId = prefs.getString("preferred_voice_id", "Kore") ?: "Kore",
            defaultLipSyncEnabled = prefs.getBoolean("default_lip_sync", true),
            defaultOriginalVolume = prefs.getFloat("default_orig_vol", 0.12f).coerceIn(0f, 1f),
            privateStorageBytes = MediaStorageHelper.getPrivateStorageBytes(appContext),
        )
    )
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    fun refreshStorageStats() {
        _uiState.update {
            it.copy(privateStorageBytes = MediaStorageHelper.getPrivateStorageBytes(appContext))
        }
    }

    private var previewPlayer: MediaPlayer? = null

    fun observeProject(projectId: Long) = repository.observeProject(projectId)
    fun observeSpeakers(projectId: Long) = repository.observeSpeakers(projectId)
    fun observeSegments(projectId: Long) = repository.observeSegments(projectId)

    fun clearBanner() {
        _uiState.update { it.copy(bannerMessage = null, errorMessage = null) }
    }

    fun clearExportDialog() {
        _uiState.update { it.copy(exportCompletedTitle = null, exportCompletedPath = null) }
    }

    fun selectPreferredVoice(voice: ThaiVoiceProfile) {
        prefs.edit().putString("preferred_voice_id", voice.id).apply()
        _uiState.update {
            it.copy(
                preferredVoiceId = voice.id,
                bannerMessage = "ตั้งเสียง \"${voice.thaiName}\" เป็นเสียงพากย์เริ่มต้นแล้ว",
            )
        }
    }

    fun updateDefaultSettings(lipSyncEnabled: Boolean, originalVolume: Float) {
        val safeVol = originalVolume.coerceIn(0f, 1f)
        prefs.edit()
            .putBoolean("default_lip_sync", lipSyncEnabled)
            .putFloat("default_orig_vol", safeVol)
            .apply()
        _uiState.update {
            it.copy(
                defaultLipSyncEnabled = lipSyncEnabled,
                defaultOriginalVolume = safeVol,
            )
        }
    }

    fun importVideo(uri: Uri, onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isImporting = true,
                    errorMessage = null,
                    activeProcessingLabel = "กำลังนำเข้าวิดีโอ…",
                )
            }
            try {
                val info = MediaStorageHelper.copyVideoFromUri(appContext, uri)
                val count = projects.value.size + 1
                val projectId = repository.createProject(
                    DubbingProjectEntity(
                        title = "ละครพากย์ไทย #$count",
                        mediaType = MediaType.VIDEO.name,
                        sourcePath = info.sourcePath,
                        thumbnailPath = info.thumbnailPath,
                        durationMs = info.durationMs,
                        lipSyncEnabled = _uiState.value.defaultLipSyncEnabled,
                        originalVolume = _uiState.value.defaultOriginalVolume,
                        status = ProjectStatus.DRAFT.name,
                    )
                )
                onCreated(projectId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Video import failed", e)
                _uiState.update {
                    it.copy(errorMessage = e.localizedMessage ?: "นำเข้าวิดีโอไม่สำเร็จ")
                }
            } finally {
                _uiState.update { it.copy(isImporting = false, activeProcessingLabel = null) }
            }
        }
    }

    fun importImage(uri: Uri, onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isImporting = true,
                    errorMessage = null,
                    activeProcessingLabel = "กำลังนำเข้ารูปภาพ…",
                )
            }
            try {
                val info = MediaStorageHelper.copyImageFromUri(appContext, uri)
                val count = projects.value.size + 1
                val projectId = repository.createProject(
                    DubbingProjectEntity(
                        title = "ฉากพากย์จากรูป #$count",
                        mediaType = MediaType.IMAGE.name,
                        sourcePath = info.sourcePath,
                        thumbnailPath = info.thumbnailPath,
                        durationMs = info.durationMs,
                        lipSyncEnabled = _uiState.value.defaultLipSyncEnabled,
                        originalVolume = _uiState.value.defaultOriginalVolume,
                        status = ProjectStatus.DRAFT.name,
                    )
                )
                onCreated(projectId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image import failed", e)
                _uiState.update {
                    it.copy(errorMessage = e.localizedMessage ?: "นำเข้ารูปภาพไม่สำเร็จ")
                }
            } finally {
                _uiState.update {
                    it.copy(
                        isImporting = false,
                        activeProcessingLabel = null,
                        privateStorageBytes = MediaStorageHelper.getPrivateStorageBytes(appContext),
                    )
                }
            }
        }
    }

    fun importVideoFromUrl(url: String, onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isImporting = true,
                    urlImportProgress = 0,
                    errorMessage = null,
                    activeProcessingLabel = "กำลังดาวน์โหลดวิดีโอจากลิงก์…",
                )
            }
            try {
                val info = UrlMediaImporter.downloadVideoFromUrl(appContext, url) { pct ->
                    _uiState.update {
                        it.copy(
                            urlImportProgress = pct,
                            activeProcessingLabel = "กำลังดาวน์โหลดวิดีโอจากลิงก์ ($pct%)…",
                        )
                    }
                }
                val count = projects.value.size + 1
                val projectId = repository.createProject(
                    DubbingProjectEntity(
                        title = "วิดีโอจากลิงก์ #$count",
                        mediaType = MediaType.VIDEO.name,
                        sourcePath = info.sourcePath,
                        thumbnailPath = info.thumbnailPath,
                        durationMs = info.durationMs,
                        lipSyncEnabled = _uiState.value.defaultLipSyncEnabled,
                        originalVolume = _uiState.value.defaultOriginalVolume,
                        status = ProjectStatus.DRAFT.name,
                    )
                )
                onCreated(projectId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "URL video import failed", e)
                _uiState.update {
                    it.copy(errorMessage = e.localizedMessage ?: "นำเข้าวิดีโอจากลิงก์ไม่สำเร็จ")
                }
            } finally {
                _uiState.update {
                    it.copy(
                        isImporting = false,
                        urlImportProgress = 0,
                        activeProcessingLabel = null,
                        privateStorageBytes = MediaStorageHelper.getPrivateStorageBytes(appContext),
                    )
                }
            }
        }
    }

    fun deleteProject(project: DubbingProjectEntity) {
        viewModelScope.launch {
            try {
                stopAudioPreview()
                MediaStorageHelper.deleteFileQuietly(project.sourcePath)
                if (project.thumbnailPath != project.sourcePath) {
                    MediaStorageHelper.deleteFileQuietly(project.thumbnailPath)
                }
                MediaStorageHelper.deleteFileQuietly(project.masterDubAudioPath)
                MediaStorageHelper.deleteFileQuietly(project.exportedFilePath)
                runCatching { MediaStorageHelper.projectDir(appContext, project.id).deleteRecursively() }
                repository.deleteProject(project.id)
                _uiState.update { it.copy(bannerMessage = "ลบโปรเจกต์เรียบร้อยแล้ว") }
            } catch (e: Exception) {
                Log.e(TAG, "Delete project failed", e)
            }
        }
    }

    fun renameProject(project: DubbingProjectEntity, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.updateProject(project.copy(title = trimmed))
        }
    }

    fun updateProjectTrim(project: DubbingProjectEntity, startMs: Long, endMs: Long) {
        val safeStart = startMs.coerceIn(0L, project.durationMs)
        val safeEnd = endMs.coerceIn(safeStart + 500L, project.durationMs.coerceAtLeast(safeStart + 500L))
        viewModelScope.launch {
            repository.updateProject(project.copy(trimStartMs = safeStart, trimEndMs = safeEnd))
        }
    }

    fun updateSubtitleSettings(
        project: DubbingProjectEntity,
        enabled: Boolean,
        sizeSp: Float,
        position: String,
    ) {
        viewModelScope.launch {
            repository.updateProject(
                project.copy(
                    subtitleEnabled = enabled,
                    subtitleSizeSp = sizeSp.coerceIn(12f, 22f),
                    subtitlePosition = position,
                )
            )
        }
    }

    fun updateExportPreferences(
        project: DubbingProjectEntity,
        resolutionHeight: Int,
        audioQuality: String,
    ) {
        viewModelScope.launch {
            repository.updateProject(
                project.copy(
                    exportResolution = resolutionHeight,
                    audioQuality = audioQuality,
                )
            )
        }
    }

    /**
     * Enqueues the resilient WorkManager background dubbing pipeline so processing
     * continues even if the user closes the app or switches screens.
     */
    fun startBackgroundPipeline(
        projectId: Long,
        sceneHint: String = "",
        reAnalyze: Boolean = false,
    ) {
        viewModelScope.launch {
            val project = repository.getProject(projectId) ?: return@launch
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = OneTimeWorkRequestBuilder<DubbingPipelineWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .setInputData(
                    workDataOf(
                        DubbingPipelineWorker.KEY_PROJECT_ID to projectId,
                        DubbingPipelineWorker.KEY_SCENE_HINT to sceneHint,
                        DubbingPipelineWorker.KEY_PREFERRED_VOICE_ID to _uiState.value.preferredVoiceId,
                        DubbingPipelineWorker.KEY_SKIP_ANALYZE to !reAnalyze,
                    )
                )
                .build()

            repository.updateProject(
                project.copy(
                    jobWorkId = request.id.toString(),
                    jobProgressPct = 5,
                    jobStage = "QUEUED",
                    jobError = null,
                )
            )

            WorkManager.getInstance(appContext).enqueueUniqueWork(
                DubbingPipelineWorker.uniqueWorkName(projectId),
                ExistingWorkPolicy.REPLACE,
                request,
            )

            _uiState.update {
                it.copy(
                    bannerMessage = "เริ่มประมวลผลเบื้องหลังแล้ว สามารถพับแอปได้และจะแจ้งเตือนเมื่อเสร็จ",
                    errorMessage = null,
                )
            }
        }
    }

    fun cancelBackgroundWork(projectId: Long) {
        viewModelScope.launch {
            WorkManager.getInstance(appContext)
                .cancelUniqueWork(DubbingPipelineWorker.uniqueWorkName(projectId))
            repository.getProject(projectId)?.let { project ->
                repository.updateProject(
                    project.copy(
                        jobStage = "IDLE",
                        jobProgressPct = 0,
                        jobError = null,
                    )
                )
            }
            _uiState.update { it.copy(bannerMessage = "ยกเลิกงานประมวลผลเบื้องหลังแล้ว") }
        }
    }

    fun analyzeProjectWithAi(projectId: Long, sceneHint: String = "") {
        viewModelScope.launch {
            val project = repository.getProject(projectId) ?: return@launch
            _uiState.update {
                it.copy(
                    isAnalyzing = true,
                    errorMessage = null,
                    bannerMessage = null,
                    activeProcessingProjectId = projectId,
                    activeProcessingLabel = "กำลังแยกตัวละครและแปลบทไทย…",
                )
            }
            try {
                val result = if (project.mediaType == MediaType.IMAGE.name) {
                    val bitmap = MediaStorageHelper.loadScaledBitmap(project.sourcePath)
                    try {
                        aiService.analyzeImageForDrama(bitmap, sceneHint)
                    } finally {
                        bitmap.recycle()
                    }
                } else {
                    val (bytes, mime) = MediaStorageHelper.prepareVideoPayloadForAi(appContext, project.sourcePath)
                    aiService.analyzeVideoOrAudio(
                        mediaBytes = bytes,
                        mimeType = mime,
                        durationMs = project.durationMs,
                        trimStartMs = project.trimStartMs,
                        trimEndMs = project.trimEndMs,
                    )
                }

                // Assign Thai voices honoring user's preferred character voice for matching gender
                val preferredProfile = VoiceCatalog.findById(_uiState.value.preferredVoiceId)
                var usedPreferred = false
                var maleIdx = 0
                var femaleIdx = 0
                val speakerEntities = result.speakers.mapIndexed { idx, s ->
                    val defaultVoice = when {
                        !usedPreferred && s.gender == preferredProfile.gender -> {
                            usedPreferred = true
                            preferredProfile
                        }
                        s.gender == VoiceGender.FEMALE -> VoiceCatalog.defaultVoiceForGender(VoiceGender.FEMALE, femaleIdx++)
                        else -> VoiceCatalog.defaultVoiceForGender(VoiceGender.MALE, maleIdx++)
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

                val segmentEntities = result.segments.mapIndexed { idx, seg ->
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
                    speakers = speakerEntities,
                    segments = segmentEntities,
                )
                _uiState.update {
                    it.copy(bannerMessage = "แยกตัวละคร ${speakerEntities.size} คน และแปลบท ${segmentEntities.size} ประโยคแล้ว!")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI analysis timed out", e)
                _uiState.update {
                    it.copy(errorMessage = "AI ใช้เวลาวิเคราะห์นานเกินกำหนด กรุณาลองใหม่อีกครั้ง")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI analysis failed", e)
                _uiState.update {
                    it.copy(errorMessage = e.localizedMessage ?: "AI วิเคราะห์และแปลบทไม่สำเร็จ")
                }
            } finally {
                _uiState.update {
                    it.copy(
                        isAnalyzing = false,
                        activeProcessingProjectId = null,
                        activeProcessingLabel = null,
                    )
                }
            }
        }
    }

    fun updateSpeakerVoice(speaker: CharacterSpeakerEntity, newVoice: ThaiVoiceProfile) {
        viewModelScope.launch {
            repository.updateSpeaker(
                speaker.copy(
                    voiceId = newVoice.id,
                    gender = newVoice.gender.name,
                )
            )
            _uiState.update {
                it.copy(bannerMessage = "เปลี่ยนเสียงของ ${speaker.displayName} เป็น \"${newVoice.thaiName}\" แล้ว")
            }
        }
    }

    fun updateSpeakerName(speaker: CharacterSpeakerEntity, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.updateSpeaker(speaker.copy(displayName = trimmed))
            _uiState.update { it.copy(bannerMessage = "เปลี่ยนชื่อตัวละครเป็น \"$trimmed\" แล้ว") }
        }
    }

    fun reassignSegmentSpeaker(segment: DialogueSegmentEntity, newSpeakerKey: String) {
        viewModelScope.launch {
            repository.updateSegment(
                segment.copy(
                    speakerKey = newSpeakerKey,
                    status = SegmentStatus.PENDING.name,
                )
            )
        }
    }

    fun updateSegmentEmotionAndTone(
        segment: DialogueSegmentEntity,
        emotion: String,
        toneLabel: String = segment.toneLabel,
    ) {
        viewModelScope.launch {
            repository.updateSegment(
                segment.copy(
                    emotion = emotion,
                    toneLabel = toneLabel,
                    status = SegmentStatus.PENDING.name,
                )
            )
        }
    }

    fun updateSegmentSpeedAndVolume(
        segment: DialogueSegmentEntity,
        speedOverride: Float,
        volumeGain: Float,
    ) {
        viewModelScope.launch {
            repository.updateSegment(
                segment.copy(
                    speedOverride = speedOverride.coerceIn(0.75f, 1.4f),
                    volumeGain = volumeGain.coerceIn(0.2f, 1.6f),
                )
            )
        }
    }

    fun updateSegmentThaiText(segment: DialogueSegmentEntity, newThaiText: String) {
        viewModelScope.launch {
            repository.updateSegment(
                segment.copy(
                    thaiText = newThaiText,
                    status = if (newThaiText.trim() == segment.thaiText.trim()) segment.status else SegmentStatus.PENDING.name,
                )
            )
        }
    }

    fun updateSegmentTiming(segment: DialogueSegmentEntity, startMs: Long, endMs: Long) {
        viewModelScope.launch {
            val safeStart = startMs.coerceAtLeast(0L)
            val safeEnd = endMs.coerceAtLeast(safeStart + 800L)
            repository.updateSegment(segment.copy(startMs = safeStart, endMs = safeEnd))
        }
    }

    fun addManualSegment(projectId: Long) {
        viewModelScope.launch {
            val speakers = repository.getSpeakers(projectId)
            val speakerKey = if (speakers.isEmpty()) {
                val defaultSpk = CharacterSpeakerEntity(
                    projectId = projectId,
                    speakerKey = "S1",
                    displayName = "ตัวละครหลัก",
                    gender = VoiceGender.FEMALE.name,
                    voiceId = "Kore",
                    colorIndex = 0,
                )
                repository.updateProject(
                    repository.getProject(projectId)?.copy(status = ProjectStatus.ANALYZED.name) ?: return@launch
                )
                // Insert default speaker directly via DAO helper
                repository.saveAnalysisResult(
                    projectId = projectId,
                    detectedLanguage = "กำหนดเอง",
                    speakers = listOf(defaultSpk),
                    segments = emptyList(),
                )
                "S1"
            } else {
                speakers.first().speakerKey
            }

            val existing = repository.getSegments(projectId)
            val nextStart = existing.maxOfOrNull { it.endMs + 400L } ?: 0L
            repository.addSegment(
                DialogueSegmentEntity(
                    projectId = projectId,
                    speakerKey = speakerKey,
                    orderIndex = existing.size,
                    startMs = nextStart,
                    endMs = nextStart + 3_000L,
                    originalText = "บทพูดเพิ่มเอง",
                    thaiText = "พิมพ์บทพากย์ภาษาไทยที่ต้องการตรงนี้",
                    emotion = "ปกติ",
                    lipSyncHint = "จังหวะปกติ",
                    status = SegmentStatus.PENDING.name,
                )
            )
        }
    }

    fun deleteSegment(segment: DialogueSegmentEntity) {
        viewModelScope.launch {
            MediaStorageHelper.deleteFileQuietly(segment.audioFilePath)
            repository.deleteSegment(segment.id)
        }
    }

    fun dubSingleSegment(segment: DialogueSegmentEntity) {
        viewModelScope.launch {
            _uiState.update { it.copy(errorMessage = null) }
            try {
                synthesizeAndSaveSegment(segment)
                rebuildMasterAudio(segment.projectId)
                _uiState.update { it.copy(bannerMessage = "สร้างเสียงพากย์บทนี้และปรับจังหวะเรียบร้อยแล้ว") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Single segment dub failed", e)
                repository.updateSegment(
                    segment.copy(
                        status = SegmentStatus.ERROR.name,
                        errorMessage = e.localizedMessage ?: "สร้างเสียงไม่สำเร็จ",
                    )
                )
                _uiState.update {
                    it.copy(errorMessage = e.localizedMessage ?: "สร้างเสียงพากย์ภาษาไทยไม่สำเร็จ")
                }
            }
        }
    }

    fun dubAllSegments(projectId: Long) {
        viewModelScope.launch {
            val segments = repository.getSegments(projectId)
            if (segments.isEmpty()) {
                _uiState.update { it.copy(errorMessage = "ยังไม่มีบทพูด กรุณาให้ AI แปลบทหรือเพิ่มบทพูดก่อนครับ") }
                return@launch
            }
            _uiState.update {
                it.copy(
                    isDubbingAll = true,
                    dubbingProgressCurrent = 0,
                    dubbingProgressTotal = segments.size,
                    errorMessage = null,
                    bannerMessage = null,
                    activeProcessingProjectId = projectId,
                    activeProcessingLabel = "กำลังพากย์เสียงไทย 0/${segments.size}…",
                )
            }
            var successCount = 0
            var firstError: String? = null
            try {
                segments.forEachIndexed { idx, seg ->
                    _uiState.update {
                        it.copy(
                            dubbingProgressCurrent = idx + 1,
                            activeProcessingLabel = "กำลังพากย์เสียงไทย ${idx + 1}/${segments.size}…",
                        )
                    }
                    try {
                        synthesizeAndSaveSegment(seg)
                        successCount++
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e(TAG, "Segment ${seg.id} dub failed", e)
                        if (firstError == null) {
                            firstError = e.localizedMessage ?: "สร้างเสียงพากย์ไม่สำเร็จ"
                        }
                        repository.updateSegment(
                            seg.copy(
                                status = SegmentStatus.ERROR.name,
                                errorMessage = e.localizedMessage ?: "สร้างเสียงไม่สำเร็จ",
                            )
                        )
                    }
                }

                if (successCount > 0) {
                    rebuildMasterAudio(projectId)
                    _uiState.update {
                        it.copy(
                            bannerMessage = if (successCount == segments.size) {
                                "พากย์เสียงไทยครบทั้ง $successCount บท พร้อมซิงก์จังหวะแล้ว!"
                            } else {
                                "พากย์สำเร็จ $successCount/${segments.size} บท ($firstError)"
                            }
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(errorMessage = firstError ?: "ไม่สามารถสร้างเสียงพากย์ได้ กรุณาลองใหม่อีกครั้ง")
                    }
                }
            } finally {
                _uiState.update {
                    it.copy(
                        isDubbingAll = false,
                        activeProcessingProjectId = null,
                        activeProcessingLabel = null,
                    )
                }
            }
        }
    }

    private suspend fun synthesizeAndSaveSegment(segment: DialogueSegmentEntity) {
        val speakers = repository.getSpeakers(segment.projectId)
        val speaker = speakers.firstOrNull { it.speakerKey == segment.speakerKey }
        val voice = VoiceCatalog.findById(speaker?.voiceId ?: "Kore")

        repository.updateSegment(
            segment.copy(status = SegmentStatus.GENERATING.name, errorMessage = null)
        )

        val dir = MediaStorageHelper.projectDir(appContext, segment.projectId)
        val outFile = File(dir, "seg_${segment.id}_${System.currentTimeMillis()}.wav")

        val synth = aiService.synthesizeThaiSpeech(
            thaiText = segment.thaiText,
            voiceProfile = voice,
            emotion = segment.emotion,
            outputWavFile = outFile,
            toneLabel = segment.toneLabel,
            speedOverride = segment.speedOverride,
        )

        // Delete old audio file if replaced
        if (segment.audioFilePath != synth.wavFilePath) {
            MediaStorageHelper.deleteFileQuietly(segment.audioFilePath)
        }

        repository.updateSegment(
            segment.copy(
                audioFilePath = synth.wavFilePath,
                audioDurationMs = synth.durationMs,
                status = SegmentStatus.READY.name,
                errorMessage = null,
            )
        )
    }

    private suspend fun rebuildMasterAudio(projectId: Long) {
        val project = repository.getProject(projectId) ?: return
        val segments = repository.getSegments(projectId)
        val clips = segments.mapNotNull { seg ->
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
        if (clips.isEmpty()) return

        val dir = MediaStorageHelper.projectDir(appContext, projectId)
        val masterFile = File(dir, "master_dub_${System.currentTimeMillis()}.wav")
        val oldMaster = project.masterDubAudioPath

        val mixed = ThaiAudioMixer.mixTimeline(
            clips = clips,
            videoDurationMs = project.durationMs,
            outputFile = masterFile,
            isImageProject = project.mediaType == MediaType.IMAGE.name,
            dubGain = project.dubVolume.coerceIn(0.2f, 1.5f),
        )

        // Save speed ratios back to segments so user sees exact lip-sync time alignment
        segments.forEach { seg ->
            mixed.segmentAdjustments[seg.id]?.let { (alignedMs, ratio) ->
                repository.updateSegment(
                    seg.copy(audioDurationMs = alignedMs, speedRatio = ratio)
                )
            }
        }

        val newStatus = if (project.status == ProjectStatus.EXPORTED.name) {
            ProjectStatus.EXPORTED.name
        } else {
            ProjectStatus.DUBBED.name
        }

        repository.updateProject(
            project.copy(
                masterDubAudioPath = mixed.masterWavPath,
                durationMs = if (project.mediaType == MediaType.IMAGE.name) mixed.totalDurationMs else project.durationMs,
                lipSyncEnvelopeJson = ThaiAudioMixer.envelopeToJson(mixed.lipSyncEnvelope),
                status = newStatus,
            )
        )
        MediaStorageHelper.deleteFileQuietly(oldMaster)
    }

    fun updateMixSettings(
        project: DubbingProjectEntity,
        lipSyncEnabled: Boolean,
        originalVolume: Float,
        dubVolume: Float,
    ) {
        viewModelScope.launch {
            repository.updateProject(
                project.copy(
                    lipSyncEnabled = lipSyncEnabled,
                    originalVolume = originalVolume.coerceIn(0f, 1f),
                    dubVolume = dubVolume.coerceIn(0.1f, 1.5f),
                )
            )
        }
    }

    fun exportDubbedVideo(projectId: Long) {
        viewModelScope.launch {
            val project = repository.getProject(projectId) ?: return@launch
            val masterPath = project.masterDubAudioPath
            if (masterPath.isNullOrBlank() || !File(masterPath).exists()) {
                _uiState.update { it.copy(errorMessage = "กรุณากดพากย์เสียงไทยก่อนส่งออกวิดีโอครับ") }
                return@launch
            }

            _uiState.update {
                it.copy(
                    isExporting = true,
                    exportProgress = 0,
                    errorMessage = null,
                    activeProcessingProjectId = projectId,
                    activeProcessingLabel = "กำลังรวมไฟล์วิดีโอพากย์ไทย…",
                )
            }
            try {
                // Ensure latest dub volume is baked cleanly into master audio
                rebuildMasterAudio(projectId)
                val refreshed = repository.getProject(projectId) ?: return@launch
                val finalMaster = refreshed.masterDubAudioPath ?: masterPath

                val exported = MediaExportService.exportDubbedMp4(
                    context = appContext,
                    projectTitle = refreshed.title,
                    mediaType = if (refreshed.mediaType == MediaType.IMAGE.name) MediaType.IMAGE else MediaType.VIDEO,
                    sourcePath = refreshed.sourcePath,
                    masterDubWavPath = finalMaster,
                    durationMs = refreshed.durationMs,
                    resolutionHeight = refreshed.exportResolution,
                    trimStartMs = refreshed.trimStartMs,
                    trimEndMs = refreshed.trimEndMs,
                    originalVolume = refreshed.originalVolume,
                    audioQuality = refreshed.audioQuality,
                    onProgress = { pct ->
                        _uiState.update {
                            it.copy(
                                exportProgress = pct,
                                activeProcessingLabel = "กำลังบันทึกวิดีโอ MP4 ($pct%)…",
                            )
                        }
                    }
                )

                repository.updateProject(
                    refreshed.copy(
                        exportedFilePath = exported.internalFilePath,
                        exportedVideoUri = exported.mediaStoreUri,
                        status = ProjectStatus.EXPORTED.name,
                    )
                )
                DubbingNotificationHelper.notifyCompletion(
                    context = appContext,
                    notificationId = 8000 + (projectId % 1000).toInt(),
                    title = "บันทึกวิดีโอสำเร็จแล้ว!",
                    content = "${refreshed.title} (${refreshed.exportResolution}p) อยู่ใน Movies/ThaiDubAI",
                )
                _uiState.update {
                    it.copy(
                        exportCompletedTitle = refreshed.title,
                        exportCompletedPath = exported.internalFilePath,
                        privateStorageBytes = MediaStorageHelper.getPrivateStorageBytes(appContext),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Export failed", e)
                _uiState.update {
                    it.copy(errorMessage = e.localizedMessage ?: "ดาวน์โหลด/ส่งออกวิดีโอไม่สำเร็จ")
                }
            } finally {
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        activeProcessingProjectId = null,
                        activeProcessingLabel = null,
                    )
                }
            }
        }
    }

    fun exportSubtitlesSrt(projectId: Long) {
        viewModelScope.launch {
            val project = repository.getProject(projectId) ?: return@launch
            val segments = repository.getSegments(projectId)
            _uiState.update { it.copy(isExportingSrt = true, errorMessage = null) }
            try {
                val info = SubtitleExporter.exportSrtFile(appContext, project.title, segments)
                _uiState.update {
                    it.copy(
                        lastExportedSrtPath = info.internalFilePath,
                        bannerMessage = "บันทึกซับไทย (.srt) ${info.cueCount} ประโยคไว้ที่ Downloads/ThaiDubAI แล้ว",
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "SRT export failed", e)
                _uiState.update {
                    it.copy(errorMessage = e.localizedMessage ?: "ส่งออกไฟล์ซับไตเติลไม่สำเร็จ")
                }
            } finally {
                _uiState.update { it.copy(isExportingSrt = false) }
            }
        }
    }

    fun exportAudioOnly(projectId: Long) {
        viewModelScope.launch {
            val project = repository.getProject(projectId) ?: return@launch
            val masterPath = project.masterDubAudioPath
            if (masterPath.isNullOrBlank() || !File(masterPath).exists()) {
                _uiState.update { it.copy(errorMessage = "กรุณากดพากย์เสียงไทยก่อนส่งออกไฟล์เสียงครับ") }
                return@launch
            }
            _uiState.update { it.copy(isExportingAudio = true, errorMessage = null) }
            try {
                rebuildMasterAudio(projectId)
                val latest = repository.getProject(projectId) ?: project
                val info = MediaExportService.exportAudioOnly(
                    context = appContext,
                    projectTitle = latest.title,
                    masterDubWavPath = latest.masterDubAudioPath ?: masterPath,
                )
                _uiState.update {
                    it.copy(
                        lastExportedAudioPath = info.internalFilePath,
                        bannerMessage = "บันทึกเฉพาะเสียงพากย์ (.wav) ไว้ที่ Music/ThaiDubAI แล้ว",
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Audio-only export failed", e)
                _uiState.update {
                    it.copy(errorMessage = e.localizedMessage ?: "ส่งออกไฟล์เสียงไม่สำเร็จ")
                }
            } finally {
                _uiState.update { it.copy(isExportingAudio = false) }
            }
        }
    }

    fun retryFailedSegments(projectId: Long) {
        viewModelScope.launch {
            val failed = repository.getSegments(projectId)
                .filter { it.status == SegmentStatus.ERROR.name || it.status == SegmentStatus.PENDING.name }
            if (failed.isEmpty()) {
                _uiState.update { it.copy(bannerMessage = "ทุกบทพากย์เสร็จสมบูรณ์แล้ว ไม่มีบทที่ค้าง") }
                return@launch
            }
            startBackgroundPipeline(projectId, reAnalyze = false)
        }
    }

    fun shareExportedVideo(filePath: String, title: String) {
        MediaExportService.shareExportedVideo(appContext, filePath, title)
    }

    fun shareExportedAudio(filePath: String, title: String) {
        MediaExportService.shareExportedAudio(appContext, filePath, title)
    }

    fun shareExportedSrt(filePath: String, title: String) {
        SubtitleExporter.shareSrtFile(appContext, filePath, title)
    }

    fun deleteAllPrivateFiles() {
        viewModelScope.launch {
            stopAudioPreview()
            val workManager = WorkManager.getInstance(appContext)
            projects.value.forEach { proj ->
                workManager.cancelUniqueWork(DubbingPipelineWorker.uniqueWorkName(proj.id))
                repository.deleteProject(proj.id)
            }
            val freed = MediaStorageHelper.deleteAllUserMedia(appContext)
            val freedMb = freed / (1024.0 * 1024.0)
            _uiState.update {
                it.copy(
                    privateStorageBytes = 0L,
                    lastExportedAudioPath = null,
                    lastExportedSrtPath = null,
                    bannerMessage = "ลบไฟล์วิดีโอ เสียง และแคชส่วนตัวทั้งหมดแล้ว (คืนพื้นที่ %.1f MB)".format(freedMb),
                )
            }
        }
    }

    fun previewVoiceSample(voice: ThaiVoiceProfile) {
        if (_uiState.value.activeVoicePreviewId == voice.id) {
            stopAudioPreview()
            return
        }
        viewModelScope.launch {
            stopAudioPreview()
            _uiState.update { it.copy(loadingVoicePreviewId = voice.id, errorMessage = null) }
            try {
                val sampleDir = File(appContext.cacheDir, "voice_samples").apply { mkdirs() }
                val sampleFile = File(sampleDir, "sample_${voice.id.lowercase()}.wav")
                if (!sampleFile.exists() || sampleFile.length() < 1000L) {
                    aiService.synthesizeThaiSpeech(
                        thaiText = voice.sampleLine,
                        voiceProfile = voice,
                        emotion = "ธรรมชาติ",
                        outputWavFile = sampleFile,
                    )
                }
                playWavFile(sampleFile.absolutePath) {
                    _uiState.update { it.copy(activeVoicePreviewId = null) }
                }
                _uiState.update { it.copy(activeVoicePreviewId = voice.id) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice sample preview failed", e)
                _uiState.update {
                    it.copy(errorMessage = e.localizedMessage ?: "ไม่สามารถสร้างตัวอย่างเสียงได้")
                }
            } finally {
                _uiState.update { it.copy(loadingVoicePreviewId = null) }
            }
        }
    }

    fun playSegmentAudio(segment: DialogueSegmentEntity) {
        val path = segment.audioFilePath ?: return
        if (!File(path).exists()) return
        if (_uiState.value.activeSegmentPlayId == segment.id) {
            stopAudioPreview()
            return
        }
        stopAudioPreview()
        playWavFile(path) {
            _uiState.update { it.copy(activeSegmentPlayId = null) }
        }
        _uiState.update { it.copy(activeSegmentPlayId = segment.id) }
    }

    private fun playWavFile(path: String, onFinished: () -> Unit) {
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(path)
                setOnCompletionListener {
                    it.release()
                    if (previewPlayer === it) previewPlayer = null
                    onFinished()
                }
                setOnErrorListener { player, _, _ ->
                    player.release()
                    if (previewPlayer === player) previewPlayer = null
                    onFinished()
                    true
                }
                prepare()
                start()
            }
            previewPlayer = mp
        }.onFailure {
            Log.e(TAG, "Failed playing wav file $path", it)
            onFinished()
        }
    }

    fun stopAudioPreview() {
        runCatching {
            previewPlayer?.stop()
            previewPlayer?.release()
        }
        previewPlayer = null
        _uiState.update { it.copy(activeVoicePreviewId = null, activeSegmentPlayId = null) }
    }

    override fun onCleared() {
        super.onCleared()
        stopAudioPreview()
    }
}

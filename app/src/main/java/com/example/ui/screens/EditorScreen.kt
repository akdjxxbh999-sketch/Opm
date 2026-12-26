package com.example.ui.screens

import android.Manifest
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import com.example.R
import com.example.data.CharacterSpeakerEntity
import com.example.data.DialogueSegmentEntity
import com.example.data.DubbingOptions
import com.example.data.DubbingProjectEntity
import com.example.data.MediaType
import com.example.data.SegmentStatus
import com.example.data.ThaiVoiceProfile
import com.example.data.VoiceCatalog
import com.example.ui.BouncyGlassButton
import com.example.ui.FeaturedCharacters
import com.example.ui.FormatUtils
import com.example.ui.GenderBadge
import com.example.ui.GlassCard
import com.example.ui.StatusPill
import com.example.ui.StudioUiState
import com.example.ui.ThaiDubViewModel
import com.example.ui.VoicePickerSheet
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurfaceSoft
import com.example.ui.theme.GlassSurfaceStrong
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.MintSuccessSoft
import com.example.ui.theme.RoseError
import com.example.ui.theme.RoseErrorSoft
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SkyBlueDeep
import com.example.ui.theme.SkyBlueSoft
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.SoftLavenderDeep
import com.example.ui.theme.SoftLavenderSoft
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.worker.DubbingNotificationHelper
import java.io.File

@Composable
fun EditorScreen(
    projectId: Long,
    viewModel: ThaiDubViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler {
        viewModel.stopAudioPreview()
        onBack()
    }

    val project by viewModel.observeProject(projectId).collectAsStateWithLifecycle(initialValue = null)
    val speakers by viewModel.observeSpeakers(projectId).collectAsStateWithLifecycle(initialValue = emptyList())
    val segments by viewModel.observeSegments(projectId).collectAsStateWithLifecycle(initialValue = emptyList())
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var sceneHint by remember { mutableStateOf("") }
    var editingSpeaker by remember { mutableStateOf<CharacterSpeakerEntity?>(null) }
    var renamingSpeaker by remember { mutableStateOf<CharacterSpeakerEntity?>(null) }
    var showRenameDialog by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Run background job whether notification permission is granted or not
        viewModel.startBackgroundPipeline(projectId, sceneHint, reAnalyze = false)
    }

    fun triggerBackgroundPipeline() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !DubbingNotificationHelper.hasNotificationPermission(context)
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.startBackgroundPipeline(projectId, sceneHint, reAnalyze = false)
        }
    }

    val currentProject = project ?: run {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            CircularProgressIndicator(color = SkyBlue)
        }
        return
    }

    val isImage = currentProject.mediaType == MediaType.IMAGE.name

    Column(modifier = modifier.fillMaxSize()) {
        // iOS Frosted Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            IconButton(
                onClick = {
                    viewModel.stopAudioPreview()
                    onBack()
                },
                modifier = Modifier.testTag("editor_back_button"),
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = TextPrimary,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = currentProject.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${if (isImage) "รูปภาพ" else "วิดีโอ"} • ${currentProject.sourceLanguage} • ${FormatUtils.formatMs(currentProject.durationMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
            IconButton(
                onClick = { showRenameDialog = true },
                modifier = Modifier.testTag("editor_rename_button"),
            ) {
                Icon(
                    Icons.Rounded.Edit,
                    contentDescription = "เปลี่ยนชื่อโปรเจกต์",
                    tint = TextSecondary,
                )
            }
        }

        // Status / Error Banner
        if (uiState.errorMessage != null) {
            Surface(
                color = RoseErrorSoft,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .border(0.8.dp, RoseError.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                    .clickable { viewModel.clearBanner() },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = RoseError, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = uiState.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = RoseError,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        } else if (uiState.bannerMessage != null) {
            Surface(
                color = MintSuccessSoft,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .border(0.8.dp, MintSuccess.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                    .clickable { viewModel.clearBanner() },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MintSuccess, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = uiState.bannerMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MintSuccess,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // iOS Segmented Glass Control
        val tabs = listOf("1. แยกบท", "2. พากย์ไทย", "3. ดู & โหลด")
        Surface(
            color = GlassSurfaceSoft,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .border(1.dp, Color.White, RoundedCornerShape(16.dp)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                tabs.forEachIndexed { idx, title ->
                    val selected = selectedTab == idx
                    Surface(
                        color = if (selected) Color.White else Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                        shadowElevation = if (selected) 3.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedTab = idx }
                            .testTag("editor_tab_$idx"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(vertical = 13.dp),
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) SkyBlueDeep else TextSecondary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            when (selectedTab) {
                0 -> {
                    item {
                        ScriptAnalyzeHeader(
                            project = currentProject,
                            isImage = isImage,
                            sceneHint = sceneHint,
                            onSceneHintChange = { sceneHint = it },
                            isAnalyzing = uiState.isAnalyzing,
                            onAnalyze = { viewModel.analyzeProjectWithAi(projectId, sceneHint) },
                            onStartBackground = { triggerBackgroundPipeline() },
                            onCancelBackground = { viewModel.cancelBackgroundWork(projectId) },
                            onUpdateTrim = { s, e -> viewModel.updateProjectTrim(currentProject, s, e) },
                        )
                    }

                    if (speakers.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "${stringResource(R.string.label_characters)} (${speakers.size} คน) • แตะเปลี่ยนเสียง",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(speakers, key = { it.id }) { spk ->
                                        val voice = VoiceCatalog.findById(spk.voiceId)
                                        val color = FormatUtils.speakerColor(spk.colorIndex)
                                        val featured = FeaturedCharacters.findByVoiceId(spk.voiceId)
                                        GlassCard(
                                            cornerRadius = 18.dp,
                                            borderColor = color.copy(alpha = 0.35f),
                                            shadowElevation = 3.dp,
                                            onClick = { editingSpeaker = spk },
                                            modifier = Modifier.testTag("speaker_chip_${spk.speakerKey}"),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            ) {
                                                if (featured != null) {
                                                    AsyncImage(
                                                        model = featured.avatarRes,
                                                        contentDescription = voice.thaiName,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier
                                                            .size(36.dp)
                                                            .clip(CircleShape),
                                                    )
                                                } else {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier
                                                            .size(36.dp)
                                                            .clip(CircleShape)
                                                            .background(color.copy(alpha = 0.14f)),
                                                    ) {
                                                        Icon(
                                                            Icons.Rounded.RecordVoiceOver,
                                                            contentDescription = null,
                                                            tint = color,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                }
                                                Spacer(Modifier.width(10.dp))
                                                Column {
                                                    Text(
                                                        text = spk.displayName,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = TextPrimary,
                                                    )
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Text(
                                                            text = voice.thaiName,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = color,
                                                        )
                                                        Spacer(Modifier.width(6.dp))
                                                        GenderBadge(voice.gender)
                                                    }
                                                }
                                                Spacer(Modifier.width(4.dp))
                                                IconButton(
                                                    onClick = { renamingSpeaker = spk },
                                                    modifier = Modifier.testTag("rename_speaker_${spk.speakerKey}"),
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.Edit,
                                                        contentDescription = "เปลี่ยนชื่อตัวละคร",
                                                        tint = TextMuted,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "${stringResource(R.string.label_dialogue)} (${segments.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(
                                onClick = { viewModel.addManualSegment(projectId) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("add_segment_button"),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.action_add_line))
                            }
                        }
                    }

                    items(segments, key = { it.id }) { seg ->
                        val spk = speakers.firstOrNull { it.speakerKey == seg.speakerKey }
                        DialogueSegmentCard(
                            segment = seg,
                            speaker = spk,
                            allSpeakers = speakers,
                            isPlaying = uiState.activeSegmentPlayId == seg.id,
                            onTextChange = { viewModel.updateSegmentThaiText(seg, it) },
                            onSpeakerChange = { key -> viewModel.reassignSegmentSpeaker(seg, key) },
                            onEmotionChange = { emo -> viewModel.updateSegmentEmotionAndTone(seg, emo, seg.toneLabel) },
                            onToneChange = { tone -> viewModel.updateSegmentEmotionAndTone(seg, seg.emotion, tone) },
                            onSpeedVolumeChange = { spd, vol -> viewModel.updateSegmentSpeedAndVolume(seg, spd, vol) },
                            onDubLine = { updatedText ->
                                val latestSeg = if (updatedText != seg.thaiText) {
                                    viewModel.updateSegmentThaiText(seg, updatedText)
                                    seg.copy(thaiText = updatedText)
                                } else seg
                                viewModel.dubSingleSegment(latestSeg)
                            },
                            onPlayLine = { viewModel.playSegmentAudio(seg) },
                            onDeleteLine = { viewModel.deleteSegment(seg) },
                        )
                    }

                    if (segments.isNotEmpty()) {
                        item {
                            BouncyGlassButton(
                                onClick = { selectedTab = 1 },
                                cornerRadius = 18.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("go_to_dub_tab_button"),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Mic, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("ถัดไป: พากย์เสียงไทย & ซิงก์ปาก", color = Color.White, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        DubAndSyncPane(
                            project = currentProject,
                            speakers = speakers,
                            segments = segments,
                            uiState = uiState,
                            onDubAll = { viewModel.dubAllSegments(projectId) },
                            onRetryFailed = { viewModel.retryFailedSegments(projectId) },
                            onUpdateMix = { lipSync, origVol, dubVol ->
                                viewModel.updateMixSettings(currentProject, lipSync, origVol, dubVol)
                            },
                            onGoPreview = { selectedTab = 2 },
                        )
                    }
                }

                2 -> {
                    item {
                        PreviewExportPane(
                            project = currentProject,
                            segments = segments,
                            uiState = uiState,
                            onUpdateSubtitle = { enabled, sizeSp, pos ->
                                viewModel.updateSubtitleSettings(currentProject, enabled, sizeSp, pos)
                            },
                            onUpdateExportPrefs = { res, qual ->
                                viewModel.updateExportPreferences(currentProject, res, qual)
                            },
                            onExportVideo = { viewModel.exportDubbedVideo(projectId) },
                            onExportAudioOnly = { viewModel.exportAudioOnly(projectId) },
                            onExportSrt = { viewModel.exportSubtitlesSrt(projectId) },
                            onShareVideo = { path, title -> viewModel.shareExportedVideo(path, title) },
                            onShareAudio = { path, title -> viewModel.shareExportedAudio(path, title) },
                            onShareSrt = { path, title -> viewModel.shareExportedSrt(path, title) },
                        )
                    }
                }
            }
        }
    }

    editingSpeaker?.let { spk ->
        VoicePickerSheet(
            selectedVoiceId = spk.voiceId,
            activePreviewId = uiState.activeVoicePreviewId,
            loadingPreviewId = uiState.loadingVoicePreviewId,
            onPreview = { viewModel.previewVoiceSample(it) },
            onSelect = { voice: ThaiVoiceProfile ->
                viewModel.updateSpeakerVoice(spk, voice)
                editingSpeaker = null
            },
            onDismiss = { editingSpeaker = null },
        )
    }

    renamingSpeaker?.let { spk ->
        var draftName by remember(spk.id) { mutableStateOf(spk.displayName) }
        AlertDialog(
            onDismissRequest = { renamingSpeaker = null },
            containerColor = GlassSurfaceStrong,
            shape = RoundedCornerShape(26.dp),
            title = { Text("เปลี่ยนชื่อตัวละคร", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it },
                    singleLine = true,
                    label = { Text("ชื่อตัวละคร") },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateSpeakerName(spk, draftName)
                        renamingSpeaker = null
                    }
                ) {
                    Text("บันทึก", color = SkyBlueDeep, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingSpeaker = null }) {
                    Text("ยกเลิก", color = TextSecondary)
                }
            },
        )
    }

    if (showRenameDialog) {
        var draftTitle by remember(currentProject.title) { mutableStateOf(currentProject.title) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = GlassSurfaceStrong,
            shape = RoundedCornerShape(26.dp),
            title = { Text("เปลี่ยนชื่อโปรเจกต์", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it },
                    singleLine = true,
                    label = { Text("ชื่อโปรเจกต์") },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.renameProject(currentProject, draftTitle)
                        showRenameDialog = false
                    }
                ) {
                    Text("บันทึก", color = SkyBlueDeep, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("ยกเลิก", color = TextSecondary)
                }
            },
        )
    }

    if (uiState.exportCompletedPath != null) {
        AlertDialog(
            onDismissRequest = { viewModel.clearExportDialog() },
            containerColor = GlassSurfaceStrong,
            shape = RoundedCornerShape(26.dp),
            icon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MintSuccess) },
            title = { Text(stringResource(R.string.export_success_title), color = TextPrimary) },
            text = { Text(stringResource(R.string.export_success_desc), color = TextSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val p = uiState.exportCompletedPath!!
                        val t = uiState.exportCompletedTitle ?: currentProject.title
                        viewModel.clearExportDialog()
                        viewModel.shareExportedVideo(p, t)
                    }
                ) {
                    Text("แชร์ทันที", color = SkyBlueDeep, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.clearExportDialog() }) {
                    Text("ตกลง", color = TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun ScriptAnalyzeHeader(
    project: DubbingProjectEntity,
    isImage: Boolean,
    sceneHint: String,
    onSceneHintChange: (String) -> Unit,
    isAnalyzing: Boolean,
    onAnalyze: () -> Unit,
    onStartBackground: () -> Unit,
    onCancelBackground: () -> Unit,
    onUpdateTrim: (Long, Long) -> Unit,
) {
    val isJobActive = project.jobStage in listOf("QUEUED", "ANALYZING", "ANALYZED", "DUBBING", "MIXING", "RETRYING")
    val stageThai = when (project.jobStage) {
        "QUEUED" -> "กำลังรอคิวประมวลผล…"
        "ANALYZING" -> "กำลังแยกตัวละคร & แปลบทไทย"
        "ANALYZED" -> "แปลบทเสร็จแล้ว กำลังเริ่มพากย์"
        "DUBBING" -> "กำลังสร้างเสียงพากย์ไทย"
        "MIXING" -> "กำลังซิงก์จังหวะ & Lip Sync AI"
        "RETRYING" -> "กำลังลองเชื่อมต่อใหม่…"
        "DONE" -> "ประมวลผลเบื้องหลังเสร็จสมบูรณ์"
        "FAILED" -> "ประมวลผลไม่สำเร็จ กดลองใหม่ได้"
        else -> ""
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassCard(
            cornerRadius = 22.dp,
            shadowElevation = 5.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(width = 80.dp, height = 56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SkyBlueSoft)
                    ) {
                        val thumb = project.thumbnailPath?.let { File(it) }
                        if (thumb != null && thumb.exists()) {
                            AsyncImage(
                                model = thumb,
                                contentDescription = project.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        StatusPill(
                            label = FormatUtils.statusLabel(project.status),
                            color = FormatUtils.statusColor(project.status),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isImage) {
                                "AI จะแต่งบทละครไทยให้เหมาะกับภาพนี้"
                            } else {
                                "AI จะฟังเสียง แยกตัวละคร และแปลบทไทยให้อัตโนมัติ"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }

                // Pre-Dub Video Preview (toggleable so user can verify clip & trim range before AI analysis)
                if (!isImage && File(project.sourcePath).exists()) {
                    var showPrePreview by remember { mutableStateOf(false) }
                    TextButton(
                        onClick = { showPrePreview = !showPrePreview },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("toggle_pre_dub_preview"),
                    ) {
                        Icon(
                            imageVector = if (showPrePreview) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = null,
                            tint = SkyBlueDeep,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (showPrePreview) "ซ่อนตัวอย่างวิดีโอก่อนพากย์" else "ดูตัวอย่างวิดีโอก่อนเริ่มพากย์",
                            color = SkyBlueDeep,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    if (showPrePreview) {
                        PreDubVideoPreviewPlayer(
                            sourcePath = project.sourcePath,
                            trimStartMs = project.trimStartMs,
                            trimEndMs = project.trimEndMs,
                            durationMs = project.durationMs,
                        )
                    }
                }

                // Video Trim Range Selector
                if (!isImage && project.durationMs >= 3_000L) {
                    val dur = project.durationMs.toFloat()
                    val initEnd = if (project.trimEndMs > project.trimStartMs + 500L) {
                        project.trimEndMs.toFloat().coerceAtMost(dur)
                    } else dur
                    var range by remember(project.durationMs, project.trimStartMs, project.trimEndMs) {
                        mutableStateOf(project.trimStartMs.toFloat().coerceIn(0f, dur)..initEnd)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.ContentCut, contentDescription = null, tint = SkyBlueDeep, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "ช่วงเวลาที่จะพากย์: ${FormatUtils.formatMs(range.start.toLong())} - ${FormatUtils.formatMs(range.endInclusive.toLong())}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SkyBlueDeep,
                            )
                        }
                        RangeSlider(
                            value = range,
                            onValueChange = { range = it },
                            valueRange = 0f..dur,
                            onValueChangeFinished = {
                                onUpdateTrim(range.start.toLong(), range.endInclusive.toLong())
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = SkyBlue,
                                activeTrackColor = SkyBlue,
                                inactiveTrackColor = SkyBlueSoft,
                            ),
                        )
                    }
                }

                if (isImage) {
                    OutlinedTextField(
                        value = sceneHint,
                        onValueChange = onSceneHintChange,
                        label = { Text("แนวเรื่องหรืออารมณ์ฉาก (ไม่บังคับ)") },
                        placeholder = { Text("เช่น ดราม่าซึ้ง หรือคอมเมดี้สดใส") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                BouncyGlassButton(
                    onClick = onAnalyze,
                    enabled = !isAnalyzing && !isJobActive,
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("analyze_ai_button"),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isAnalyzing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.White,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("AI กำลังฟังและแปลบทไทย…", color = Color.White, fontWeight = FontWeight.SemiBold)
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isImage) {
                                    stringResource(R.string.action_generate_script_image)
                                } else {
                                    stringResource(R.string.action_analyze_ai)
                                },
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                // One-Tap Background Pipeline Trigger
                OutlinedButton(
                    onClick = { if (isJobActive) onCancelBackground() else onStartBackground() },
                    enabled = !isAnalyzing,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("background_pipeline_button"),
                ) {
                    Icon(
                        imageVector = if (isJobActive) Icons.Rounded.Stop else Icons.Rounded.CloudDone,
                        contentDescription = null,
                        tint = if (isJobActive) RoseError else SoftLavenderDeep,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isJobActive) "ยกเลิกการประมวลผลเบื้องหลัง" else "ประมวลผลอัตโนมัติในเบื้องหลัง (ปิดหน้าจอได้)",
                        color = if (isJobActive) RoseError else SoftLavenderDeep,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        // Persistent Room-backed Background Job Status Card
        if (project.jobStage != "IDLE") {
            GlassCard(
                cornerRadius = 18.dp,
                borderColor = when (project.jobStage) {
                    "FAILED" -> RoseError.copy(alpha = 0.4f)
                    "DONE" -> MintSuccess.copy(alpha = 0.4f)
                    else -> SoftLavender.copy(alpha = 0.4f)
                },
                shadowElevation = 3.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stageThai,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = when (project.jobStage) {
                                "FAILED" -> RoseError
                                "DONE" -> MintSuccess
                                else -> SoftLavenderDeep
                            },
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${project.jobProgressPct}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (project.jobProgressPct / 100f).coerceIn(0f, 1f) },
                        color = when (project.jobStage) {
                            "FAILED" -> RoseError
                            "DONE" -> MintSuccess
                            else -> SoftLavender
                        },
                        trackColor = SoftLavenderSoft,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                    )
                    if (!project.jobError.isNullOrBlank()) {
                        Text(
                            text = project.jobError,
                            style = MaterialTheme.typography.bodySmall,
                            color = RoseError,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun PreDubVideoPreviewPlayer(
    sourcePath: String,
    trimStartMs: Long,
    trimEndMs: Long,
    durationMs: Long,
) {
    val context = LocalContext.current
    val player = remember(sourcePath, trimStartMs, trimEndMs, durationMs) {
        ExoPlayer.Builder(context).build().apply {
            val builder = MediaItem.Builder().setUri(Uri.fromFile(File(sourcePath)))
            if (trimEndMs > trimStartMs + 500L && trimEndMs <= durationMs) {
                builder.setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(trimStartMs.coerceAtLeast(0L))
                        .setEndPositionMs(trimEndMs)
                        .build()
                )
            }
            setMediaItem(builder.build())
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
        }
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF141824))
            .testTag("pre_dub_video_player")
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = true
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            update = { pv -> pv.player = player },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun DialogueSegmentCard(
    segment: DialogueSegmentEntity,
    speaker: CharacterSpeakerEntity?,
    allSpeakers: List<CharacterSpeakerEntity>,
    isPlaying: Boolean,
    onTextChange: (String) -> Unit,
    onSpeakerChange: (String) -> Unit,
    onEmotionChange: (String) -> Unit,
    onToneChange: (String) -> Unit,
    onSpeedVolumeChange: (Float, Float) -> Unit,
    onDubLine: (String) -> Unit,
    onPlayLine: () -> Unit,
    onDeleteLine: () -> Unit,
) {
    val spkColor = FormatUtils.speakerColor(speaker?.colorIndex ?: 0)
    val voice = VoiceCatalog.findById(speaker?.voiceId ?: "Kore")
    val isReady = segment.status == SegmentStatus.READY.name && !segment.audioFilePath.isNullOrBlank()
    val isGenerating = segment.status == SegmentStatus.GENERATING.name
    val isError = segment.status == SegmentStatus.ERROR.name
    var showTunePanel by remember { mutableStateOf(false) }
    var speedDraft by remember(segment.speedOverride) { mutableFloatStateOf(segment.speedOverride) }
    var volDraft by remember(segment.volumeGain) { mutableFloatStateOf(segment.volumeGain) }
    // Local draft prevents Room round-trips on every Thai vowel/tone keystroke (fixes IME cursor jump)
    var draftText by remember(segment.id) { mutableStateOf(segment.thaiText) }
    LaunchedEffect(segment.thaiText) {
        if (segment.thaiText != draftText && draftText.isEmpty()) {
            draftText = segment.thaiText
        }
    }
    LaunchedEffect(draftText) {
        if (draftText != segment.thaiText) {
            delay(450L)
            onTextChange(draftText)
        }
    }

    GlassCard(
        cornerRadius = 20.dp,
        borderColor = if (isError) RoseError else spkColor.copy(alpha = 0.25f),
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = spkColor.copy(alpha = 0.12f), shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = "${speaker?.displayName ?: segment.speakerKey} (${voice.thaiName})",
                        style = MaterialTheme.typography.labelSmall,
                        color = spkColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${FormatUtils.formatMsDetailed(segment.startMs)} - ${FormatUtils.formatMsDetailed(segment.endMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { showTunePanel = !showTunePanel },
                    modifier = Modifier.testTag("tune_seg_${segment.id}"),
                ) {
                    Icon(
                        imageVector = if (showTunePanel) Icons.Rounded.ExpandLess else Icons.Rounded.Tune,
                        contentDescription = "ปรับอารมณ์ ความเร็ว และตัวละคร",
                        tint = if (showTunePanel) SkyBlueDeep else TextMuted,
                        modifier = Modifier.size(19.dp),
                    )
                }
                IconButton(
                    onClick = onDeleteLine,
                    modifier = Modifier.testTag("delete_seg_${segment.id}"),
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_line),
                        tint = TextMuted,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (segment.originalText.isNotBlank() && segment.originalText != "—") {
                Text(
                    text = "ต้นฉบับ: ${segment.originalText}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }

            OutlinedTextField(
                value = draftText,
                onValueChange = { draftText = it },
                label = { Text("บทพากย์ภาษาไทย") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("seg_text_${segment.id}"),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(label = segment.emotion, color = SkyBlueDeep)
                if (segment.toneLabel.isNotBlank() && segment.toneLabel != "ปกติ") {
                    StatusPill(label = "โทน${segment.toneLabel}", color = Color(0xFF5A67D8))
                }
                StatusPill(label = segment.lipSyncHint, color = SoftLavenderDeep)
                if (segment.speedRatio > 1.03f || segment.speedRatio < 0.97f) {
                    StatusPill(
                        label = "จังหวะ %.2fx".format(segment.speedRatio),
                        color = if (segment.speedRatio >= 1.28f) RoseError else MintSuccess,
                    )
                }
            }

            // Expandable voice tuning panel (speaker reassign, emotions, speed & volume)
            if (showTunePanel) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GlassSurfaceSoft)
                        .padding(10.dp),
                ) {
                    if (allSpeakers.size > 1) {
                        Text("สลับตัวละครที่พูด:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(allSpeakers, key = { it.speakerKey }) { s ->
                                val selected = s.speakerKey == segment.speakerKey
                                Surface(
                                    color = if (selected) SkyBlueSoft else Color.White,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .border(0.8.dp, if (selected) SkyBlue else GlassBorder, RoundedCornerShape(999.dp))
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { onSpeakerChange(s.speakerKey) },
                                ) {
                                    Text(
                                        text = s.displayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) SkyBlueDeep else TextSecondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }

                    Text("อารมณ์เสียงพากย์:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(DubbingOptions.emotions) { emo ->
                            val selected = segment.emotion == emo
                            Surface(
                                color = if (selected) SoftLavenderSoft else Color.White,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .border(0.8.dp, if (selected) SoftLavender else GlassBorder, RoundedCornerShape(999.dp))
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { onEmotionChange(emo) },
                            ) {
                                Text(
                                    text = emo,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) SoftLavenderDeep else TextSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }

                    Text("โทนเสียง:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(DubbingOptions.tones) { tone ->
                            val selected = segment.toneLabel == tone
                            Surface(
                                color = if (selected) SkyBlueSoft else Color.White,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .border(0.8.dp, if (selected) SkyBlue else GlassBorder, RoundedCornerShape(999.dp))
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { onToneChange(tone) },
                            ) {
                                Text(
                                    text = tone,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) SkyBlueDeep else TextSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }

                    Text(
                        text = "ความเร็วเฉพาะประโยค: %.2fx".format(speedDraft),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                    )
                    Slider(
                        value = speedDraft,
                        onValueChange = { speedDraft = it },
                        onValueChangeFinished = { onSpeedVolumeChange(speedDraft, volDraft) },
                        valueRange = 0.75f..1.4f,
                    )
                    Text(
                        text = "ความดังเฉพาะประโยค: ${(volDraft * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                    )
                    Slider(
                        value = volDraft,
                        onValueChange = { volDraft = it },
                        onValueChangeFinished = { onSpeedVolumeChange(speedDraft, volDraft) },
                        valueRange = 0.4f..1.5f,
                    )
                }
            }

            if (isError && !segment.errorMessage.isNullOrBlank()) {
                Text(
                    text = segment.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = RoseError,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = { onDubLine(draftText) },
                    enabled = !isGenerating,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = SkyBlueSoft,
                        contentColor = SkyBlueDeep,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dub_seg_${segment.id}"),
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = SkyBlueDeep)
                        Spacer(Modifier.width(6.dp))
                        Text("กำลังสร้างเสียง…")
                    } else {
                        Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isReady) "พากย์ใหม่" else "สร้างเสียงบทนี้")
                    }
                }
                if (isReady) {
                    OutlinedButton(
                        onClick = onPlayLine,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("play_seg_${segment.id}"),
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_line),
                            tint = SoftLavenderDeep,
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (isPlaying) "หยุด" else "ฟัง", color = SoftLavenderDeep)
                    }
                }
            }
        }
    }
}

@Composable
private fun DubAndSyncPane(
    project: DubbingProjectEntity,
    speakers: List<CharacterSpeakerEntity>,
    segments: List<DialogueSegmentEntity>,
    uiState: StudioUiState,
    onDubAll: () -> Unit,
    onRetryFailed: () -> Unit,
    onUpdateMix: (Boolean, Float, Float) -> Unit,
    onGoPreview: () -> Unit,
) {
    val readyCount = segments.count { it.status == SegmentStatus.READY.name }
    var lipSync by remember(project.lipSyncEnabled) { mutableStateOf(project.lipSyncEnabled) }
    var origVol by remember(project.originalVolume) { mutableStateOf(project.originalVolume) }
    var dubVol by remember(project.dubVolume) { mutableStateOf(project.dubVolume) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        GlassCard(cornerRadius = 22.dp, shadowElevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = SkyBlueDeep)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "สร้างเสียงพากย์ไทยอัตโนมัติ",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                }
                Text(
                    text = "สร้างเสียงพากย์จริงด้วย AI ครบทั้ง $readyCount/${segments.size} บท พร้อมปรับจังหวะการพูดอัตโนมัติ",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )

                if (uiState.isDubbingAll) {
                    val progress = if (uiState.dubbingProgressTotal > 0) {
                        uiState.dubbingProgressCurrent.toFloat() / uiState.dubbingProgressTotal.toFloat()
                    } else 0f
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        color = SoftLavender,
                        trackColor = SoftLavenderSoft,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp)),
                    )
                    Text(
                        text = "กำลังพากย์บทที่ ${uiState.dubbingProgressCurrent}/${uiState.dubbingProgressTotal}…",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftLavenderDeep,
                    )
                }

                BouncyGlassButton(
                    onClick = onDubAll,
                    enabled = !uiState.isDubbingAll && segments.isNotEmpty(),
                    cornerRadius = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("dub_all_button"),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Mic, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (uiState.isDubbingAll) "กำลังพากย์เสียง…" else stringResource(R.string.action_dub_all),
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                val errorCount = segments.count { it.status == SegmentStatus.ERROR.name }
                if (errorCount > 0) {
                    OutlinedButton(
                        onClick = onRetryFailed,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("retry_failed_segments_button"),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = RoseError, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("ลองใหม่เฉพาะบทที่ล้มเหลว ($errorCount บท)", color = RoseError)
                    }
                }
            }
        }

        // Quality & Lip-Sync Timing Audit Card
        if (segments.isNotEmpty()) {
            val fastLines = segments.filter { it.status == SegmentStatus.READY.name && it.speedRatio >= 1.28f }
            val errorLines = segments.count { it.status == SegmentStatus.ERROR.name }
            val pendingLines = segments.count { it.status == SegmentStatus.PENDING.name }
            GlassCard(
                cornerRadius = 20.dp,
                borderColor = if (errorLines > 0 || fastLines.isNotEmpty()) RoseError.copy(alpha = 0.35f) else MintSuccess.copy(alpha = 0.35f),
                shadowElevation = 3.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lipsync_audit_card"),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (errorLines > 0 || fastLines.isNotEmpty()) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (errorLines > 0 || fastLines.isNotEmpty()) RoseError else MintSuccess,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "ตรวจสอบเสียง & จังหวะ Lip Sync",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                        )
                    }
                    Text(
                        text = "พร้อม $readyCount • รอสร้าง $pendingLines • ผิดพลาด $errorLines บท",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    if (fastLines.isNotEmpty()) {
                        Text(
                            text = "พบ ${fastLines.size} บทที่เสียงถูกเร่งเร็ว (>=1.28x) แนะนำให้ย่อคำแปลไทยให้กระชับลงในแท็บ 1 แล้วกด 'พากย์ใหม่' เฉพาะบทนั้นเพื่อให้ฟังเป็นธรรมชาติและตรงปากขึ้น",
                            style = MaterialTheme.typography.bodySmall,
                            color = RoseError,
                        )
                    } else if (readyCount == segments.size && errorLines == 0) {
                        Text(
                            text = "ความเร็วและจังหวะเสียงพากย์ทุกบทอยู่ในเกณฑ์ธรรมชาติ พร้อมดูตัวอย่างและส่งออกได้",
                            style = MaterialTheme.typography.bodySmall,
                            color = MintSuccess,
                        )
                    }
                    Text(
                        text = stringResource(R.string.lip_sync_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftLavenderDeep,
                    )
                }
            }
        }

        if (segments.isNotEmpty()) {
            GlassCard(cornerRadius = 22.dp, shadowElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "ไทม์ไลน์จังหวะเสียงตัวละคร",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                    )
                    val total = project.durationMs.coerceAtLeast(segments.maxOf { it.endMs }).coerceAtLeast(1_000L)
                    segments.forEach { seg ->
                        val spk = speakers.firstOrNull { it.speakerKey == seg.speakerKey }
                        val color = FormatUtils.speakerColor(spk?.colorIndex ?: 0)
                        val startFrac = (seg.startMs.toFloat() / total).coerceIn(0f, 0.95f)
                        val widthFrac = ((seg.endMs - seg.startMs).toFloat() / total).coerceIn(0.05f, 1f - startFrac)
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${spk?.displayName ?: seg.speakerKey}: ${FormatUtils.formatMs(seg.startMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = color,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = if (seg.status == SegmentStatus.READY.name) "พร้อม (%.2fx)".format(seg.speedRatio) else "รอสร้างเสียง",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (seg.status == SegmentStatus.READY.name) MintSuccess else TextMuted,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(GlassSurfaceSoft)
                            ) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    if (startFrac > 0.001f) Spacer(modifier = Modifier.weight(startFrac))
                                    Box(
                                        modifier = Modifier
                                            .weight(widthFrac)
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(color)
                                    )
                                    val tail = (1f - startFrac - widthFrac).coerceAtLeast(0f)
                                    if (tail > 0.001f) Spacer(modifier = Modifier.weight(tail))
                                }
                            }
                        }
                    }
                }
            }
        }

        GlassCard(cornerRadius = 22.dp, shadowElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.label_lip_sync_mode),
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                        )
                        Text(
                            text = "เปิดระบบไกด์ปากขยับในพรีวิว",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    Switch(
                        checked = lipSync,
                        onCheckedChange = {
                            lipSync = it
                            onUpdateMix(it, origVol, dubVol)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = SoftLavender,
                        ),
                    )
                }

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "${stringResource(R.string.label_original_volume)}: ${(origVol * 100).toInt()}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = {
                                origVol = 0f
                                onUpdateMix(lipSync, 0f, dubVol)
                            },
                            modifier = Modifier.testTag("mute_original_button"),
                        ) {
                            Icon(Icons.Rounded.VolumeOff, contentDescription = null, modifier = Modifier.size(16.dp), tint = TextSecondary)
                            Spacer(Modifier.width(4.dp))
                            Text("ปิดเสียงต้นฉบับ", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                    Slider(
                        value = origVol,
                        onValueChange = { origVol = it },
                        onValueChangeFinished = { onUpdateMix(lipSync, origVol, dubVol) },
                        colors = SliderDefaults.colors(
                            thumbColor = SoftLavender,
                            activeTrackColor = SoftLavender,
                            inactiveTrackColor = SoftLavenderSoft,
                        ),
                    )
                }

                Column {
                    Text(
                        text = "${stringResource(R.string.label_dub_volume)}: ${(dubVol * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                    )
                    Slider(
                        value = dubVol,
                        onValueChange = { dubVol = it },
                        onValueChangeFinished = { onUpdateMix(lipSync, origVol, dubVol) },
                        valueRange = 0.2f..1.4f,
                        colors = SliderDefaults.colors(
                            thumbColor = SkyBlue,
                            activeTrackColor = SkyBlue,
                            inactiveTrackColor = SkyBlueSoft,
                        ),
                    )
                }
            }
        }

        BouncyGlassButton(
            onClick = onGoPreview,
            useGradient = false,
            containerColor = SoftLavender,
            cornerRadius = 18.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("go_to_preview_tab_button"),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_preview_video), color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

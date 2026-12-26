package com.example.ui.screens

import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DialogueSegmentEntity
import com.example.data.DubbingOptions
import com.example.data.DubbingProjectEntity
import com.example.data.MediaType
import com.example.media.ThaiAudioMixer
import com.example.ui.BouncyGlassButton
import com.example.ui.FormatUtils
import com.example.ui.GlassCard
import com.example.ui.LipSyncMouthGuide
import com.example.ui.LipSyncWaveformBar
import com.example.ui.StudioUiState
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurfaceSoft
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.MintSuccessSoft
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SkyBlueDeep
import com.example.ui.theme.SkyBlueSoft
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.SoftLavenderDeep
import com.example.ui.theme.SoftLavenderSoft
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.io.File

@OptIn(UnstableApi::class)
@Composable
fun PreviewExportPane(
    project: DubbingProjectEntity,
    segments: List<DialogueSegmentEntity>,
    uiState: StudioUiState,
    onUpdateSubtitle: (Boolean, Float, String) -> Unit,
    onUpdateExportPrefs: (Int, String) -> Unit,
    onExportVideo: () -> Unit,
    onExportAudioOnly: () -> Unit,
    onExportSrt: () -> Unit,
    onShareVideo: (String, String) -> Unit,
    onShareAudio: (String, String) -> Unit,
    onShareSrt: (String, String) -> Unit,
    onToggleOverlayNotice: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val isImage = project.mediaType == MediaType.IMAGE.name
    val hasDubAudio = !project.masterDubAudioPath.isNullOrBlank() &&
        File(project.masterDubAudioPath).exists()
    val hasExportedFile = !project.exportedFilePath.isNullOrBlank() &&
        File(project.exportedFilePath).exists()

    val envelope = remember(project.lipSyncEnvelopeJson) {
        ThaiAudioMixer.parseEnvelope(project.lipSyncEnvelopeJson)
    }

    var isPlaying by remember { mutableStateOf(false) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var showLipSyncGuide by remember { mutableStateOf(project.lipSyncEnabled) }
    // false = Thai Dubbed Mix, true = Original Audio comparison (Before)
    var compareOriginalMode by remember { mutableStateOf(false) }

    var subEnabled by remember(project.subtitleEnabled) { mutableStateOf(project.subtitleEnabled) }
    var subSizeSp by remember(project.subtitleSizeSp) { mutableFloatStateOf(project.subtitleSizeSp) }
    var subPos by remember(project.subtitlePosition) { mutableStateOf(project.subtitlePosition) }
    var exportRes by remember(project.exportResolution) { mutableIntStateOf(project.exportResolution) }
    var audioQual by remember(project.audioQuality) { mutableStateOf(project.audioQuality) }

    val videoPlayer = remember(project.sourcePath, isImage) {
        if (isImage) null
        else ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(project.sourcePath))))
            volume = project.originalVolume.coerceIn(0f, 1f)
            prepare()
        }
    }

    val dubPlayer = remember(project.masterDubAudioPath) {
        if (!hasDubAudio) null
        else ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(project.masterDubAudioPath!!))))
            volume = 1f
            prepare()
        }
    }

    LaunchedEffect(project.originalVolume, compareOriginalMode) {
        if (compareOriginalMode) {
            videoPlayer?.volume = 1f
            dubPlayer?.volume = 0f
        } else {
            videoPlayer?.volume = project.originalVolume.coerceIn(0f, 1f)
            dubPlayer?.volume = 1f
        }
    }

    DisposableEffect(videoPlayer, dubPlayer) {
        val primary = videoPlayer ?: dubPlayer
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    isPlaying = false
                    videoPlayer?.pause()
                    dubPlayer?.pause()
                    videoPlayer?.seekTo(0L)
                    dubPlayer?.seekTo(0L)
                    currentPosMs = 0L
                }
            }
        }
        primary?.addListener(listener)
        onDispose {
            primary?.removeListener(listener)
            videoPlayer?.release()
            dubPlayer?.release()
        }
    }

    LaunchedEffect(isPlaying, videoPlayer, dubPlayer) {
        while (isPlaying) {
            val pos = (videoPlayer?.currentPosition ?: dubPlayer?.currentPosition ?: 0L).coerceAtLeast(0L)
            currentPosMs = pos
            if (videoPlayer != null && dubPlayer != null) {
                val dubPos = dubPlayer.currentPosition
                if (kotlin.math.abs(pos - dubPos) > 140L) {
                    dubPlayer.seekTo(pos)
                }
            }
            delay(45L)
        }
    }

    val totalDurationMs = project.durationMs.coerceAtLeast(1_000L)
    val envIndex = ((currentPosMs / 50L).toInt()).coerceIn(0, (envelope.size - 1).coerceAtLeast(0))
    val currentAmp = if (isPlaying && !compareOriginalMode && envelope.isNotEmpty()) envelope[envIndex] else 0.08f

    val activeSubtitle = remember(currentPosMs, segments) {
        segments.firstOrNull { currentPosMs in it.startMs..it.endMs }?.thaiText
    }

    fun togglePlayback() {
        if (isPlaying) {
            videoPlayer?.pause()
            dubPlayer?.pause()
            isPlaying = false
        } else {
            val pos = currentPosMs.coerceAtMost(totalDurationMs)
            videoPlayer?.seekTo(pos)
            dubPlayer?.seekTo(pos)
            videoPlayer?.play()
            dubPlayer?.play()
            isPlaying = true
        }
    }

    fun seekTo(targetMs: Long) {
        val clamped = targetMs.coerceIn(0L, totalDurationMs)
        currentPosMs = clamped
        videoPlayer?.seekTo(clamped)
        dubPlayer?.seekTo(clamped)
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
        // Preview Viewport
        GlassCard(
            cornerRadius = 24.dp,
            borderColor = if (hasDubAudio && showLipSyncGuide && currentAmp > 0.3f) SkyBlue else GlassBorder,
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF141824))
            ) {
                if (!isImage && videoPlayer != null) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                player = videoPlayer
                                useController = false
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                            }
                        },
                        update = { pv -> pv.player = videoPlayer },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    val speakingScale = 1f + currentAmp * 0.045f
                    AsyncImage(
                        model = File(project.sourcePath),
                        contentDescription = project.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = speakingScale
                                scaleY = speakingScale
                            },
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                            )
                        )
                )

                Surface(
                    color = Color.White.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = if (compareOriginalMode) TextSecondary else if (hasDubAudio) SoftLavenderDeep else SkyBlueDeep,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = when {
                                compareOriginalMode -> "กำลังฟังเสียงต้นฉบับ"
                                hasDubAudio -> "เสียงพากย์ไทย + Lip Sync AI"
                                else -> "ยังไม่ได้สร้างเสียงพากย์"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (compareOriginalMode) TextPrimary else if (hasDubAudio) SoftLavenderDeep else SkyBlueDeep,
                        )
                    }
                }

                IconButton(
                    onClick = {
                        showLipSyncGuide = !showLipSyncGuide
                        onToggleOverlayNotice?.invoke()
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .testTag("toggle_lipsync_guide"),
                ) {
                    Icon(
                        imageVector = if (showLipSyncGuide) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        contentDescription = stringResource(R.string.cd_lipsync_overlay),
                        tint = Color.White,
                    )
                }

                if (showLipSyncGuide && hasDubAudio && !compareOriginalMode) {
                    LipSyncMouthGuide(
                        amplitude = currentAmp,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(top = 40.dp),
                    )
                }

                if (subEnabled && !activeSubtitle.isNullOrBlank()) {
                    val subAlign = when (subPos) {
                        "TOP" -> Alignment.TopCenter
                        "CENTER" -> Alignment.Center
                        else -> Alignment.BottomCenter
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .align(subAlign)
                            .padding(
                                top = if (subPos == "TOP") 46.dp else 10.dp,
                                bottom = 10.dp,
                                start = 14.dp,
                                end = 14.dp,
                            ),
                    ) {
                        Text(
                            text = activeSubtitle,
                            fontSize = subSizeSp.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        // Before / After Audio Comparison Switcher (only for video with dub)
        if (!isImage && hasDubAudio) {
            Surface(
                color = GlassSurfaceSoft,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color.White, RoundedCornerShape(14.dp)),
            ) {
                Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(false to "พากย์ไทย (หลังปรับ)", true to "ต้นฉบับ (ก่อนพากย์)").forEach { (isOrig, label) ->
                        val selected = compareOriginalMode == isOrig
                        Surface(
                            color = if (selected) Color.White else Color.Transparent,
                            shape = RoundedCornerShape(10.dp),
                            shadowElevation = if (selected) 2.dp else 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { compareOriginalMode = isOrig }
                                .testTag(if (isOrig) "compare_original_btn" else "compare_dubbed_btn"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 10.dp),
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) SkyBlueDeep else TextSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Frosted Glass Playback Control Card
        GlassCard(cornerRadius = 22.dp, shadowElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                LipSyncWaveformBar(envelope = envelope, currentPositionMs = currentPosMs)
                Slider(
                    value = currentPosMs.toFloat().coerceIn(0f, totalDurationMs.toFloat()),
                    onValueChange = { seekTo(it.toLong()) },
                    valueRange = 0f..totalDurationMs.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = SkyBlue,
                        activeTrackColor = SkyBlue,
                        inactiveTrackColor = SkyBlueSoft,
                    ),
                )
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = FormatUtils.formatMsDetailed(currentPosMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    Spacer(Modifier.weight(1f))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(SkyBlue, SoftLavender))),
                    ) {
                        IconButton(
                            onClick = { togglePlayback() },
                            modifier = Modifier.testTag("preview_play_pause_button"),
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) stringResource(R.string.cd_pause) else stringResource(R.string.cd_play),
                                tint = Color.White,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = FormatUtils.formatMsDetailed(totalDurationMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }
        }

        // Thai Subtitles Settings & SRT Export Card
        GlassCard(cornerRadius = 22.dp, shadowElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = SkyBlueDeep)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "ซับไตเติลภาษาไทย (.srt)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = subEnabled,
                        onCheckedChange = {
                            subEnabled = it
                            onUpdateSubtitle(it, subSizeSp, subPos)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = SkyBlue,
                        ),
                        modifier = Modifier.testTag("subtitle_toggle_switch"),
                    )
                }

                if (subEnabled) {
                    Text(
                        text = "ขนาดตัวอักษร: ${subSizeSp.toInt()} sp",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    Slider(
                        value = subSizeSp,
                        onValueChange = { subSizeSp = it },
                        onValueChangeFinished = { onUpdateSubtitle(subEnabled, subSizeSp, subPos) },
                        valueRange = 12f..22f,
                        colors = SliderDefaults.colors(
                            thumbColor = SkyBlue,
                            activeTrackColor = SkyBlue,
                            inactiveTrackColor = SkyBlueSoft,
                        ),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        DubbingOptions.subtitlePositions.forEach { (code, label) ->
                            val selected = subPos == code
                            Surface(
                                color = if (selected) SkyBlueSoft else GlassSurfaceSoft,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .border(
                                        0.8.dp,
                                        if (selected) SkyBlue else GlassBorder,
                                        RoundedCornerShape(10.dp),
                                    )
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        subPos = code
                                        onUpdateSubtitle(subEnabled, subSizeSp, code)
                                    },
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) SkyBlueDeep else TextSecondary,
                                    )
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onExportSrt,
                        enabled = segments.isNotEmpty() && !uiState.isExportingSrt,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_srt_button"),
                    ) {
                        if (uiState.isExportingSrt) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("ดาวน์โหลด .srt")
                    }
                    if (!uiState.lastExportedSrtPath.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = { onShareSrt(uiState.lastExportedSrtPath, project.title) },
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Lip Sync Mode Note
        Surface(
            color = SoftLavenderSoft.copy(alpha = 0.78f),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(0.8.dp, SoftLavender.copy(alpha = 0.30f), RoundedCornerShape(16.dp)),
        ) {
            Text(
                text = stringResource(R.string.lip_sync_note),
                style = MaterialTheme.typography.bodySmall,
                color = SoftLavenderDeep,
                modifier = Modifier.padding(12.dp),
            )
        }

        // Export Resolution & Audio Quality Selector
        GlassCard(cornerRadius = 20.dp, shadowElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "ความละเอียดไฟล์ส่งออก (MP4)",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    DubbingOptions.exportResolutions.forEach { res ->
                        val selected = exportRes == res
                        Surface(
                            color = if (selected) SkyBlueSoft else GlassSurfaceSoft,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .border(
                                    1.dp,
                                    if (selected) SkyBlue else GlassBorder,
                                    RoundedCornerShape(12.dp),
                                )
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    exportRes = res
                                    onUpdateExportPrefs(res, audioQual)
                                }
                                .testTag("export_res_${res}"),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                                Text(
                                    text = "${res}p",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) SkyBlueDeep else TextSecondary,
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "คุณภาพเสียงพากย์",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    DubbingOptions.audioQualities.forEach { (code, label) ->
                        val selected = audioQual == code
                        Surface(
                            color = if (selected) SoftLavenderSoft else GlassSurfaceSoft,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .border(
                                    1.dp,
                                    if (selected) SoftLavender else GlassBorder,
                                    RoundedCornerShape(12.dp),
                                )
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    audioQual = code
                                    onUpdateExportPrefs(exportRes, code)
                                }
                                .testTag("export_audio_quality_${code}"),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                                Text(
                                    text = if (code == "HIGH") "$label (24kHz WAV/AAC)" else "$label (ประหยัดพื้นที่)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) SoftLavenderDeep else TextSecondary,
                                )
                            }
                        }
                    }
                }

                if (!isImage) {
                    val origPct = (project.originalVolume * 100).toInt()
                    Text(
                        text = if (origPct > 1) {
                            "ไฟล์ส่งออกจะผสมเสียงต้นฉบับ (เพลง/บรรยากาศ) ที่ระดับ $origPct% คู่กับเสียงพากย์ไทย"
                        } else {
                            "ไฟล์ส่งออกจะปิดเสียงต้นฉบับและใช้เฉพาะเสียงพากย์ไทย"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                }
            }
        }

        if (uiState.isExporting) {
            GlassCard(cornerRadius = 18.dp, shadowElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "กำลังรวมไฟล์วิดีโอพากย์ไทย (${exportRes}p)… ${uiState.exportProgress}%",
                        style = MaterialTheme.typography.titleSmall,
                        color = SkyBlueDeep,
                    )
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (uiState.exportProgress / 100f).coerceIn(0f, 1f) },
                        color = SkyBlue,
                        trackColor = SkyBlueSoft,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                    )
                }
            }
        }

        BouncyGlassButton(
            onClick = onExportVideo,
            enabled = hasDubAudio && !uiState.isExporting,
            cornerRadius = 18.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("export_video_button"),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Download, contentDescription = null, tint = Color.White)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "บันทึกวิดีโอพากย์ไทย (${exportRes}p)",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // Audio-Only Export Button
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onExportAudioOnly,
                enabled = hasDubAudio && !uiState.isExportingAudio,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("export_audio_button"),
            ) {
                if (uiState.isExportingAudio) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.Audiotrack, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text("ส่งออกเฉพาะเสียง (.wav)")
            }
            if (!uiState.lastExportedAudioPath.isNullOrBlank()) {
                OutlinedButton(
                    onClick = { onShareAudio(uiState.lastExportedAudioPath, project.title) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }

        if (hasExportedFile) {
            Surface(
                color = MintSuccessSoft,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.8.dp, MintSuccess.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(14.dp)) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MintSuccess)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "บันทึกแล้วใน Movies/ThaiDubAI",
                            style = MaterialTheme.typography.titleSmall,
                            color = MintSuccess,
                        )
                        Text(
                            text = "พร้อมเปิดดูในแกลเลอรีหรือแชร์ได้ทันที",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    OutlinedButton(
                        onClick = { onShareVideo(project.exportedFilePath!!, project.title) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("share_exported_button"),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("แชร์")
                    }
                }
            }
        }
    }
}


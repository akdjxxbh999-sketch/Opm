package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DubbingProjectEntity
import com.example.data.MediaType
import com.example.data.ThaiVoiceProfile
import com.example.ui.BouncyGlassButton
import com.example.ui.FeaturedCharacter
import com.example.ui.FeaturedCharacterSheet
import com.example.ui.FeaturedCharacters
import com.example.ui.FormatUtils
import com.example.ui.GlassCard
import com.example.ui.StatusPill
import com.example.ui.StudioUiState
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SkyBlueDeep
import com.example.ui.theme.SkyBlueSoft
import com.example.ui.theme.SoftLavenderDeep
import com.example.ui.theme.SoftLavenderSoft
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.File

@Composable
fun StudioScreen(
    recentProjects: List<DubbingProjectEntity>,
    uiState: StudioUiState,
    onImportVideo: () -> Unit,
    onImportImage: () -> Unit,
    onOpenProject: (Long) -> Unit,
    onPreviewVoice: (ThaiVoiceProfile) -> Unit,
    onSelectDefaultVoice: (ThaiVoiceProfile) -> Unit,
    onViewAllProjects: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedCharacter by remember { mutableStateOf<FeaturedCharacter?>(null) }

    val isProcessing = uiState.isImporting || uiState.isAnalyzing || uiState.isDubbingAll || uiState.isExporting

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // 1. Minimal Logo + Short Welcome Message
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                    shadowElevation = 4.dp,
                    modifier = Modifier.size(46.dp),
                ) {
                    AsyncImage(
                        model = R.drawable.ic_thaidub_mark_1798265381326,
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                    Text(
                        text = stringResource(R.string.home_welcome),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
                Surface(
                    color = SkyBlueSoft,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.border(0.8.dp, SkyBlue.copy(alpha = 0.25f), RoundedCornerShape(999.dp)),
                ) {
                    Text(
                        text = "ฟรี v1",
                        style = MaterialTheme.typography.labelSmall,
                        color = SkyBlueDeep,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }

        // 2. Active Processing Status Card (shown only when a task is running)
        item {
            AnimatedVisibility(
                visible = isProcessing,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                GlassCard(
                    cornerRadius = 20.dp,
                    containerColor = SkyBlueSoft.copy(alpha = 0.85f),
                    borderColor = SkyBlue.copy(alpha = 0.35f),
                    shadowElevation = 4.dp,
                    onClick = {
                        uiState.activeProcessingProjectId?.let { onOpenProject(it) }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_processing_card"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp,
                            color = SkyBlueDeep,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.home_processing_title),
                                style = MaterialTheme.typography.labelSmall,
                                color = SkyBlueDeep,
                            )
                            Text(
                                text = uiState.activeProcessingLabel ?: "กำลังดำเนินการ…",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (uiState.activeProcessingProjectId != null) {
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = SkyBlueDeep,
                            )
                        }
                    }
                }
            }
        }

        // 3. Clean Import Video & Import Image Buttons
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BouncyGlassButton(
                    onClick = onImportVideo,
                    enabled = !uiState.isImporting,
                    useGradient = true,
                    cornerRadius = 22.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp)
                        .testTag("import_video_button"),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (uiState.isImporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = Color.White,
                            )
                        } else {
                            Icon(
                                Icons.Rounded.VideoLibrary,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.action_import_video),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            )
                        }
                    }
                }

                GlassCard(
                    cornerRadius = 22.dp,
                    shadowElevation = 6.dp,
                    onClick = if (!uiState.isImporting) onImportImage else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("import_image_button"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(SoftLavenderSoft),
                        ) {
                            Icon(
                                Icons.Rounded.Image,
                                contentDescription = null,
                                tint = SoftLavenderDeep,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.action_import_image),
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                            )
                            Text(
                                text = stringResource(R.string.action_import_image_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = TextMuted,
                        )
                    }
                }
            }
        }

        // 4. Featured 3 AI Characters (clean balanced 3-card row)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = SoftLavenderDeep,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.home_characters_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "แตะเพื่อฟังเสียง",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    FeaturedCharacters.list.forEach { character ->
                        val profile = character.profile
                        val isSelected = uiState.preferredVoiceId.equals(character.voiceId, ignoreCase = true)
                        GlassCard(
                            cornerRadius = 22.dp,
                            containerColor = if (isSelected) Color.White.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.72f),
                            borderColor = if (isSelected) character.accent.copy(alpha = 0.55f) else GlassBorder,
                            shadowElevation = if (isSelected) 8.dp else 4.dp,
                            onClick = { selectedCharacter = character },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_char_${character.voiceId}"),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 12.dp),
                            ) {
                                Box(modifier = Modifier.size(64.dp)) {
                                    AsyncImage(
                                        model = character.avatarRes,
                                        contentDescription = profile.thaiName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                            .background(character.accentSoft)
                                            .border(
                                                width = if (isSelected) 2.dp else 1.dp,
                                                color = if (isSelected) character.accent else Color.White,
                                                shape = CircleShape,
                                            ),
                                    )
                                    if (isSelected) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .align(Alignment.BottomEnd)
                                                .clip(CircleShape)
                                                .background(Color.White),
                                        ) {
                                            Icon(
                                                Icons.Rounded.CheckCircle,
                                                contentDescription = "เสียงที่เลือก",
                                                tint = character.accent,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = profile.thaiName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = character.shortRole,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = character.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Recent Projects (max 3 compact glass cards)
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.home_recent_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                if (recentProjects.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.see_all),
                        style = MaterialTheme.typography.labelMedium,
                        color = SkyBlueDeep,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onViewAllProjects() }
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                            .testTag("home_see_all_projects"),
                    )
                }
            }
        }

        if (recentProjects.isEmpty()) {
            item {
                GlassCard(
                    cornerRadius = 22.dp,
                    shadowElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(SkyBlueSoft),
                        ) {
                            Icon(
                                Icons.Rounded.Videocam,
                                contentDescription = null,
                                tint = SkyBlueDeep,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "ยังไม่มีงานล่าสุด",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                            )
                            Text(
                                text = "กดนำเข้าวิดีโอหรือรูปภาพเพื่อเริ่มพากย์ไทย",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            }
        } else {
            items(recentProjects.take(3), key = { it.id }) { proj ->
                val isImage = proj.mediaType == MediaType.IMAGE.name
                GlassCard(
                    cornerRadius = 20.dp,
                    shadowElevation = 4.dp,
                    onClick = { onOpenProject(proj.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recent_project_${proj.id}"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 72.dp, height = 56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(SkyBlueSoft)
                        ) {
                            val thumb = proj.thumbnailPath?.let { File(it) }
                            if (thumb != null && thumb.exists()) {
                                AsyncImage(
                                    model = thumb,
                                    contentDescription = proj.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    imageVector = if (isImage) Icons.Rounded.Image else Icons.Rounded.Videocam,
                                    contentDescription = null,
                                    tint = SkyBlueDeep,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .align(Alignment.Center),
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = proj.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(3.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                StatusPill(
                                    label = FormatUtils.statusLabel(proj.status),
                                    color = FormatUtils.statusColor(proj.status),
                                )
                                Text(
                                    text = FormatUtils.formatMs(proj.durationMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                )
                            }
                        }
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = TextMuted,
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    selectedCharacter?.let { ch ->
        val profile = ch.profile
        FeaturedCharacterSheet(
            character = ch,
            isDefaultSelected = uiState.preferredVoiceId.equals(ch.voiceId, ignoreCase = true),
            isPlaying = uiState.activeVoicePreviewId == profile.id,
            isLoading = uiState.loadingVoicePreviewId == profile.id,
            onPreview = { onPreviewVoice(profile) },
            onUseVoice = {
                onSelectDefaultVoice(profile)
                selectedCharacter = null
            },
            onDismiss = { selectedCharacter = null },
        )
    }
}

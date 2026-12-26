package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ThaiVoiceProfile
import com.example.ui.BouncyGlassButton
import com.example.ui.FeaturedCharacter
import com.example.ui.FeaturedCharacterSheet
import com.example.ui.FeaturedCharacters
import com.example.ui.GlassCard
import com.example.ui.StudioUiState
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurfaceStrong
import com.example.ui.theme.SkyBlueDeep
import com.example.ui.theme.SkyBlueSoft
import com.example.ui.theme.SoftLavenderDeep
import com.example.ui.theme.SoftLavenderSoft
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CreateVideoScreen(
    uiState: StudioUiState,
    onImportVideo: () -> Unit,
    onImportImage: () -> Unit,
    onImportVideoUrl: (String) -> Unit,
    onPreviewVoice: (ThaiVoiceProfile) -> Unit,
    onSelectDefaultVoice: (ThaiVoiceProfile) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedCharacter by remember { mutableStateOf<FeaturedCharacter?>(null) }
    var showUrlDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Column {
                Text(
                    text = stringResource(R.string.create_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.create_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
        }

        // Video Import Big Glass Card
        item {
            GlassCard(
                cornerRadius = 26.dp,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(SkyBlueSoft),
                        ) {
                            Icon(
                                Icons.Rounded.VideoLibrary,
                                contentDescription = null,
                                tint = SkyBlueDeep,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "พากย์เสียงจากวิดีโอ",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            Text(
                                text = "AI แยกตัวละคร แปลไทย และซิงก์จังหวะอัตโนมัติ",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                    }

                    BouncyGlassButton(
                        onClick = onImportVideo,
                        enabled = !uiState.isImporting,
                        cornerRadius = 18.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("create_import_video_button"),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (uiState.isImporting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White,
                                )
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "เลือกวิดีโอจากเครื่อง",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }

        // Image Import Glass Card
        item {
            GlassCard(
                cornerRadius = 26.dp,
                shadowElevation = 6.dp,
                onClick = if (!uiState.isImporting) onImportImage else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_import_image_button"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(20.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(SoftLavenderSoft),
                    ) {
                        Icon(
                            Icons.Rounded.Image,
                            contentDescription = null,
                            tint = SoftLavenderDeep,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "สร้างฉากพากย์จากรูปภาพ",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        Text(
                            text = "นำเข้ารูปตัวละคร ให้ AI แต่งบทและพากย์เสียงไทย",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            }
        }

        // Authorized Direct Video URL Import Card
        item {
            GlassCard(
                cornerRadius = 24.dp,
                shadowElevation = 4.dp,
                onClick = if (!uiState.isImporting) { { showUrlDialog = true } } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_import_url_button"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(18.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SkyBlueSoft),
                    ) {
                        Icon(
                            Icons.Rounded.Link,
                            contentDescription = null,
                            tint = SkyBlueDeep,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "นำเข้าจากลิงก์วิดีโอที่ได้รับอนุญาต",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        Text(
                            text = if (uiState.isImporting && uiState.urlImportProgress > 0) {
                                "กำลังดาวน์โหลด ${uiState.urlImportProgress}%…"
                            } else {
                                "รองรับลิงก์ตรง https:// (.mp4 / .mov / .webm) ไม่เกิน 80 MB"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            }
        }

        // Quick default AI character selection (3 only)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = SkyBlueDeep,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "เสียงพากย์เริ่มต้นสำหรับงานใหม่",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FeaturedCharacters.list.forEach { ch ->
                        val profile = ch.profile
                        val isSelected = uiState.preferredVoiceId.equals(ch.voiceId, ignoreCase = true)
                        GlassCard(
                            cornerRadius = 20.dp,
                            containerColor = if (isSelected) Color.White.copy(alpha = 0.94f) else Color.White.copy(alpha = 0.72f),
                            borderColor = if (isSelected) ch.accent else GlassBorder,
                            shadowElevation = if (isSelected) 6.dp else 3.dp,
                            onClick = { selectedCharacter = ch },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("create_char_${ch.voiceId}"),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp, horizontal = 6.dp),
                            ) {
                                Box(modifier = Modifier.size(54.dp)) {
                                    AsyncImage(
                                        model = ch.avatarRes,
                                        contentDescription = profile.thaiName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                            .border(
                                                if (isSelected) 2.dp else 1.dp,
                                                if (isSelected) ch.accent else Color.White,
                                                CircleShape,
                                            ),
                                    )
                                    if (isSelected) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = ch.accent,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .align(Alignment.BottomEnd)
                                                .background(Color.White, CircleShape),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = profile.thaiName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = ch.shortRole,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ch.accent,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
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

    if (showUrlDialog) {
        var urlInput by remember { mutableStateOf("") }
        var rightsConfirmed by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showUrlDialog = false },
            containerColor = GlassSurfaceStrong,
            shape = RoundedCornerShape(26.dp),
            title = { Text("นำเข้าจากลิงก์ที่ได้รับอนุญาต", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("ลิงก์ไฟล์วิดีโอตรง (HTTPS)") },
                        placeholder = { Text("https://example.com/video.mp4") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("url_import_input"),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Checkbox(
                            checked = rightsConfirmed,
                            onCheckedChange = { rightsConfirmed = it },
                            modifier = Modifier.testTag("url_rights_checkbox"),
                        )
                        Text(
                            text = "ฉันยืนยันว่ามีสิทธิ์หรือได้รับอนุญาตให้นำวิดีโอนี้มาพากย์เสียง",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = urlInput.isNotBlank() && rightsConfirmed,
                    onClick = {
                        val trimmed = urlInput.trim()
                        showUrlDialog = false
                        onImportVideoUrl(trimmed)
                    },
                    modifier = Modifier.testTag("url_import_confirm_button"),
                ) {
                    Text(
                        "นำเข้า",
                        color = if (urlInput.isNotBlank() && rightsConfirmed) SkyBlueDeep else TextSecondary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showUrlDialog = false }) {
                    Text("ยกเลิก", color = TextSecondary)
                }
            },
        )
    }
}

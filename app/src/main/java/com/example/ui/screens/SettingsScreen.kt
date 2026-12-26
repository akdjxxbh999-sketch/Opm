package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.BillingPlanConfig
import com.example.data.ThaiVoiceProfile
import com.example.data.VoiceCatalog
import com.example.ui.FeaturedCharacters
import com.example.ui.GlassCard
import com.example.ui.StudioUiState
import com.example.ui.VoicePickerSheet
import com.example.ui.theme.GlassBorder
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

@Composable
fun SettingsScreen(
    uiState: StudioUiState,
    onPreviewVoice: (ThaiVoiceProfile) -> Unit,
    onSelectDefaultVoice: (ThaiVoiceProfile) -> Unit,
    onUpdateDefaults: (Boolean, Float) -> Unit,
    onOpenPricingSheet: () -> Unit,
    onRefreshStorage: () -> Unit,
    onDeleteAllPrivateFiles: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showVoicePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { onRefreshStorage() }
    var lipSync by remember(uiState.defaultLipSyncEnabled) { mutableStateOf(uiState.defaultLipSyncEnabled) }
    var origVol by remember(uiState.defaultOriginalVolume) { mutableStateOf(uiState.defaultOriginalVolume) }

    val activeProfile = VoiceCatalog.findById(uiState.preferredVoiceId)
    val activeFeatured = FeaturedCharacters.findByVoiceId(uiState.preferredVoiceId)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
            )
        }

        // Default Voice Group
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.settings_section_voice),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                    modifier = Modifier.padding(start = 6.dp),
                )
                GlassCard(
                    cornerRadius = 22.dp,
                    shadowElevation = 4.dp,
                    onClick = { showVoicePicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_voice_row"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(16.dp),
                    ) {
                        if (activeFeatured != null) {
                            AsyncImage(
                                model = activeFeatured.avatarRes,
                                contentDescription = activeProfile.thaiName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape),
                            )
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(SkyBlueSoft),
                            ) {
                                Icon(
                                    Icons.Rounded.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = SkyBlueDeep,
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeProfile.thaiName,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                            )
                            Text(
                                text = "${activeProfile.roleTag} • แตะเพื่อเปลี่ยน",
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

        // Lip Sync & Audio Mix Group
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.settings_section_sync),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                    modifier = Modifier.padding(start = 6.dp),
                )
                GlassCard(
                    cornerRadius = 22.dp,
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SoftLavenderSoft),
                            ) {
                                Icon(
                                    Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = SoftLavenderDeep,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.label_lip_sync_mode),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = "เปิดไกด์ขยับปากเริ่มต้นอัตโนมัติ",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                            Switch(
                                checked = lipSync,
                                onCheckedChange = {
                                    lipSync = it
                                    onUpdateDefaults(it, origVol)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = SoftLavender,
                                ),
                                modifier = Modifier.testTag("settings_lipsync_switch"),
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = GlassBorder)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "${stringResource(R.string.label_original_volume)}เริ่มต้น: ${(origVol * 100).toInt()}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                        )
                        Slider(
                            value = origVol,
                            onValueChange = { origVol = it },
                            onValueChangeFinished = { onUpdateDefaults(lipSync, origVol) },
                            colors = SliderDefaults.colors(
                                thumbColor = SkyBlue,
                                activeTrackColor = SkyBlue,
                                inactiveTrackColor = SkyBlueSoft,
                            ),
                        )
                    }
                }
            }
        }

        // App & Plan Group
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.settings_section_app),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                    modifier = Modifier.padding(start = 6.dp),
                )
                GlassCard(
                    cornerRadius = 22.dp,
                    shadowElevation = 4.dp,
                    onClick = onOpenPricingSheet,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_plan_row"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MintSuccessSoft),
                        ) {
                            Icon(
                                Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = MintSuccess,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "แพ็กเกจใช้งาน",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                            )
                            Text(
                                text = "เวอร์ชัน ${BillingPlanConfig.CURRENT_VERSION_LABEL} • ฟรี 100% ไม่ต้องสมัคร",
                                style = MaterialTheme.typography.bodySmall,
                                color = MintSuccess,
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

        // Privacy, Storage & Limits Group
        item {
            val usedMb = uiState.privateStorageBytes / (1024.0 * 1024.0)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "ความเป็นส่วนตัว & พื้นที่จัดเก็บ",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                    modifier = Modifier.padding(start = 6.dp),
                )
                GlassCard(
                    cornerRadius = 22.dp,
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SkyBlueSoft),
                            ) {
                                Icon(
                                    Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = SkyBlueDeep,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ข้อจำกัด & ค่าใช้จ่ายที่โปร่งใส",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = "ข้อมูลโปรเจกต์เก็บในเครื่องเท่านั้น • วิดีโอใหญ่จะถูกแยกเสียงอัตโนมัติก่อนแปล AI • หากอนาคตมีแพ็กเกจเสียเงินจะมีข้อความแจ้งก่อนใช้งานเสมอ",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                        HorizontalDivider(color = GlassBorder)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(RoseErrorSoft),
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteSweep,
                                    contentDescription = null,
                                    tint = RoseError,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ลบไฟล์วิดีโอ/เสียงส่วนตัวทั้งหมด",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = RoseError,
                                )
                                Text(
                                    text = "พื้นที่ใช้อยู่ในแอป %.1f MB".format(usedMb),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                            TextButton(
                                onClick = { showDeleteConfirm = true },
                                modifier = Modifier.testTag("settings_delete_all_button"),
                            ) {
                                Text("ลบทั้งหมด", color = RoseError, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        // Honest AI Capabilities & Limitations Card (Requirement 14)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "สถานะระบบ AI & ข้อจำกัดทางเทคนิค",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                    modifier = Modifier.padding(start = 6.dp),
                )
                GlassCard(
                    cornerRadius = 22.dp,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_ai_limitations_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "ฟีเจอร์ที่ทำงานจริงทันทีในเวอร์ชันนี้",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MintSuccess,
                        )
                        Text(
                            text = "• นำเข้าวิดีโอ รูปภาพ และลิงก์ตรง HTTPS ที่ได้รับอนุญาต + ตัดช่วงเวลาและดูตัวอย่างก่อนพากย์\n" +
                                "• ตรวจจับภาษา แยกตัวละครผู้พูด และแปลบทภาษาไทยที่เป็นธรรมชาติด้วย Gemini AI\n" +
                                "• สร้างเสียงพากย์ภาษาไทยจริง (ไม่ใช่แค่ซับ) เลือกเสียงชาย/หญิง 8 คาแรกเตอร์ ปรับอารมณ์ โทนเสียง ความเร็ว และความดังเฉพาะประโยค\n" +
                                "• พากย์ใหม่เฉพาะประโยคที่แก้ไข โดยไม่ต้องสร้างเสียงทั้งเรื่องใหม่\n" +
                                "• ผสมเสียงต้นฉบับ (เพลง/บรรยากาศ) และส่งออกไฟล์ MP4 (480p/720p/1080p), WAV และซับ .srt",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        HorizontalDivider(color = GlassBorder)
                        Text(
                            text = "ข้อจำกัดที่ต้องเชื่อมเซิร์ฟเวอร์ภายนอกเพิ่มในอนาคต",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = SoftLavenderDeep,
                        )
                        Text(
                            text = "• Lip Sync ปรับรูปปากบนใบหน้าจริงในไฟล์ MP4: แอปนี้ปรับจังหวะเสียงพูด (Time-Stretch) และแสดงไกด์จำลองการขยับปากเท่านั้น หากต้องการเรนเดอร์เปลี่ยนพิกเซลปากต้องเชื่อมโมเดล GPU เช่น Wav2Lip, LivePortrait หรือ MuseTalk\n" +
                                "• แยกเสียงพูดออกจากเพลง/เอฟเฟกต์ (Vocal Stem Separation): ตอนนี้ปรับระดับเสียงต้นฉบับโดยรวม หากต้องการแยกเฉพาะเสียงพูดออกจากดนตรีต้องเชื่อมโมเดล Demucs หรือ UVR บนเซิร์ฟเวอร์\n" +
                                "• การโคลนเสียงบุคคลจริง: เพื่อความปลอดภัยและลิขสิทธิ์ เวอร์ชันนี้ใช้เสียงพากย์มาตรฐาน 8 เสียงเท่านั้น",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        HorizontalDivider(color = GlassBorder)
                        Text(
                            text = "ความเป็นส่วนตัว & ลิขสิทธิ์",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = SkyBlueDeep,
                        )
                        Text(
                            text = "• ไฟล์โปรเจกต์เก็บไว้เฉพาะในเครื่องของคุณ ไม่มีการเผยแพร่วิดีโอสู่สาธารณะโดยไม่ได้รับอนุญาต\n" +
                                "• โปรดนำเข้าเฉพาะวิดีโอที่คุณมีสิทธิ์หรือได้รับอนุญาตให้แปลและพากย์เสียงเท่านั้น",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = GlassSurfaceStrong,
            shape = RoundedCornerShape(26.dp),
            title = { Text("ยืนยันการลบข้อมูลทั้งหมด", color = TextPrimary) },
            text = {
                Text(
                    "วิดีโอที่นำเข้า ไฟล์เสียงพากย์ ซับไตเติล และโปรเจกต์ทั้งหมดในแอปจะถูกลบอย่างถาวร (ไฟล์ที่คุณบันทึกไว้ใน Movies/Music/Downloads จะยังอยู่)",
                    color = TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAllPrivateFiles()
                    },
                    modifier = Modifier.testTag("settings_confirm_delete_all_button"),
                ) {
                    Text("ลบถาวร", color = RoseError, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("ยกเลิก", color = TextSecondary)
                }
            },
        )
    }

    if (showVoicePicker) {
        VoicePickerSheet(
            selectedVoiceId = uiState.preferredVoiceId,
            activePreviewId = uiState.activeVoicePreviewId,
            loadingPreviewId = uiState.loadingVoicePreviewId,
            onPreview = onPreviewVoice,
            onSelect = {
                onSelectDefaultVoice(it)
                showVoicePicker = false
            },
            onDismiss = { showVoicePicker = false },
        )
    }
}

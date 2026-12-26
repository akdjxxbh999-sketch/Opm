package com.example.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Female
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Male
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.BillingPlanConfig
import com.example.data.ThaiVoiceProfile
import com.example.data.VoiceCatalog
import com.example.data.VoiceGender
import com.example.ui.theme.FemaleAccent
import com.example.ui.theme.FemaleContainer
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassHighlight
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GlassSurfaceStrong
import com.example.ui.theme.IosBackgroundBottom
import com.example.ui.theme.IosBackgroundMid
import com.example.ui.theme.IosBackgroundTop
import com.example.ui.theme.MaleAccent
import com.example.ui.theme.MaleContainer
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
import kotlin.math.abs

/**
 * Curated 3 featured AI characters shown cleanly on the Home screen.
 * Each maps directly to a real Gemini TTS voice profile.
 */
data class FeaturedCharacter(
    val voiceId: String,
    val avatarRes: Int,
    val shortRole: String,
    val accent: Color,
    val accentSoft: Color,
) {
    val profile: ThaiVoiceProfile
        get() = VoiceCatalog.findById(voiceId)
}

object FeaturedCharacters {
    val list: List<FeaturedCharacter> = listOf(
        FeaturedCharacter(
            voiceId = "Kore",
            avatarRes = R.drawable.img_char_phimpha_1798267084311,
            shortRole = "หญิง • มั่นใจ",
            accent = SoftLavenderDeep,
            accentSoft = SoftLavenderSoft,
        ),
        FeaturedCharacter(
            voiceId = "Charon",
            avatarRes = R.drawable.img_char_phakphum_1798267084888,
            shortRole = "ชาย • ทุ้มนุ่ม",
            accent = SkyBlueDeep,
            accentSoft = SkyBlueSoft,
        ),
        FeaturedCharacter(
            voiceId = "Aoede",
            avatarRes = R.drawable.img_char_lalita_1798267086585,
            shortRole = "หญิง • ละมุน",
            accent = Color(0xFF7B61D9),
            accentSoft = Color(0xFFF4F0FF),
        ),
    )

    fun findByVoiceId(voiceId: String): FeaturedCharacter? =
        list.firstOrNull { it.voiceId.equals(voiceId, ignoreCase = true) }
}

/**
 * Lightweight iOS-inspired frosted glass backdrop: white & soft gray gradient
 * with gentle ambient sky-blue and lavender radial washes (fast on low-end GPUs).
 */
@Composable
fun IosGlassCanvas(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(IosBackgroundTop, IosBackgroundMid, IosBackgroundBottom)
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(SkyBlue.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.08f),
                        radius = size.width * 0.72f,
                    ),
                    radius = size.width * 0.72f,
                    center = Offset(size.width * 0.12f, size.height * 0.08f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(SoftLavender.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(size.width * 0.90f, size.height * 0.24f),
                        radius = size.width * 0.76f,
                    ),
                    radius = size.width * 0.76f,
                    center = Offset(size.width * 0.90f, size.height * 0.24f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(SkyBlue.copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(size.width * 0.52f, size.height * 0.90f),
                        radius = size.width * 0.65f,
                    ),
                    radius = size.width * 0.65f,
                    center = Offset(size.width * 0.52f, size.height * 0.90f),
                )
            },
        content = content,
    )
}

/**
 * Translucent iOS Glassmorphism card with delicate frosted border and subtle soft shadow.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    containerColor: Color = GlassSurface,
    borderColor: Color = GlassBorder,
    shadowElevation: Dp = 8.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed) 0.975f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glass_press_scale",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                ambientColor = Color(0xFF9EB0CC).copy(alpha = 0.22f),
                spotColor = Color(0xFF8AA2C8).copy(alpha = 0.18f),
            )
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        containerColor.copy(alpha = (containerColor.alpha + 0.08f).coerceAtMost(0.96f)),
                        containerColor,
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(GlassHighlight, borderColor)
                ),
                shape = shape,
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = androidx.compose.material3.ripple(color = SkyBlue.copy(alpha = 0.18f)),
                        onClick = onClick,
                    )
                } else Modifier
            ),
        content = content,
    )
}

@Composable
fun BouncyGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    useGradient: Boolean = true,
    containerColor: Color = SkyBlue,
    contentColor: Color = Color.White,
    cornerRadius: Dp = 20.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && pressed) 0.965f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "btn_press_scale",
    )
    val bgBrush = if (useGradient) {
        Brush.horizontalGradient(
            colors = if (enabled) listOf(SkyBlue, SoftLavender)
            else listOf(Color(0xFFC5D0E0), Color(0xFFD0C9E6))
        )
    } else {
        Brush.horizontalGradient(colors = listOf(containerColor, containerColor))
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (enabled) 10.dp else 0.dp,
                shape = shape,
                ambientColor = SkyBlue.copy(alpha = 0.25f),
                spotColor = SoftLavender.copy(alpha = 0.28f),
            )
            .clip(shape)
            .background(bgBrush)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = contentColor.copy(alpha = 0.22f)),
                onClick = onClick,
            ),
        content = content,
    )
}

@Composable
fun GenderBadge(gender: VoiceGender, modifier: Modifier = Modifier) {
    val isMale = gender == VoiceGender.MALE
    val bg = if (isMale) MaleContainer else FemaleContainer
    val fg = if (isMale) MaleAccent else FemaleAccent
    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Icon(
                imageVector = if (isMale) Icons.Rounded.Male else Icons.Rounded.Female,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp),
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = if (isMale) "ชาย" else "หญิง",
                style = MaterialTheme.typography.labelSmall,
                color = fg,
            )
        }
    }
}

@Composable
fun StatusPill(label: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(999.dp),
        modifier = modifier.border(0.8.dp, color.copy(alpha = 0.28f), RoundedCornerShape(999.dp))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Audio-envelope-driven waveform synced to REAL RMS samples from generated Thai WAV audio.
 */
@Composable
fun LipSyncWaveformBar(
    envelope: List<Float>,
    currentPositionMs: Long,
    modifier: Modifier = Modifier,
) {
    val activeIdx = ((currentPositionMs / 50L).toInt()).coerceAtLeast(0)
    val bars = 26
    Canvas(modifier = modifier.height(34.dp).fillMaxWidth()) {
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (bars - 1)) / bars).coerceAtLeast(2f)
        val centerY = size.height / 2f
        val half = bars / 2

        for (i in 0 until bars) {
            val envIndex = activeIdx - half + i
            val amp = if (envelope.isNotEmpty() && envIndex in envelope.indices) {
                envelope[envIndex].coerceIn(0.10f, 1.0f)
            } else {
                0.10f
            }
            val barH = (size.height * amp).coerceAtLeast(4.dp.toPx())
            val distance = abs(i - half).toFloat() / half.coerceAtLeast(1)
            val color = when {
                i == half -> SkyBlueDeep
                amp > 0.35f -> SoftLavender.copy(alpha = (1f - distance * 0.50f).coerceIn(0.38f, 1f))
                else -> GlassBorder
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(x = i * (barWidth + gap), y = centerY - barH / 2f),
                size = Size(width = barWidth, height = barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@Composable
fun LipSyncMouthGuide(
    amplitude: Float,
    modifier: Modifier = Modifier,
) {
    val openRatio = amplitude.coerceIn(0.08f, 1f)
    Canvas(modifier = modifier.size(width = 72.dp, height = 36.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val w = size.width * (0.68f + (1f - openRatio) * 0.14f)
        val h = (4.dp.toPx() + size.height * 0.58f * openRatio).coerceAtMost(size.height * 0.85f)

        drawRoundRect(
            color = SoftLavender.copy(alpha = 0.28f + openRatio * 0.36f),
            topLeft = Offset(cx - w / 2f - 4.dp.toPx(), cy - h / 2f - 4.dp.toPx()),
            size = Size(w + 8.dp.toPx(), h + 8.dp.toPx()),
            cornerRadius = CornerRadius(h, h),
        )
        drawRoundRect(
            color = SkyBlue,
            topLeft = Offset(cx - w / 2f, cy - h / 2f),
            size = Size(w, h),
            cornerRadius = CornerRadius(h / 2f, h / 2f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()),
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.28f + openRatio * 0.40f),
            topLeft = Offset(cx - (w * 0.70f) / 2f, cy - (h * 0.52f) / 2f),
            size = Size(w * 0.70f, h * 0.52f),
            cornerRadius = CornerRadius(h, h),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeaturedCharacterSheet(
    character: FeaturedCharacter,
    isDefaultSelected: Boolean,
    isPlaying: Boolean,
    isLoading: Boolean,
    onPreview: () -> Unit,
    onUseVoice: () -> Unit,
    onDismiss: () -> Unit,
) {
    val profile = character.profile
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GlassSurfaceStrong,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(character.accentSoft)
                    .border(2.5.dp, character.accent.copy(alpha = 0.45f), CircleShape),
            ) {
                AsyncImage(
                    model = character.avatarRes,
                    contentDescription = profile.thaiName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = profile.thaiName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GenderBadge(profile.gender)
                StatusPill(label = profile.roleTag, color = character.accent)
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = profile.description,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
            Spacer(Modifier.height(12.dp))
            Surface(
                color = character.accentSoft,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "“${profile.sampleLine}”",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary,
                    modifier = Modifier.padding(14.dp),
                )
            }
            Spacer(Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                FilledTonalButton(
                    onClick = onPreview,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = character.accentSoft,
                        contentColor = character.accent,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("char_sheet_preview"),
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = character.accent,
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isPlaying) stringResource(R.string.voice_stop_btn) else stringResource(R.string.voice_preview_btn),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Button(
                    onClick = onUseVoice,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = character.accent,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .weight(1.2f)
                        .height(50.dp)
                        .testTag("char_sheet_use_voice"),
                ) {
                    if (isDefaultSelected) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ใช้งานอยู่", fontWeight = FontWeight.SemiBold)
                    } else {
                        Text(stringResource(R.string.voice_use_for_video), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoicePickerSheet(
    selectedVoiceId: String,
    activePreviewId: String?,
    loadingPreviewId: String?,
    onPreview: (ThaiVoiceProfile) -> Unit,
    onSelect: (ThaiVoiceProfile) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GlassSurfaceStrong,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = SkyBlue)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "เลือกเสียงพากย์ตัวละคร",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "ปิด")
                }
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.height(420.dp),
            ) {
                items(VoiceCatalog.voices, key = { it.id }) { voice ->
                    val isSelected = voice.id.equals(selectedVoiceId, ignoreCase = true)
                    val isPlaying = activePreviewId == voice.id
                    val isLoading = loadingPreviewId == voice.id
                    val featured = FeaturedCharacters.findByVoiceId(voice.id)
                    GlassCard(
                        cornerRadius = 18.dp,
                        containerColor = if (isSelected) SkyBlueSoft else Color.White.copy(alpha = 0.85f),
                        borderColor = if (isSelected) SkyBlue else GlassBorder,
                        shadowElevation = 2.dp,
                        onClick = { onSelect(voice) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pick_voice_${voice.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp),
                        ) {
                            if (featured != null) {
                                AsyncImage(
                                    model = featured.avatarRes,
                                    contentDescription = voice.thaiName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape),
                                )
                                Spacer(Modifier.width(10.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = voice.thaiName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    GenderBadge(voice.gender)
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = voice.roleTag,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SkyBlueDeep,
                                )
                            }
                            IconButton(
                                onClick = { onPreview(voice) },
                                modifier = Modifier.testTag("sheet_preview_${voice.id}"),
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = SkyBlue,
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isPlaying) "หยุดฟัง" else "ฟังตัวอย่าง",
                                        tint = if (isPlaying) SoftLavenderDeep else TextPrimary,
                                    )
                                }
                            }
                            if (isSelected) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = "เสียงที่เลือก",
                                    tint = SkyBlue,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PricingPlanSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceStrong,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MintSuccessSoft),
                ) {
                    Icon(Icons.Rounded.Verified, contentDescription = null, tint = MintSuccess)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "แพ็กเกจใช้งาน ThaiDub AI",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "เวอร์ชัน ${BillingPlanConfig.CURRENT_VERSION_LABEL} • ฟรี 100% ทุกฟีเจอร์",
                        style = MaterialTheme.typography.bodySmall,
                        color = MintSuccess,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            GlassCard(
                cornerRadius = 20.dp,
                containerColor = Color.White.copy(alpha = 0.85f),
                borderColor = MintSuccess.copy(alpha = 0.35f),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    val perks = listOf(
                        "ไม่ต้องสมัครสมาชิก ใช้งานได้ทันที",
                        "นำเข้าวิดีโอและรูปภาพจากโทรศัพท์ได้ไม่จำกัด",
                        "AI ฟังเสียง แยกตัวละคร และแปลบทไทยอัตโนมัติ",
                        "เลือกเสียงพากย์ชาย-หญิงภาษาไทยได้ครบทั้ง 8 เสียง",
                        "บันทึกวิดีโอ MP4 พากย์ไทยลงเครื่องได้ทันที",
                    )
                    perks.forEach { perk ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 4.dp),
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = SkyBlue,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(perk, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "รองรับระบบสมาชิกและแพ็กเกจเติมเหรียญในเวอร์ชันถัดไป",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
        }
    }
}

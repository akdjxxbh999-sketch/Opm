package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// iOS Glassmorphism Light Palette — White, Soft Cool Gray, Sky Blue & Soft Lavender
val IosBackgroundTop = Color(0xFFFFFFFF)
val IosBackgroundMid = Color(0xFFF6F8FC)
val IosBackgroundBottom = Color(0xFFEEF2F8)

val GlassSurface = Color(0xCCFFFFFF)          // 80% frosted white
val GlassSurfaceStrong = Color(0xEBFFFFFF)    // 92% frosted sheet/bar
val GlassSurfaceSoft = Color(0x99F3F6FB)      // Subtle recessed pill
val GlassBorder = Color(0xFFE3E9F3)           // Delicate cool hairline
val GlassHighlight = Color(0xF0FFFFFF)        // Top glass rim highlight

val SkyBlue = Color(0xFF4F9CF9)
val SkyBlueSoft = Color(0xFFEAF3FF)
val SkyBlueDeep = Color(0xFF2B6EC8)

val SoftLavender = Color(0xFF9B82F3)
val SoftLavenderSoft = Color(0xFFF2EEFF)
val SoftLavenderDeep = Color(0xFF6B52C7)

val MaleAccent = SkyBlueDeep
val MaleContainer = SkyBlueSoft
val FemaleAccent = SoftLavenderDeep
val FemaleContainer = SoftLavenderSoft

val TextPrimary = Color(0xFF1A202C)
val TextSecondary = Color(0xFF5E6B80)
val TextMuted = Color(0xFF8C97A8)

val MintSuccess = Color(0xFF10B981)
val MintSuccessSoft = Color(0xFFE8F9F3)
val RoseError = Color(0xFFE1566A)
val RoseErrorSoft = Color(0xFFFDF0F2)

// Semantic aliases for smooth compatibility across existing components
val AmberGold = SkyBlue
val AmberGoldContainer = SkyBlueSoft
val TealSync = SoftLavender
val TealSyncContainer = SoftLavenderSoft
val CoralCue = Color(0xFF7B9AF7)
val CoralCueContainer = Color(0xFFEDF1FF)
val SuccessGreen = MintSuccess
val ObsidianBackground = IosBackgroundMid
val StudioSurface = GlassSurfaceStrong
val StudioSurfaceElevated = GlassSurface
val StudioOutline = GlassBorder

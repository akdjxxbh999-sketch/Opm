package com.example.ui

import androidx.compose.ui.graphics.Color
import com.example.data.ProjectStatus
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.SkyBlueDeep
import com.example.ui.theme.SoftLavenderDeep
import com.example.ui.theme.TextMuted

object FormatUtils {
    fun formatMs(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val min = totalSec / 60L
        val sec = totalSec % 60L
        return "%02d:%02d".format(min, sec)
    }

    fun formatMsDetailed(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val sec = safe / 1000L
        val tenths = (safe % 1000L) / 100L
        val min = sec / 60L
        val remSec = sec % 60L
        return "%02d:%02d.%d".format(min, remSec, tenths)
    }

    fun statusLabel(status: String): String = when (status) {
        ProjectStatus.ANALYZED.name -> "แปลบทแล้ว"
        ProjectStatus.DUBBED.name -> "พากย์แล้ว"
        ProjectStatus.EXPORTED.name -> "บันทึกแล้ว"
        else -> "ฉบับร่าง"
    }

    fun statusColor(status: String): Color = when (status) {
        ProjectStatus.ANALYZED.name -> SkyBlueDeep
        ProjectStatus.DUBBED.name -> SoftLavenderDeep
        ProjectStatus.EXPORTED.name -> MintSuccess
        else -> TextMuted
    }

    fun speakerColor(index: Int): Color {
        val palette = listOf(
            SkyBlueDeep,
            SoftLavenderDeep,
            Color(0xFF4A78D4),
            Color(0xFF7E6CE0),
            Color(0xFF3E8E9E),
        )
        return palette[index.coerceAtLeast(0) % palette.size]
    }
}

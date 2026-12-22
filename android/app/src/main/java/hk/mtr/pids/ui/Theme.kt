package hk.mtr.pids.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import hk.mtr.pids.R

/**
 * The two faces the PIDS board uses, one per script. Android resolves an OTF from
 * res/font directly, so the family-name guessing the desktop build needs is gone.
 */
object PidsFonts {
    /** English text and digits — Myriad Pro Semibold. */
    val latin = FontFamily(Font(R.font.myriad_pro_semibold, weight = FontWeight.SemiBold))

    /** Traditional Chinese — DFLiSongHK-W5. */
    val chineseTraditional = FontFamily(Font(R.font.dflisong_hk_w5))

    /** Simplified Chinese — the system CJK face. */
    val chineseSimplified = FontFamily.Default

    fun text(language: String): FontFamily = when (language) {
        "EN" -> latin
        "SC" -> chineseSimplified
        else -> chineseTraditional
    }

    /** Weight for Latin text; the Chinese faces keep their own. */
    fun weight(language: String): FontWeight =
        if (language == "EN") FontWeight.SemiBold else FontWeight.Normal
}

object PidsColors {
    val statusBar = Color(0xFF002B54)
    val alternateRow = Color(0xFFC8EBFA)
    val promoText = Color(0xFF1A2B42)
    val statusText = Color(0xFFBFD8EA)
    val emptyText = Color(0xFF8A9AA8)
    val huhBackground = Color(0xFF923011)
}

@Composable
fun MtrPidsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF0B6FB8),
            surface = Color.White,
        ),
        content = content,
    )
}

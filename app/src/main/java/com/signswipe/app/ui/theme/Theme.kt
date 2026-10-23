package com.signswipe.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.signswipe.app.R

/** Design tokens copied from design/prototype.html `:root` (PRD §12.1). */
@Immutable
object Palette {
    val ink = Color(0xFF0F172A)
    val known = Color(0xFF34D399)
    val knownDark = Color(0xFF047857)
    val knownSoft = Color(0xFFD1FAE5)
    val knownText = Color(0xFF065F46)
    val unknown = Color(0xFFF43F5E)
    val unknownDark = Color(0xFFBE123C)
    val unknownSoft = Color(0xFFFFF1F2)
    // v1.1: pastel sky blue is the main accent (was bright cyan)
    val brand = Color(0xFF8FD3F8)
    val brandDark = Color(0xFF1F78B4)
    val brandSoft = Color(0xFFDDF1FD)
    val amber = Color(0xFFF59E0B)
    val amberSoft = Color(0xFFFEF3C7)
    val amberText = Color(0xFF78350F)
    val amberDeep = Color(0xFFB45309)
    val bg = Color(0xFFEEF8FE) // pastel sky page background
    val bg2 = Color(0xFFE3F2FC)
    val surface = Color(0xFFFFFFFF)
    val line = Color(0xFFE2E8F0)
    val lineStrong = Color(0xFFCBD5E1)
    val text = Color(0xFF0F172A)
    val textSub = Color(0xFF64748B)
    val textBody = Color(0xFF334155)
    val dots = Color(0x3389BFE0) // soft sky dots
    /** Outlines and hard shadows: a soft navy instead of pure ink, so edges read clean rather than heavy. */
    val outline = Color(0xFF2B3D5C)
    val scrim = Color(0x73000000)
    val stampYes = Color(0xFF059669)
    val stampNo = Color(0xFFE11D48)
    val tagFill = Color(0xFFECFDF5)
    val tagLine = Color(0xFF6EE7B7)
    val jamoFill = Color(0xFFEAF6FE)
}

object Dimens {
    val gutter = 16.dp
    val border = 2.dp
    val borderThin = 1.5.dp
    val popSm = 2.dp
    val popMd = 4.dp
    val buttonHeight = 50.dp
    val buttonRadius = 16.dp
    val cardRadius = 24.dp
    val minTouch = 48.dp
    val tabBarHeight = 64.dp
}

val Jakarta = FontFamily(
    Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans_extrabold, FontWeight.ExtraBold),
    Font(R.font.plus_jakarta_sans_extrabold, FontWeight.Black),
)

private val base = TextStyle(fontFamily = Jakarta, color = Palette.text)

val SignSwipeTypography = Typography(
    displayLarge = base.copy(fontSize = 44.sp, fontWeight = FontWeight.Bold, lineHeight = 52.sp),
    headlineLarge = base.copy(fontSize = 28.sp, fontWeight = FontWeight.Black, lineHeight = 34.sp),
    headlineMedium = base.copy(fontSize = 24.sp, fontWeight = FontWeight.Black, lineHeight = 30.sp),
    headlineSmall = base.copy(fontSize = 22.sp, fontWeight = FontWeight.Black, lineHeight = 28.sp),
    titleLarge = base.copy(fontSize = 20.sp, fontWeight = FontWeight.Black, lineHeight = 26.sp),
    titleMedium = base.copy(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 24.sp),
    titleSmall = base.copy(fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 22.sp),
    bodyLarge = base.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp),
    bodyMedium = base.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold, lineHeight = 22.sp),
    bodySmall = base.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold, lineHeight = 18.sp),
    labelLarge = base.copy(fontSize = 15.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp),
    labelMedium = base.copy(fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp),
    labelSmall = base.copy(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp),
)

@Composable
fun SignSwipeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Palette.known, onPrimary = Palette.ink, secondary = Palette.brand, onSecondary = Palette.ink,
            error = Palette.unknown, background = Palette.bg, onBackground = Palette.text, surface = Palette.surface, onSurface = Palette.text,
        ),
        typography = SignSwipeTypography,
        content = content,
    )
}

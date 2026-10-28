package com.signswipe.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.signswipe.app.R
import com.signswipe.core.domain.model.Lang

/**
 * v1.6 FR-150: the accent colours follow the app language, each a palette that feels at home for its readers.
 * Answer colours (mint = can read, rose = not yet) never change: they carry meaning.
 */
@Immutable
data class LangTheme(
    val key: String,
    val brand: Color,
    val brandDark: Color,
    val brandSoft: Color,
    val bg: Color,
    val bg2: Color,
    val dots: Color,
    val outline: Color,
    val jamoFill: Color,
) {
    companion object {
        /** English / default — Seoul sky: pastel sky blue on a pale sky page. */
        val SKY = LangTheme("sky", Color(0xFF8FD3F8), Color(0xFF1F78B4), Color(0xFFDDF1FD), Color(0xFFEEF8FE), Color(0xFFE3F2FC), Color(0x3389BFE0), Color(0xFF2B3D5C), Color(0xFFEAF6FE))
        /** Japanese — sakura: soft cherry-blossom pink with a sumi-indigo outline. */
        val SAKURA = LangTheme("sakura", Color(0xFFF6B7C9), Color(0xFFB0466A), Color(0xFFFDE8EF), Color(0xFFFFF6F9), Color(0xFFFBE9F0), Color(0x38E7A1B8), Color(0xFF3D3A5C), Color(0xFFFDEFF4))
        /**
         * Chinese — lantern: a soft coral red (lucky red, never alarm red) on warm ivory, lacquer-brown outlines;
         * the gold of the streak and stars sits naturally beside it.
         */
        val LANTERN = LangTheme("lantern", Color(0xFFF4A99A), Color(0xFFB5372B), Color(0xFFFDE5DD), Color(0xFFFFF8F0), Color(0xFFFCEBDD), Color(0x3DE8B48A), Color(0xFF4A2B26), Color(0xFFFFF1E6))

        fun forLang(lang: Lang): LangTheme = when (lang) {
            Lang.JA -> SAKURA
            Lang.ZH -> LANTERN
            else -> SKY
        }
    }
}

/** Design tokens copied from design/prototype.html `:root` (PRD §12.1). Accent tokens read the active [LangTheme]. */
object Palette {
    private val active = mutableStateOf(LangTheme.SKY)
    val theme: LangTheme get() = active.value
    internal fun use(t: LangTheme) { if (active.value != t) active.value = t }

    val ink = Color(0xFF0F172A)
    val known = Color(0xFF34D399)
    val knownDark = Color(0xFF047857)
    val knownSoft = Color(0xFFD1FAE5)
    val knownText = Color(0xFF065F46)
    val unknown = Color(0xFFF43F5E)
    val unknownDark = Color(0xFFBE123C)
    val unknownSoft = Color(0xFFFFF1F2)
    // v1.1: pastel sky blue is the main accent (was bright cyan)
    val brand: Color get() = active.value.brand
    val brandDark: Color get() = active.value.brandDark
    val brandSoft: Color get() = active.value.brandSoft
    val amber = Color(0xFFF59E0B)
    val amberSoft = Color(0xFFFEF3C7)
    val amberText = Color(0xFF78350F)
    val amberDeep = Color(0xFFB45309)
    val bg: Color get() = active.value.bg
    val bg2: Color get() = active.value.bg2
    val surface = Color(0xFFFFFFFF)
    val line = Color(0xFFE2E8F0)
    val lineStrong = Color(0xFFCBD5E1)
    val text = Color(0xFF0F172A)
    val textSub = Color(0xFF64748B)
    val textBody = Color(0xFF334155)
    val dots: Color get() = active.value.dots
    /** Outlines and hard shadows: a soft navy instead of pure ink, so edges read clean rather than heavy. */
    val outline: Color get() = active.value.outline
    val scrim = Color(0x73000000)
    val stampYes = Color(0xFF059669)
    val stampNo = Color(0xFFE11D48)
    val tagFill = Color(0xFFECFDF5)
    val tagLine = Color(0xFF6EE7B7)
    val jamoFill: Color get() = active.value.jamoFill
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
fun SignSwipeTheme(lang: Lang? = null, content: @Composable () -> Unit) {
    val theme = LangTheme.forLang(lang ?: com.signswipe.app.ui.common.currentLang())
    Palette.use(theme) // a snapshot write: screens reading Palette recompose with the new colours
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Palette.known, onPrimary = Palette.ink, secondary = Palette.brand, onSecondary = Palette.ink,
            error = Palette.unknown, background = Palette.bg, onBackground = Palette.text, surface = Palette.surface, onSurface = Palette.text,
        ),
        typography = SignSwipeTypography,
        content = content,
    )
}

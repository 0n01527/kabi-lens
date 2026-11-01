package com.signswipe.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.style.LineBreak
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
        // v1.8 (docs/REDESIGN_V2.md): flat design — white page, 1dp hairlines, one strong accent per language
        // (white text on it), a pale tint of the same hue for summary cards. Hairline and band are shared.
        private val HAIRLINE = Color(0xFFEBEDF0)
        private val BAND = Color(0xFFF5F6F8)

        /** English / default — Seoul sky blue. */
        val SKY = LangTheme("sky", Color(0xFF1B64DA), Color(0xFF1554C0), Color(0xFFEEF4FF), Color.White, BAND, Color.Transparent, HAIRLINE, Color(0xFFEEF4FF))
        /** Japanese — sakura: a deep cherry-blossom rose. */
        val SAKURA = LangTheme("sakura", Color(0xFFC2416B), Color(0xFFA3345A), Color(0xFFFDF0F4), Color.White, BAND, Color.Transparent, HAIRLINE, Color(0xFFFDF0F4))
        /** Chinese — lantern: a warm lucky red, softened towards terracotta (never alarm red). */
        val LANTERN = LangTheme("lantern", Color(0xFFC24A3A), Color(0xFFA33A2C), Color(0xFFFDF1EC), Color.White, BAND, Color.Transparent, HAIRLINE, Color(0xFFFDF1EC))

        /** v1.12 Traditional Chinese (Taiwan) — jade: a deep jade green (white text 5.4:1), distinct from the red lantern. */
        val JADE = LangTheme("jade", Color(0xFF0F766E), Color(0xFF0B5F59), Color(0xFFE8F5F3), Color.White, BAND, Color.Transparent, HAIRLINE, Color(0xFFE8F5F3))

        fun forLang(lang: Lang): LangTheme = when (lang) {
            Lang.JA -> SAKURA
            Lang.ZH -> LANTERN
            Lang.ZH_TW -> JADE
            else -> SKY
        }
    }
}

/** Design tokens copied from design/prototype.html `:root` (PRD §12.1). Accent tokens read the active [LangTheme]. */
object Palette {
    private val active = mutableStateOf(LangTheme.SKY)
    val theme: LangTheme get() = active.value
    internal fun use(t: LangTheme) { if (active.value != t) active.value = t }

    val ink = Color(0xFF111111)
    /** v1.8: text and icons on the accent fill. */
    val onBrand = Color.White
    /** v1.8: grey fill of chips, search fields and secondary buttons. */
    val fill = Color(0xFFF2F4F6)
    val known = Color(0xFF34D399)
    val knownDark = Color(0xFF0B7A55)
    val knownSoft = Color(0xFFD1FAE5)
    val knownText = Color(0xFF065F46)
    val unknown = Color(0xFFF43F5E)
    val unknownDark = Color(0xFFC2410C)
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
    val line = Color(0xFFEBEDF0)
    val lineStrong = Color(0xFFD1D6DB)
    val text = Color(0xFF111111)
    val textSub = Color(0xFF5F6B78)
    val textBody = Color(0xFF333D4B)
    val dots: Color get() = active.value.dots
    /** v1.8: 1dp hairline (#EBEDF0) for card edges and dividers; hard shadows are gone. */
    val outline: Color get() = active.value.outline
    val scrim = Color(0x73000000)
    val stampYes = Color(0xFF059669)
    val stampNo = Color(0xFFE11D48)
    val tagFill = Color(0xFFECFDF5)
    val tagLine = Color(0xFF6EE7B7)
    val jamoFill: Color get() = active.value.jamoFill
}

object Dimens {
    val gutter = 20.dp
    val border = 1.dp
    val borderThin = 1.dp
    val popSm = 0.dp
    val popMd = 0.dp
    val buttonHeight = 52.dp
    val buttonRadius = 14.dp
    val chipRadius = 999.dp
    val band = 8.dp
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

// QA Q-05/Q-11/Q-18: titles break at phrase boundaries with balanced lines (Japanese no longer splits a word
// like スポ/ット, and a last word such as "· Autumn" or "吗?" is not left alone on its own line).
val SignSwipeTypography = Typography(
    // v1.8: lighter weights and no tracking — bold is kept for titles, body text is medium (REDESIGN_V2 §2.5).
    displayLarge = base.copy(fontSize = 44.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 52.sp, letterSpacing = (-0.5).sp),
    headlineLarge = base.copy(fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 32.sp, letterSpacing = (-0.3).sp, lineBreak = LineBreak.Heading),
    headlineMedium = base.copy(fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 30.sp, letterSpacing = (-0.3).sp, lineBreak = LineBreak.Heading),
    headlineSmall = base.copy(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 28.sp, letterSpacing = (-0.2).sp, lineBreak = LineBreak.Heading),
    titleLarge = base.copy(fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 26.sp, lineBreak = LineBreak.Heading),
    titleMedium = base.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp, lineBreak = LineBreak.Heading),
    titleSmall = base.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold, lineHeight = 22.sp),
    bodyLarge = base.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium, lineHeight = 25.sp),
    bodyMedium = base.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium, lineHeight = 24.sp),
    bodySmall = base.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium, lineHeight = 19.sp),
    labelLarge = base.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
    labelMedium = base.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
    labelSmall = base.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
)

@Composable
fun SignSwipeTheme(lang: Lang? = null, content: @Composable () -> Unit) {
    val theme = LangTheme.forLang(lang ?: com.signswipe.app.ui.common.currentLang())
    Palette.use(theme) // a snapshot write: screens reading Palette recompose with the new colours
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Palette.brand, onPrimary = Palette.onBrand, secondary = Palette.brand, onSecondary = Palette.onBrand,
            error = Palette.unknown, background = Palette.bg, onBackground = Palette.text, surface = Palette.surface, onSurface = Palette.text,
        ),
        typography = SignSwipeTypography,
        content = content,
    )
}

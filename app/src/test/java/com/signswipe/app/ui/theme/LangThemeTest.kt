package com.signswipe.app.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.signswipe.app.ui.components.PopStyle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.core.domain.model.Lang
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class LangThemeTest {
    @get:Rule val compose = createComposeRule()

    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    @Test fun `FR-150 each language gets its own theme`() {
        assertEquals(LangTheme.SKY, LangTheme.forLang(Lang.EN))
        assertEquals(LangTheme.SAKURA, LangTheme.forLang(Lang.JA))
        assertEquals(LangTheme.LANTERN, LangTheme.forLang(Lang.ZH))
        assertEquals(LangTheme.JADE, LangTheme.forLang(Lang.ZH_TW)) // v1.12
        assertEquals(LangTheme.SKY, LangTheme.forLang(Lang("ko")))
        assertEquals(4, setOf(LangTheme.SKY.brand, LangTheme.SAKURA.brand, LangTheme.LANTERN.brand, LangTheme.JADE.brand).size)
    }

    @Test fun `FR-150 every theme keeps text readable (WCAG AA) and answer colours never change`() {
        listOf(LangTheme.SKY, LangTheme.SAKURA, LangTheme.LANTERN, LangTheme.JADE).forEach { t ->
            assertTrue(contrast(t.brandDark, Palette.surface) >= 4.5, "${t.key} brandDark on white")
            assertTrue(contrast(t.brand, Palette.surface) >= 4.5, "${t.key} accent text/icons on white")
            // v1.8: buttons are filled with the accent and carry white text
            assertTrue(contrast(Palette.onBrand, t.brand) >= 4.5, "${t.key} white on brand")
            assertTrue(contrast(t.brandDark, t.brandSoft) >= 4.5, "${t.key} accent on its pale tint")
            assertTrue(contrast(Palette.text, t.bg) >= 4.5, "${t.key} text on page")
            assertTrue(contrast(Palette.textSub, t.bg2) >= 4.5, "${t.key} captions on the grey band")
            assertTrue(contrast(Palette.textSub, Palette.fill) >= 4.5, "${t.key} captions on grey chips")
            // v1.8 hairline: visible against the page but never a heavy outline
            assertTrue(t.outline.luminance() < t.bg.luminance() && contrast(t.outline, t.bg) < 1.5, "${t.key} hairline")
        }
        // the Chinese red is never the "not yet" colour, and the "not yet" button is grey, not filled with red
        assertTrue(LangTheme.LANTERN.brand != Palette.unknownDark)
        assertTrue(PopStyle.CoralOutline.fill != LangTheme.LANTERN.brand)
        assertTrue(contrast(Palette.unknownDark, Palette.fill) >= 4.5, "not-yet text on its grey button")
    }

    @Test fun `FR-150 switching language recolours the screen`() {
        val lang = mutableStateOf(Lang.EN)
        compose.setContent { SignSwipeTheme(lang.value) { Box { Text(Palette.theme.key) } } }
        compose.onNodeWithText("sky").assertExists()
        lang.value = Lang.ZH
        compose.onNodeWithText("lantern").assertExists()
        assertEquals(LangTheme.LANTERN.brand, Palette.brand)
        assertEquals(PopStyle.Cyan.fill, LangTheme.LANTERN.brand)
        lang.value = Lang.JA
        compose.onNodeWithText("sakura").assertExists()
        lang.value = Lang.EN
        compose.onNodeWithText("sky").assertExists()
    }
}

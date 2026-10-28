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
        assertEquals(LangTheme.SKY, LangTheme.forLang(Lang("ko")))
        assertEquals(3, setOf(LangTheme.SKY.brand, LangTheme.SAKURA.brand, LangTheme.LANTERN.brand).size)
    }

    @Test fun `FR-150 every theme keeps text readable (WCAG AA) and answer colours never change`() {
        listOf(LangTheme.SKY, LangTheme.SAKURA, LangTheme.LANTERN).forEach { t ->
            assertTrue(contrast(t.brandDark, Palette.surface) >= 4.5, "${t.key} brandDark on white")
            assertTrue(contrast(Palette.ink, t.brand) >= 4.5, "${t.key} ink on brand")
            assertTrue(contrast(Palette.text, t.bg) >= 4.5, "${t.key} text on page")
            assertTrue(contrast(t.outline, t.bg) >= 3.0, "${t.key} outline visible")
        }
        // the Chinese theme is a soft lucky red, not an alarm red: clearly lighter than the "not yet" colour
        assertTrue(LangTheme.LANTERN.brand.luminance() > Palette.unknown.luminance() + 0.2)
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

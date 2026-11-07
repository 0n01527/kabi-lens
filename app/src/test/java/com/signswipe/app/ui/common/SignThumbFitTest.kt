package com.signswipe.app.ui.common

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.testing.TestContainer
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.theme.SignSwipeTheme
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.SignId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale
import kotlin.test.assertTrue

/**
 * QA Q-11 (rest): the 112dp season cards cut long names — "감천문화…", "Bulguksa Temple (Gye…", "Hwaseong Fortress (Su…".
 * Every season sign must show its whole Hangul name and its whole short meaning on the card, in every language.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SignThumbFitTest {
    @get:Rule val compose = createComposeRule()
    private val t = TestContainer()

    private fun layout(text: String): TextLayoutResult {
        val node = compose.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().first()
        val out = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(out)
        return out.first()
    }

    /** Cut = an ellipsis, or the visible lines end before the text does (didOverflow* is unreliable with fallback fonts). */
    private fun cut(r: TextLayoutResult) =
        (0 until r.lineCount).any { r.isLineEllipsized(it) || r.getLineRight(it) > r.layoutInput.constraints.maxWidth + 1 } ||
            r.getLineEnd(r.lineCount - 1, visibleEnd = true) < r.layoutInput.text.text.trimEnd().length

    @Test fun `Q-11 season cards show whole names and meanings`() {
        val signs = t.container.content.signs().associateBy { it.id }
        val ids = listOf("s124", "s125", "s138", "s137", "s129", "s128", "s144", "s159", "s139", "s198", "s188", "s163",
            "s189", "s183", "s140", "s194", "s193", "s059", "s161", "s10", "s145", "s158", "s152", "s08").map { SignId(it) }
        val bad = mutableListOf<String>()
        var shown by mutableStateOf(Lang.EN to signs.getValue(ids.first()))
        compose.setContent {
            val (lang, s) = shown
            val cfg = android.content.res.Configuration(LocalConfiguration.current).apply { setLocale(Locale.forLanguageTag(lang.code)) }
            CompositionLocalProvider(LocalAppContainer provides t.container, LocalConfiguration provides cfg) {
                SignSwipeTheme { SignThumb(s, {}, Modifier.width(112.dp)) }
            }
        }
        listOf(Lang.EN, Lang.JA, Lang.ZH, Lang.ZH_TW).forEach { lang ->
            ids.forEach { id ->
                val s = signs.getValue(id)
                compose.runOnIdle { shown = lang to s }
                compose.waitForIdle()
                if (cut(layout(s.hangul))) bad += "${lang.code} ${s.hangul}"
                val m = thumbMeaning(s.text(lang).meaning)
                if (cut(layout(m))) bad += "${lang.code} $m"
            }
        }
        assertTrue(bad.isEmpty(), "cut on the card: $bad")
    }
}

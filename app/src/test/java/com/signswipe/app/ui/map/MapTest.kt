package com.signswipe.app.ui.map

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.testing.TestContainer
import com.signswipe.app.ui.components.ToastState
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.navigation.LocalToast
import com.signswipe.app.ui.theme.SignSwipeTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp")
class MapTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val t = TestContainer()
    private var opened = 0

    private fun show() = compose.setContent {
        CompositionLocalProvider(LocalAppContainer provides t.container, LocalToast provides ToastState()) {
            SignSwipeTheme { MapRoute(onBack = {}, onOpenSession = { opened++ }) }
        }
    }

    @Test fun `FR-192 every TOP 10 course is a pin, top 3s are marked hot, city spots are in zoom boxes`() {
        show()
        compose.onNodeWithTag("map:korea").assertExists()
        listOf("seoul", "busan", "jeju", "ulsan", "udo").forEach { compose.onNodeWithTag("pin:$it").assertExists() }
        compose.onNodeWithTag("pin:seoul:hot", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("pin:jeju:hot", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("map:seoul").performScrollTo()
        compose.onNodeWithTag("pin:myeongdong").assertExists()
        compose.onNodeWithTag("pin:myeongdong:hot", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("map:busan").performScrollTo()
        compose.onNodeWithTag("pin:haeundae").assertExists()
    }

    @Test fun `FR-192 the filter shows only regions or only spots`() {
        show()
        compose.onNodeWithTag("map:filter:regions").performClick()
        compose.onNodeWithTag("pin:seoul").assertExists()
        compose.onNodeWithTag("pin:udo").assertDoesNotExist()
        compose.onNodeWithTag("map:seoul").assertDoesNotExist()
        compose.onNodeWithTag("map:filter:spots").performClick()
        compose.onNodeWithTag("pin:seoul").assertDoesNotExist()
        compose.onNodeWithTag("pin:udo").assertExists()
    }

    @Test fun `FR-192 tapping a pin shows the place and starts its course`() {
        show()
        compose.onNodeWithTag("map:hint").assertExists()
        compose.onNodeWithTag("pin:busan").performClick()
        compose.onNodeWithText("🌊 Busan").assertExists()
        compose.onNodeWithText("No. 2 · 17.2% of visitors").assertExists()
        compose.onNodeWithTag("map:start").performClick()
        compose.waitUntil(3_000) { opened == 1 }
        val busan = t.container.content.courses().first { it.id == "busan" }
        val q = t.session.value!!.queue.map { it.id }
        assertTrue(q.isNotEmpty() && q.all { it in busan.signIds })
    }

    @Test fun `Q-07 switching the filter drops a selected pin that is no longer shown`() {
        show()
        compose.onNodeWithTag("pin:busan").performClick()
        compose.onNodeWithText("🌊 Busan").assertExists()
        compose.onNodeWithTag("map:filter:spots").performClick()
        compose.onNodeWithText("🌊 Busan").assertDoesNotExist()
        compose.onNodeWithTag("map:hint").assertExists()
    }

    @Test fun `Q-04 Seoul up close - badges and names do not overlap and stay inside the box`() {
        show()
        compose.onNodeWithTag("map:seoul").performScrollTo()
        val box = compose.onNodeWithTag("map:seoul").fetchSemanticsNode().boundsInRoot
        val ids = listOf("myeongdong", "gyeongbokgung", "hongdae", "seongsu", "gangnam", "dongdaemun", "nseoultower")
        val rects = ids.flatMap { id ->
            listOf("icon", "label").map { part -> "$id:$part" to compose.onNodeWithTag("pin:$id:$part", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot }
        }
        rects.forEach { (n, r) -> assertTrue(r.left >= box.left - 1 && r.right <= box.right + 1 && r.top >= box.top - 1 && r.bottom <= box.bottom + 1, "$n outside the box") }
        for (i in rects.indices) for (j in i + 1 until rects.size) {
            val (a, ra) = rects[i]
            val (b, rb) = rects[j]
            val inter = ra.intersect(rb)
            assertTrue(inter.width <= 0.5f || inter.height <= 0.5f, "$a overlaps $b")
        }
    }
}

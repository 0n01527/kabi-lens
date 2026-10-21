package com.signswipe.app.shots

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.testing.TestContainer
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.theme.SignSwipeTheme
import com.signswipe.app.ui.theme.dottedBackground
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Base for visual snapshots of single screens (PNG under build/shots) to compare with design/prototype.html. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class Shots {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    val t = TestContainer()

    /** Prefix for file names, so locale/font variants of the same screens do not overwrite each other. */
    open val prefix: String = ""

    fun render(name: String, settle: Long = 600, content: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalAppContainer provides t.container) {
                SignSwipeTheme { Box(Modifier.fillMaxSize().dottedBackground()) { content() } }
            }
        }
        // let images decode on the IO dispatcher, then draw a few frames
        repeat(6) {
            Thread.sleep(150)
            compose.mainClock.advanceTimeBy(settle / 6)
            compose.waitForIdle()
        }
        val out = File(System.getProperty("shots.dir") ?: "build/shots").apply { mkdirs() }
        compose.runOnUiThread {
            val v = compose.activity.window.decorView
            val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(android.graphics.Canvas(bmp))
            File(out, "$prefix$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}

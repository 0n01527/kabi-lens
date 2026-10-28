package com.signswipe.app.shots

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.app.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Not a test of behaviour: renders screens to PNG for visual comparison with the HTML (run with -Pshots). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotProbe {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun shot(name: String) {
        val out = File(System.getProperty("shots.dir") ?: "build/shots").apply { mkdirs() }
        compose.runOnUiThread {
            val v = compose.activity.window.decorView
            val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(android.graphics.Canvas(bmp))
            File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun firstRun() {
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(300)
        shot("00-splash")
        // the splash waits for real file I/O before navigating: keep the clock moving until a screen replaces it
        val deadline = System.currentTimeMillis() + 10_000
        fun left() = compose.onAllNodes(androidx.compose.ui.test.hasTestTag("screen:splash")).fetchSemanticsNodes().isEmpty()
        while (!left() && System.currentTimeMillis() < deadline) {
            compose.mainClock.advanceTimeBy(250)
            Thread.sleep(50)
        }
        compose.mainClock.advanceTimeBy(800)
        shot("01-onboarding")
    }
}

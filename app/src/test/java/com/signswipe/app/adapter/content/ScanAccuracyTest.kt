package com.signswipe.app.adapter.content

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signswipe.core.domain.scan.ScanOutcome
import com.signswipe.core.domain.scan.SignMatcher
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertTrue

/**
 * v1.16 FR-202: how often the camera answer is wrong, measured on real OCR output.
 *
 * `scan_eval.json` holds what a Korean OCR read from (a) the 105 app photos under 7 phone-like distortions
 * (tilt, blur, dark + noise, glare, close-up, far away) and (b) real street photos of Korean signs. For each
 * photo a second reader (Gemini) checked which bundled signs are really written on it.
 * A "wrong answer" is a sign shown as found that is not on the photo. Guesses ("is it this?") are not answers.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ScanAccuracyTest {
    @Serializable private data class Item(val id: String, val truth: String? = null, val lines: List<String>, val visible: List<String> = emptyList(), val absent: List<String> = emptyList())
    @Serializable private data class Eval(val items: List<Item>)

    private val signs = AssetContentRepository(ApplicationProvider.getApplicationContext<Context>().assets).signs()
    private val eval = Json { ignoreUnknownKeys = true }.decodeFromString(
        Eval.serializer(), javaClass.classLoader!!.getResource("scan_eval.json")!!.readText(),
    )

    private fun found(item: Item) = ScanOutcome(item.lines, SignMatcher.match(item.lines, signs)).found.map { it.sign.id.value }

    @Test fun `FR-202 fewer than 1 in 100 camera answers is wrong (app photos under phone-like distortions and real street photos)`() {
        var answers = 0
        val wrong = mutableListOf<String>()
        eval.items.forEach { item ->
            val f = found(item)
            answers += f.size
            f.filter { it != item.truth && it !in item.visible }.forEach { wrong += "${item.id}: $it" }
        }
        val rate = wrong.size.toDouble() / answers
        println("FR-202 answers=$answers wrong=${wrong.size} rate=${"%.4f".format(rate)} items=${eval.items.size}")
        assertTrue(answers > 500, "the eval set is too small: $answers")
        assertTrue(rate < 0.01, "wrong answers ${wrong.size}/$answers: $wrong")
    }

    @Test fun `FR-202 the app photos are still found under distortions (no accuracy bought by answering less)`() {
        val app = eval.items.filter { it.truth != null }
        val hit = app.count { it.truth in found(it) }
        println("FR-202 app photos found=$hit of ${app.size}")
        assertTrue(hit >= app.size * 0.55, "found only $hit of ${app.size}")
    }
}

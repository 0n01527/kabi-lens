package com.signswipe.app.l10n

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Copy problems found in the device QA (2026-11-02, every language on a Galaxy S25 Ultra).
 * Each test failed on the strings as they were, which is how the findings were reproduced before fixing.
 */
class QaCopyTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "content/strings.json").exists() }
    private val json = Json.parseToJsonElement(File(root, "content/strings.json").readText()).jsonObject
    private val langs = listOf("en", "ja", "zh", "zh-TW", "ko")

    private fun s(lang: String, key: String): String = (json[lang] as JsonObject)[key]!!.let { if (it is JsonPrimitive) it.content else it.toString() }
    private fun all(lang: String): Map<String, String> = (json[lang] as JsonObject).mapValues { (_, v) -> if (v is JsonPrimitive) v.content else v.toString() }

    @Test fun `Q-02 the AI hint names the real tab, not a More menu that does not exist`() {
        langs.forEach { l ->
            val hint = s(l, "ai.noKey")
            assertTrue(s(l, "tab.profile") in hint, "$l: \"$hint\" should point to the ${s(l, "tab.profile")} tab")
            listOf("More", "その他", "更多").forEach { assertFalse(it in hint, "$l still says $it") }
        }
    }

    @Test fun `Q-05 Japanese topic names fit the topic tile (5 characters at most)`() {
        all("ja").filterKeys { it.startsWith("category.") }.forEach { (k, v) -> assertTrue(v.length <= 5, "ja $k = $v is cut on the tile") }
    }

    @Test fun `Q-08 language names are written in their own script in every language`() {
        langs.forEach { l ->
            assertEquals("简体中文", s(l, "lang.zh"), "$l lang.zh")
            assertEquals("繁體中文", s(l, "lang.zhTW"), "$l lang.zhTW")
        }
    }

    @Test fun `Q-09 Traditional Chinese uses Taiwan wording`() {
        val mainland = listOf("年齡段", "高亮", "羅馬音", "教程", "重置", "應用")
        all("zh-TW").forEach { (k, v) -> mainland.forEach { w -> assertFalse(w in v, "zh-TW $k = $v uses $w") } }
    }

    @Test fun `Q-11 the season header is one short phrase with the season in it`() {
        langs.forEach { l ->
            val title = s(l, "home.seasonTitle")
            assertTrue("{season}" in title, "$l home.seasonTitle has the season")
            assertFalse("·" in title, "$l home.seasonTitle is not two parts joined by a dot")
        }
    }

    @Test fun `Q-14 the sort label says Korean order without showing Hangul to Japanese readers`() {
        assertFalse("A–Z" in s("en", "sort.az"), "Hangul is not A–Z")
        assertFalse(Regex("[가-힣]").containsMatchIn(s("ja", "sort.az")), "ja sort.az shows Hangul")
    }

    @Test fun `Q-16 English uses one spelling (American, like romanization)`() {
        val british = Regex("""(?i)\b(colour\w*|travell\w*|centre|favourite\w*|licences?|neighbour\w*)\b""")
        all("en").forEach { (k, v) -> assertFalse(british.containsMatchIn(v), "en $k = $v") }
        val signs = Json.parseToJsonElement(File(root, "content/signs.json").readText()) as JsonArray
        signs.forEach { item ->
            val en = item.jsonObject["l10n"]!!.jsonObject["en"]!!.jsonObject
            en.forEach { (k, v) ->
                // official names keep their own spelling (Kyobo Book Centre)
                val text = v.jsonPrimitive.content.replace("Kyobo Book Centre", "")
                assertFalse(british.containsMatchIn(text), "${item.jsonObject["id"]} $k: $text")
            }
        }
    }

    @Test fun `Q-17 there is a greeting for a learner who already finished today`() {
        langs.forEach { l -> assertTrue(s(l, "home.hello.today").isNotBlank(), "$l home.hello.today") }
    }
}

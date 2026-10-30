package com.signswipe.app.l10n

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * LR-03, TC-I01~I03: content/strings.json is the single source; the generated XML must match it.
 * If this fails after editing strings.json, run `python tools/gen_android_strings.py`.
 */
class StringsResourcesTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "content/strings.json").exists() }
    private val json = Json.parseToJsonElement(File(root, "content/strings.json").readText()).jsonObject
    private val langs = Json.parseToJsonElement(File(root, "content/locales.json").readText()).let { e -> (e as kotlinx.serialization.json.JsonArray).map { it.jsonPrimitive.content } }
    private val placeholder = Regex("""\{(\w+)\}""")

    private fun table(lang: String): Map<String, Any> = (json[lang] as JsonObject).mapValues { (_, v) ->
        if (v is JsonPrimitive) v.content else v.jsonObject.mapValues { it.value.jsonPrimitive.content }
    }

    private fun texts(v: Any): List<String> = if (v is String) listOf(v) else (v as Map<*, *>).values.map { it as String }

    @Test fun `TC-I01 every language has exactly the English keys`() {
        val en = table("en").keys
        langs.forEach { l -> assertEquals(en, table(l).keys, "key mismatch in $l") }
    }

    @Test fun `TC-I02 placeholders match across languages and nothing is empty`() {
        val en = table("en")
        langs.forEach { l ->
            table(l).forEach { (k, v) ->
                texts(v).forEach { assertTrue(it.isNotBlank(), "$l.$k is empty") }
                val want = texts(en.getValue(k)).flatMap { t -> placeholder.findAll(t).map { it.value } }.toSet()
                val got = texts(v).flatMap { t -> placeholder.findAll(t).map { it.value } }.toSet()
                assertEquals(want, got, "placeholders differ in $l.$k")
            }
        }
    }

    @Test fun `TC-I03 generated strings xml is in sync with strings json`() {
        langs.forEach { l ->
            // v1.12: "zh-TW" lives in values-zh-rTW (and the same file in -rHK / -rMO)
            val folder = when { l == "en" -> "values"; "-" in l -> "values-" + l.substringBefore('-') + "-r" + l.substringAfter('-'); else -> "values-$l" }
            val file = File(root, "app/src/main/res/$folder/strings.xml")
            assertTrue(file.exists(), "missing $file — run tools/gen_android_strings.py")
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
            val xml = mutableMapOf<String, String>()
            val strings = doc.getElementsByTagName("string")
            for (i in 0 until strings.length) (strings.item(i) as Element).let { xml[it.getAttribute("name")] = it.textContent }
            val plurals = doc.getElementsByTagName("plurals")
            for (i in 0 until plurals.length) (plurals.item(i) as Element).let { p ->
                val items = p.getElementsByTagName("item")
                for (j in 0 until items.length) (items.item(j) as Element).let { xml[p.getAttribute("name") + "#" + it.getAttribute("quantity")] = it.textContent }
            }
            val en = table("en")
            table(l).forEach { (k, v) ->
                val name = k.replace('.', '_')
                val order = texts(en.getValue(k)).flatMap { t -> placeholder.findAll(t).map { it.groupValues[1] } }.distinct()
                fun expected(t: String): String {
                    var s = if (order.isEmpty()) t else t.replace("%", "%%")
                    order.forEachIndexed { i, n -> s = s.replace("{$n}", "%${i + 1}$" + (if (n == "n" || n == "i") "d" else "s")) }
                    return s
                }
                fun unescape(t: String) = t.replace("\\'", "'").replace("\\\"", "\"").replace("\\n", "\n").removePrefix("\\")
                if (v is String && en.getValue(k) is String) {
                    assertEquals(expected(v), xml[name]?.let(::unescape), "$l/$name")
                } else {
                    val forms = if (v is String) mapOf("other" to v) else (v as Map<*, *>).mapKeys { it.key as String }.mapValues { it.value as String }
                    forms.forEach { (q, t) -> assertEquals(expected(t), xml["$name#$q"]?.let(::unescape), "$l/$name#$q") }
                }
            }
        }
    }
}

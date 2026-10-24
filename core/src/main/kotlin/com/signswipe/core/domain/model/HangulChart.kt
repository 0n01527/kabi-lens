package com.signswipe.core.domain.model

/** One consonant or vowel cell. [say] is the Korean name used for pronunciation (e.g. "기역"). FR-90. */
data class JamoCell(val jamo: String, val say: String, val reading: Map<Lang, String>) {
    fun reading(lang: Lang): String = reading[lang] ?: reading[Lang.EN] ?: ""
}

/** One final-consonant row: representative sound ← batchim that sound like it. */
/** [say] is an example word ending in this sound (e.g. 부엌); [example] shows how it is pronounced ("부엌 [부억]"). */
data class FinalRow(val jamo: String, val members: String, val say: String, val example: String = "")

data class HangulChart(val consonants: List<JamoCell>, val vowels: List<JamoCell>, val finals: List<FinalRow>)

package com.signswipe.core.domain.hangul

/** FR-41: split a precomposed Hangul syllable (U+AC00..U+D7A3) into its jamo, like the prototype `decompose`. */
object HangulDecomposer {
    private const val BASE = 0xAC00
    private const val LAST = 0xD7A3
    private val CHO = "ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ".map(Char::toString)
    private val JUNG = "ㅏㅐㅑㅒㅓㅔㅕㅖㅗㅘㅙㅚㅛㅜㅝㅞㅟㅠㅡㅢㅣ".map(Char::toString)
    private val JONG = listOf("") + "ㄱㄲㄳㄴㄵㄶㄷㄹㄺㄻㄼㄽㄾㄿㅀㅁㅂㅄㅅㅆㅇㅈㅊㅋㅌㅍㅎ".map(Char::toString)

    /** Jamo of [syllable] (initial, medial, optional final), or null when it is not exactly one syllable. */
    fun decompose(syllable: String): List<String>? {
        if (syllable.length != 1) return null
        val code = syllable[0].code
        if (code !in BASE..LAST) return null
        val c = code - BASE
        return listOf(CHO[c / 588], JUNG[(c % 588) / 28], JONG[c % 28]).filter { it.isNotEmpty() }
    }

    /** The tappable blocks of a sign text: every visible character (by code point), spaces dropped. */
    fun blocks(text: String): List<String> {
        val out = ArrayList<String>()
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val n = Character.charCount(cp)
            if (!Character.isWhitespace(cp)) out += text.substring(i, i + n)
            i += n
        }
        return out
    }
}

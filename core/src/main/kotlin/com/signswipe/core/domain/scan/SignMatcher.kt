package com.signswipe.core.domain.scan

import com.signswipe.core.domain.hangul.HangulDecomposer
import com.signswipe.core.domain.model.Sign

/** One bundled sign that a photographed text looks like. [exact] = the sign's letters appear verbatim. */
data class ScanMatch(val sign: Sign, val score: Double, val exact: Boolean)

/**
 * v1.5 FR-140: turns the lines an on-device OCR read from a street photo into the bundled signs they show.
 *
 * Street photos come with shop names, numbers and latin text around the word, letters the OCR misread,
 * and vertical signs read one syllable per line. So:
 * - only Hangul syllables count (spaces, latin, digits, arrows dropped);
 * - each line is tried alone and all lines joined (vertical signs);
 * - a sign whose letters appear verbatim scores 0.90–0.99 (longer, more specific signs higher);
 * - otherwise the closest window of the text is compared jamo by jamo (one misread jamo is forgiven),
 *   scoring at most 0.85 so a verbatim hit always ranks first. Only about one jamo per 8 may differ, so
 *   칼국수 is not taken for 막국수;
 * - a shop-type sign ending in 집 also matches its food word alone (손칼국수 → 칼국수집), as a guess (v1.16);
 * - a line ending in the start of a sign (화장 → 화장실), as the phone's OCR sometimes cuts the last syllable, is a guess (v1.17.3).
 *
 * v1.16 FR-202 (accuracy): only verbatim hits are reported as "found". A jamo-close (fuzzy) hit is only a guess:
 * the screen asks "is it this?" and offers the AI check, so a misread never shows up as a confident answer.
 * Two-syllable signs are compared only with two-syllable windows (약곡 → 약국 still works, but a window that
 * straddles two words, like 가치 → 치과, does not).
 */
object SignMatcher {
    private const val FUZZY_MIN = 0.75

    fun hangul(text: String): String = text.filter { it in '가'..'힣' }

    fun match(lines: List<String>, signs: List<Sign>, limit: Int = 3): List<ScanMatch> {
        val parts = lines.map(::hangul).filter { it.isNotEmpty() }
        if (parts.isEmpty()) return emptyList()
        val words = wordsOf(lines)
        val candidates = (parts + parts.joinToString("")).distinct()
        return signs.mapNotNull { sign -> score(sign.hangul, words, candidates)?.let { (s, exact) -> ScanMatch(sign, s, exact) } }
            .sortedWith(compareByDescending<ScanMatch> { it.score }.thenByDescending { hangul(it.sign.hangul).length })
            .take(limit)
    }

    private val WORD = Regex("[가-힣]+")

    /**
     * v1.16 FR-202: the Hangul words of a line, as they stand on the sign. Letters spaced out one by one
     * ("편 의 점", "강 남") are one word.
     */
    internal fun words(line: String): List<String> {
        val out = mutableListOf<String>()
        var spacedLetters = false
        WORD.findAll(line).map { it.value }.forEach { w ->
            if (w.length == 1 && spacedLetters) {
                out[out.lastIndex] = out.last() + w
            } else {
                out += w
                spacedLetters = w.length == 1
            }
        }
        return out
    }

    /** Words per line, plus vertical signs: consecutive lines of one or two syllables read top to bottom. */
    private fun wordsOf(lines: List<String>): List<List<String>> {
        val perLine = lines.map(::words)
        val vertical = mutableListOf<List<String>>()
        val run = mutableListOf<String>()
        (perLine + listOf(null)).forEach { ws ->
            if (ws != null && ws.size == 1 && ws[0].length <= 2) {
                run += ws[0]
            } else {
                if (run.size >= 2) vertical += listOf(run.joinToString(""))
                run.clear()
            }
        }
        return perLine.filter { it.isNotEmpty() } + vertical
    }

    /**
     * v1.16 FR-202: a verbatim hit must stand on the sign as a word, not be stitched from neighbouring words:
     * - the whole word (1.0), or inside one word — but a two-syllable sign only at the end of a word
     *   (동쪽출구 → 출구, 돌계단 → 계단; not 스마트폰 → 마트, 계단을 → 계단);
     * - or several whole words in a row (남대문 시장 → 남대문시장, 갈아타는 곳), for signs of three syllables or more;
     *   so 사도세자의 원침 never reads as 의원 and 소개서면서 점점 never as 서점;
     * - a line of prose (five words or more, or 20 syllables or more: an information board, a leaflet) is not a sign.
     */
    private fun verbatim(sign: String, words: List<List<String>>): Double? {
        val t = hangul(sign)
        val multiWord = sign.trim().contains(' ')
        var best: Double? = null
        for (ws in words) {
            if (ws.size >= PROSE_WORDS || ws.sumOf { it.length } >= PROSE_SYLLABLES) continue
            for (i in ws.indices) {
                val w = ws[i]
                if (w == t) return 1.0
                if (t.length >= 2 && w.contains(t) && (t.length >= 3 || endsAsWord(w, t))) best = maxOf(best ?: 0.0, 0.90 + 0.09 * t.length / w.length)
                var acc = w
                var j = i
                while (j + 1 < ws.size && acc.length < t.length) {
                    j++
                    acc += ws[j]
                    if (acc == t && (t.length >= 3 || multiWord)) best = maxOf(best ?: 0.0, 0.99)
                }
            }
        }
        return best
    }

    /**
     * A two-syllable sign at the end of a short word (출입구, 이마트, 여권접수), but not where the word is something
     * else that happens to end the same way (조선민주주의, 주주의 → 주의; 스마트 → 마트).
     */
    private fun endsAsWord(w: String, t: String): Boolean =
        w.endsWith(t) && w.length <= 5 && NOT_THE_SIGN[t].orEmpty().none { w.endsWith(it) }

    private const val PROSE_WORDS = 5
    private const val PROSE_SYLLABLES = 20
    private val NOT_THE_SIGN = mapOf("주의" to listOf("주주의"), "마트" to listOf("스마트"))

    private fun score(sign: String, words: List<List<String>>, candidates: List<String>): Pair<Double, Boolean>? {
        val target = hangul(sign)
        if (target.isEmpty()) return null
        verbatim(sign, words)?.let { return it to true }
        // v1.16 FR-202: a shop sign's food word alone (손칼국수 → 칼국수집) is a guess now — 돼지국밥 is not 국밥집
        val stem = target.removeSuffix("집").takeIf { it != target && it.length >= 2 }
        if (stem != null && words.any { ws -> ws.any { it.contains(stem) } }) return 0.86 to false
        if (target.length < 2) return null
        candidates.mapNotNull { fuzzy(target, it) }.maxOrNull()?.let { return it * 0.85 to false }
        // v1.17.3: the phone's OCR can drop a sign's last syllable at the edge of its box (전통 화장실 → 전통 화장)
        return if (cutOff(target, words)) 0.80 to false else null
    }

    /**
     * v1.17.3: a line ends with the start of [target] — two thirds of it or more, at least two syllables
     * (화장 → 화장실, 편의 → 편의점). Only ever a guess: 화장 could as well be 화장품.
     */
    private fun cutOff(target: String, words: List<List<String>>): Boolean =
        target.length >= 3 && words.any { ws ->
            val w = ws.lastOrNull() ?: return@any false
            w.length >= 2 && w.length < target.length && w.length * 3 >= target.length * 2 && target.startsWith(w)
        }

    /** Best jamo similarity between [target] and any window of [text] of about the same length, if close enough. */
    private fun fuzzy(target: String, text: String): Double? {
        val t = jamo(target)
        val maxEdits = maxOf(1, t.length / 8)
        var best = 0.0
        val lengths = if (target.length <= 2) target.length..target.length else (target.length - 1)..(target.length + 1)
        for (len in lengths) {
            if (len > text.length) break
            for (i in 0..text.length - len) {
                val w = jamo(text.substring(i, i + len))
                val d = levenshtein(t, w)
                if (d > maxEdits) continue
                val sim = 1.0 - d.toDouble() / maxOf(t.length, w.length)
                if (sim > best) best = sim
            }
        }
        return best.takeIf { it >= FUZZY_MIN }
    }

    private fun jamo(s: String): String = s.map { HangulDecomposer.decompose(it.toString())?.joinToString("") ?: it.toString() }.joinToString("")

    private fun levenshtein(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            prev = cur
        }
        return prev[b.length]
    }
}

/**
 * What the camera read and which bundled signs it looks like (FR-140~142).
 * v1.17 FR-204: [spots] are all the signs on the photo (numbered boxes); [framed] = only the aiming frame was read;
 * [spot] = the number the learner picked, whose lines are the ones read.
 */
data class ScanOutcome(
    val lines: List<String>,
    val matches: List<ScanMatch>,
    val spots: List<SignSpot> = emptyList(),
    val framed: Boolean = false,
    val spot: Int? = null,
) {
    /** v1.16 FR-202: signs whose letters really are in the photo — the only answers shown as "found". */
    val found: List<ScanMatch> get() = matches.filter { it.exact }

    /** v1.16 FR-202: close guesses (a jamo or so off), shown only when nothing was found, and never as an answer. */
    val maybe: List<ScanMatch> get() = if (matches.any { it.exact }) emptyList() else matches

    /** Hangul only, for the syllable breakdown and pronunciation when no sign matched (FR-142). */
    val hangul: String get() = SignMatcher.hangul(lines.joinToString(""))
    val nothingRead: Boolean get() = hangul.isEmpty()
}

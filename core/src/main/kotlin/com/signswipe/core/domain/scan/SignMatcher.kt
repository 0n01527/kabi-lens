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
 * - a shop-type sign ending in 집 also matches its food word alone (손칼국수 → 칼국수집), just below a verbatim hit.
 */
object SignMatcher {
    private const val FUZZY_MIN = 0.75

    fun hangul(text: String): String = text.filter { it in '가'..'힣' }

    fun match(lines: List<String>, signs: List<Sign>, limit: Int = 3): List<ScanMatch> {
        val parts = lines.map(::hangul).filter { it.isNotEmpty() }
        if (parts.isEmpty()) return emptyList()
        val candidates = (parts + parts.joinToString("")).distinct()
        return signs.mapNotNull { sign -> score(hangul(sign.hangul), candidates)?.let { (s, exact) -> ScanMatch(sign, s, exact) } }
            .sortedWith(compareByDescending<ScanMatch> { it.score }.thenByDescending { hangul(it.sign.hangul).length })
            .take(limit)
    }

    private fun score(target: String, candidates: List<String>): Pair<Double, Boolean>? {
        if (target.isEmpty()) return null
        val stem = target.removeSuffix("집").takeIf { it != target && it.length >= 2 }
        var best: Pair<Double, Boolean>? = null
        for (c in candidates) {
            val s: Pair<Double, Boolean>? = when {
                c == target -> 1.0 to true
                target.length >= 2 && c.contains(target) -> (0.90 + 0.09 * target.length / c.length) to true
                stem != null && c.contains(stem) -> (0.86 + 0.03 * stem.length / c.length) to true
                target.length >= 2 -> fuzzy(target, c)?.let { it * 0.85 to false }
                else -> null
            }
            if (s != null && (best == null || s.first > best.first)) best = s
        }
        return best
    }

    /** Best jamo similarity between [target] and any window of [text] of about the same length, if close enough. */
    private fun fuzzy(target: String, text: String): Double? {
        val t = jamo(target)
        val maxEdits = maxOf(1, t.length / 8)
        var best = 0.0
        for (len in (target.length - 1).coerceAtLeast(1)..(target.length + 1)) {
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

/** What the camera read and which bundled signs it looks like (FR-140~142). */
data class ScanOutcome(val lines: List<String>, val matches: List<ScanMatch>) {
    /** Hangul only, for the syllable breakdown and pronunciation when no sign matched (FR-142). */
    val hangul: String get() = SignMatcher.hangul(lines.joinToString(""))
    val nothingRead: Boolean get() = hangul.isEmpty()
}

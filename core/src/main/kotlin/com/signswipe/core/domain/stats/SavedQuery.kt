package com.signswipe.core.domain.stats

import com.signswipe.core.domain.model.CardProgress
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.Sign
import com.signswipe.core.domain.model.SignId
import java.text.Collator
import java.util.Locale

enum class SavedSort { RECENT, AZ, HARD }

data class SavedList(val items: List<Sign>, val anySaved: Boolean)

/** Saved signs with topic filter and sort (FR-60~62). */
object SavedQuery {
    fun query(signs: List<Sign>, progress: Map<SignId, CardProgress>, filter: Category?, sort: SavedSort): SavedList {
        val p = { s: Sign -> progress[s.id] ?: CardProgress() }
        val saved = signs.filter { p(it).saved }
        val list = saved.filter { filter == null || it.category == filter }
        val korean = Collator.getInstance(Locale.KOREAN) // per call: Collator instances are not safe to share across threads
        val byHangul = Comparator<Sign> { a, b -> korean.compare(a.hangul, b.hangul) }
        val sorted = when (sort) {
            SavedSort.RECENT -> list.sortedByDescending { p(it).savedAt }
            SavedSort.AZ -> list.sortedWith(byHangul)
            SavedSort.HARD -> list.sortedWith(compareByDescending<Sign> { p(it).unknown }.then(byHangul))
        }
        return SavedList(sorted, saved.isNotEmpty())
    }
}

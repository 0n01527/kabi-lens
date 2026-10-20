package com.signswipe.core.fakes

import com.signswipe.core.domain.model.Box
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.ImageCredit
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Sign
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.model.SignText

/** Builders for test signs. */
object TestSigns {
    fun sign(
        id: String,
        hangul: String = "간판$id",
        category: Category = Category.FOOD,
        difficulty: Int = 1,
        ja: SignText? = null,
    ): Sign = Sign(
        id = SignId(id),
        hangul = hangul,
        romanization = "rom-$id",
        pronunciation = "",
        category = category,
        difficulty = difficulty,
        isLoanword = false,
        image = "signs/$id.webp",
        targetBox = Box(0.1f, 0.2f, 0.5f, 0.1f),
        l10n = buildMap {
            put(Lang.EN, SignText("rom-$id", "meaning-$id", "desc-$id", "tip-$id"))
            if (ja != null) put(Lang.JA, ja)
        },
        credit = ImageCredit("t", "author", "license", "", "", ""),
    )

    /** n signs s01..sNN spread over categories in order. */
    fun many(n: Int): List<Sign> = (1..n).map { i ->
        sign("s%02d".format(i), category = Category.entries[(i - 1) % Category.entries.size], difficulty = 1 + (i - 1) % 3)
    }
}

package com.signswipe.core.domain.model

@JvmInline
value class SignId(val value: String)

/** Highlight rectangle as fractions of the photo (0..1). FR-23. */
data class Box(val x: Float, val y: Float, val w: Float, val h: Float) {
    init {
        require(x >= 0f && y >= 0f && w > 0f && h > 0f) { "box must be positive: $this" }
        require(x + w <= 1.0001f && y + h <= 1.0001f) { "box must stay inside the photo: $this" }
    }
}

/** Localised explanation of a sign. reading = romanization (en) or katakana (ja). LR-05. */
data class SignText(val reading: String, val meaning: String, val description: String, val tip: String) {
    companion object {
        val EMPTY = SignText("", "", "", "")
    }
}

data class ImageCredit(
    val title: String,
    val author: String,
    val license: String,
    val licenseUrl: String,
    val sourceUrl: String,
    val modified: String,
)

data class Sign(
    val id: SignId,
    val hangul: String,
    val romanization: String,
    val pronunciation: String,
    val category: Category,
    val difficulty: Int,
    val isLoanword: Boolean,
    val image: String,
    val targetBox: Box,
    val l10n: Map<Lang, SignText>,
    val credit: ImageCredit,
) {
    init {
        require(hangul.isNotBlank()) { "sign ${id.value} has no text" }
        require(difficulty in 1..3) { "difficulty must be 1..3 (${id.value})" }
    }

    /** LR-04: requested language → English → empty. */
    fun text(lang: Lang): SignText = l10n[lang] ?: l10n[Lang.EN] ?: SignText.EMPTY
}

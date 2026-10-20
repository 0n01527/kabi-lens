package com.signswipe.core.domain.model

/** Language of the UI and explanations (the learning target is always Korean). LR-01. */
@JvmInline
value class Lang(val code: String) {
    companion object {
        val EN = Lang("en")
        val JA = Lang("ja")

        /** "JA", "ja-JP", "ja_JP" → Lang("ja"). */
        fun of(tag: String): Lang = Lang(tag.trim().lowercase().split('-', '_').first())
    }
}

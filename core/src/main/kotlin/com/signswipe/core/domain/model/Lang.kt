package com.signswipe.core.domain.model

/** Language of the UI and explanations (the learning target is always Korean). LR-01. */
@JvmInline
value class Lang(val code: String) {
    companion object {
        val EN = Lang("en")
        val JA = Lang("ja")
        /** v1.4: Simplified Chinese — mainland China is the largest group of visitors to Korea. */
        val ZH = Lang("zh")

        /** "JA", "ja-JP", "ja_JP" → Lang("ja"); "zh-Hans-CN" → Lang("zh"). */
        fun of(tag: String): Lang = Lang(tag.trim().lowercase().split('-', '_').first())
    }
}

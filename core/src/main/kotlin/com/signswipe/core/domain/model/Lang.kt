package com.signswipe.core.domain.model

/** Language of the UI and explanations (the learning target is always Korean). LR-01. */
@JvmInline
value class Lang(val code: String) {
    companion object {
        val EN = Lang("en")
        val JA = Lang("ja")
        /** v1.4: Simplified Chinese — mainland China is the largest group of visitors to Korea. */
        val ZH = Lang("zh")

        /** v1.12: Traditional Chinese, written for Taiwan; Hong Kong and Macau devices use it too. */
        val ZH_TW = Lang("zh-TW")

        /** v1.14.1: Korean UI for the developer's own checks, labelled "한국어 (개발자 버전)". Sign texts fall back to English. */
        val KO = Lang("ko")

        private val TRADITIONAL = setOf("tw", "hk", "mo", "hant")

        /**
         * "JA", "ja-JP", "ja_JP" → Lang("ja"); "zh-Hans-CN", "zh-CN" → Lang("zh");
         * "zh-TW", "zh-Hant", "zh-HK", "zh-MO" → Lang("zh-TW").
         */
        fun of(tag: String): Lang {
            val parts = tag.trim().lowercase().split('-', '_').filter { it.isNotEmpty() }
            val base = parts.firstOrNull() ?: return EN
            if (base == "zh") return if (parts.drop(1).any { it in TRADITIONAL } && "hans" !in parts) ZH_TW else ZH
            return Lang(base)
        }
    }
}

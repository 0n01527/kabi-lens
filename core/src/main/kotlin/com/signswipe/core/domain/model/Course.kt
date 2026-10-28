package com.signswipe.core.domain.model

/** Title, one-line pitch and the place name of a course in one language (v1.7: [place] so English readers see "Seoul", not 서울). */
data class CourseText(val title: String, val description: String, val place: String = "")

/** v1.7: TOP 10 regions (FR-130) or TOP 10 spots visitors loved most (FR-160). */
enum class CourseKind(val key: String) {
    REGION("region"), SPOT("spot");

    companion object {
        fun fromKey(key: String?): CourseKind = entries.firstOrNull { it.key == key } ?: REGION
    }
}

/**
 * v1.3 (FR-130): a region course — one of the TOP 10 regions foreign visitors go to, with that region's
 * specialties plus the signs a visitor meets most on the way (station, market, restroom...).
 * [region] is the Korean name shown on the card; [rank] and [visitShare] (% of foreign visitors who went there,
 * multiple answers) come from the 2025 inbound tourist survey. Equal shares share a rank.
 */
data class Course(
    val id: String,
    val region: String,
    val signIds: List<SignId>,
    val l10n: Map<Lang, CourseText>,
    val rank: Int = 0,
    val visitShare: Double? = null,
    val kind: CourseKind = CourseKind.REGION,
) {
    init {
        require(id.isNotBlank()) { "course has no id" }
        require(rank >= 0) { "course $id has a negative rank" }
        require(visitShare == null || visitShare in 0.0..100.0) { "course $id share must be a percentage" }
        require(signIds.isNotEmpty()) { "course $id has no signs" }
        require(signIds.toSet().size == signIds.size) { "course $id lists a sign twice" }
    }

    fun text(lang: Lang): CourseText = l10n[lang] ?: l10n[Lang.EN] ?: CourseText(region, "")

    /** The place name for a reader of [lang]; Hangul only as the last fallback (v1.7 English-first UI). */
    fun place(lang: Lang): String = text(lang).place.ifBlank { l10n[Lang.EN]?.place.orEmpty() }.ifBlank { region }
}

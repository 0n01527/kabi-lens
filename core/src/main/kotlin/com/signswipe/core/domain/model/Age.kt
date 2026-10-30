package com.signswipe.core.domain.model

/**
 * v1.9 (FR-170): the learner's age range — never a birth date. Chosen once (onboarding or settings), kept only on
 * the phone, and used for recommendations only: every sign and course stays open to every age.
 */
enum class AgeGroup(val key: String) {
    UNSET("none"),
    TEENS("10s"),
    TWENTIES("20s"),
    MIDDLE("30s40s"),
    SENIOR("50plus"),
    ;

    companion object {
        fun fromKey(key: String?): AgeGroup = entries.firstOrNull { it.key == key } ?: UNSET
    }
}

/**
 * What an age range changes (content/age_profiles.json): which new signs come first ([focus], in that order),
 * which courses are recommended ([courseIds]) and the starting session size / speech speed suggested when the
 * range is picked. Null defaults leave the user's setting alone.
 */
data class AgeProfile(
    val group: AgeGroup,
    val focus: List<SignId>,
    val courseIds: List<String>,
    val sessionSize: Int? = null,
    val rate: Float? = null,
) {
    init {
        require(group != AgeGroup.UNSET) { "UNSET has no profile" }
        require(sessionSize == null || sessionSize in Settings.SIZES) { "${group.key}: session size must be one of ${Settings.SIZES}" }
        require(rate == null || Settings.RATES.any { kotlin.math.abs(it - rate) < 0.001f }) { "${group.key}: rate must be one of ${Settings.RATES}" }
    }
}

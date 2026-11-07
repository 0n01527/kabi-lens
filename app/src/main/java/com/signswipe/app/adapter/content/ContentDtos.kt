package com.signswipe.app.adapter.content

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** JSON shape of content/signs.json (DR §11.1). Mapped to domain in [ContentMapper]. */
@Serializable
internal data class SignDto(
    val id: String,
    val text: String,
    val romanization: String,
    val pronunciation: String = "",
    val category: String,
    val difficulty: Int,
    @SerialName("is_loanword") val isLoanword: Boolean = false,
    val image: String,
    @SerialName("target_box") val targetBox: List<Float>,
    val l10n: Map<String, SignTextDto>,
    @SerialName("image_credit") val imageCredit: CreditDto,
    val full: String? = null,
)

@Serializable
internal data class SignTextDto(
    val reading: String = "",
    val meaning: String = "",
    val description: String = "",
    val tip: String = "",
    val full: String = "",
)

@Serializable
internal data class CreditDto(
    val title: String = "",
    val author: String = "",
    val license: String = "",
    @SerialName("license_url") val licenseUrl: String = "",
    @SerialName("source_url") val sourceUrl: String = "",
    val modified: String = "",
)

@Serializable
internal data class ChartDto(
    val consonants: List<JamoDto>,
    val vowels: List<JamoDto>,
    val finals: List<FinalDto>,
)

@Serializable
internal data class JamoDto(val jamo: String, val say: String, val reading: Map<String, String>)

@Serializable
internal data class FinalDto(val jamo: String, val members: String, val say: String, val example: String = "")

/** v1.3 content/courses.json: a course lists sign ids in study order. */
@Serializable
internal data class CourseDto(
    val id: String,
    val region: String,
    val signs: List<String>,
    val l10n: Map<String, CourseTextDto>,
    val rank: Int = 0,
    @SerialName("visit_share") val visitShare: Double? = null,
    val kind: String? = null,
    /** v1.11 FR-192: map emoji and [lat, lon]. */
    val icon: String? = null,
    val pin: List<Double>? = null,
)

/** v1.9 content/age_profiles.json (FR-170). */
@Serializable
internal data class AgeProfileDto(
    val group: String,
    val focus: List<String> = emptyList(),
    val courses: List<String> = emptyList(),
    @SerialName("session_size") val sessionSize: Int? = null,
    val rate: Float? = null,
    val note: String = "",
)

@Serializable
internal data class CourseTextDto(val title: String = "", val description: String = "", val place: String = "")

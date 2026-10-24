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
)

@Serializable
internal data class SignTextDto(
    val reading: String = "",
    val meaning: String = "",
    val description: String = "",
    val tip: String = "",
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

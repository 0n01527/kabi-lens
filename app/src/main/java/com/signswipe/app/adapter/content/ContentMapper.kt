package com.signswipe.app.adapter.content

import com.signswipe.core.domain.model.AgeGroup
import com.signswipe.core.domain.model.AgeProfile
import com.signswipe.core.domain.model.Box
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.Course
import com.signswipe.core.domain.model.CourseKind
import com.signswipe.core.domain.model.CourseText
import com.signswipe.core.domain.model.FinalRow
import com.signswipe.core.domain.model.HangulChart
import com.signswipe.core.domain.model.ImageCredit
import com.signswipe.core.domain.model.JamoCell
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Sign
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.model.SignText
import com.signswipe.core.port.ContentFormatException
import kotlinx.serialization.json.Json

internal object ContentMapper {
    private val json = Json { ignoreUnknownKeys = true }

    fun parseSigns(text: String): List<Sign> {
        val dtos = runCatching { json.decodeFromString<List<SignDto>>(text) }
            .getOrElse { throw ContentFormatException("signs.json is not valid", it) }
        val signs = dtos.map { dto -> runCatching { dto.toDomain() }.getOrElse { throw ContentFormatException("sign '${dto.id}': ${it.message}", it) } }
        val dup = signs.groupBy { it.id }.filterValues { it.size > 1 }.keys
        if (dup.isNotEmpty()) throw ContentFormatException("duplicate sign ids: ${dup.map { it.value }}")
        return signs
    }

    fun parseChart(text: String): HangulChart = runCatching {
        val dto = json.decodeFromString<ChartDto>(text)
        HangulChart(
            consonants = dto.consonants.map { it.toDomain() },
            vowels = dto.vowels.map { it.toDomain() },
            finals = dto.finals.map { FinalRow(it.jamo, it.members, it.say, it.example) },
        )
    }.getOrElse { throw ContentFormatException("hangul_chart.json is not valid", it) }

    fun parseLanguages(text: String): List<Lang> = runCatching {
        json.decodeFromString<List<String>>(text).map(Lang::of)
    }.getOrElse { throw ContentFormatException("locales.json is not valid", it) }
        .also { if (Lang.EN !in it) throw ContentFormatException("English (fallback language) must be supported") }

    /** v1.3: every course sign must exist in signs.json, so a typo never ships as an empty card. */
    fun parseCourses(text: String, signs: List<Sign>): List<Course> {
        val known = signs.map { it.id }.toSet()
        val dtos = runCatching { json.decodeFromString<List<CourseDto>>(text) }
            .getOrElse { throw ContentFormatException("courses.json is not valid", it) }
        return dtos.map { dto ->
            val ids = dto.signs.map(::SignId)
            val missing = ids.filterNot { it in known }
            if (missing.isNotEmpty()) throw ContentFormatException("course '${dto.id}': unknown signs ${missing.map { it.value }}")
            runCatching {
                val pin = dto.pin?.let {
                    require(it.size == 2) { "pin must be [lat, lon]" }
                    com.signswipe.core.domain.model.GeoPoint(it[0], it[1])
                }
                Course(
                    dto.id, dto.region, ids, dto.l10n.entries.associate { (k, v) -> Lang.of(k) to CourseText(v.title, v.description, v.place) },
                    dto.rank, dto.visitShare, CourseKind.fromKey(dto.kind), dto.icon ?: "📍", pin,
                )
            }.getOrElse { throw ContentFormatException("course '${dto.id}': ${it.message}", it) }
        }
    }

    /** v1.9 FR-170: every focus sign and course must exist, so a typo never silently drops a recommendation. */
    fun parseAgeProfiles(text: String, signs: List<Sign>, courses: List<Course>): Map<AgeGroup, AgeProfile> {
        val knownSigns = signs.map { it.id }.toSet()
        val knownCourses = courses.map { it.id }.toSet()
        val dtos = runCatching { json.decodeFromString<List<AgeProfileDto>>(text) }
            .getOrElse { throw ContentFormatException("age_profiles.json is not valid", it) }
        return dtos.associate { dto ->
            val group = AgeGroup.fromKey(dto.group)
            if (group == AgeGroup.UNSET) throw ContentFormatException("age profile '${dto.group}': unknown age range")
            val focus = dto.focus.map(::SignId)
            val badSigns = focus.filterNot { it in knownSigns }
            val badCourses = dto.courses.filterNot { it in knownCourses }
            if (badSigns.isNotEmpty() || badCourses.isNotEmpty()) {
                throw ContentFormatException("age profile '${dto.group}': unknown signs ${badSigns.map { it.value }} / courses $badCourses")
            }
            group to runCatching { AgeProfile(group, focus, dto.courses, dto.sessionSize, dto.rate) }
                .getOrElse { throw ContentFormatException("age profile '${dto.group}': ${it.message}", it) }
        }
    }

    /** v1.15 FR-201: {"spring": ["s124", …], …}; keys starting with "_" are comments. Unknown seasons or signs are rejected. */
    fun parseSeasons(text: String, signs: List<Sign>): Map<com.signswipe.core.domain.model.Season, List<SignId>> {
        val known = signs.map { it.id }.toSet()
        val obj = runCatching { json.parseToJsonElement(text) as kotlinx.serialization.json.JsonObject }
            .getOrElse { throw ContentFormatException("seasons.json is not valid", it) }
        return obj.filterKeys { !it.startsWith("_") }.map { (k, v) ->
            val season = com.signswipe.core.domain.model.Season.fromKey(k) ?: throw ContentFormatException("seasons.json: unknown season '$k'")
            val ids = (v as kotlinx.serialization.json.JsonArray).map { SignId((it as kotlinx.serialization.json.JsonPrimitive).content) }
            val bad = ids.filterNot { it in known }
            if (bad.isNotEmpty()) throw ContentFormatException("seasons.json '$k': unknown signs ${bad.map { it.value }}")
            season to ids
        }.toMap()
    }

    private fun SignDto.toDomain(): Sign {
        require(targetBox.size == 4) { "target_box needs 4 numbers" }
        return Sign(
            id = SignId(id),
            hangul = text,
            romanization = romanization,
            pronunciation = pronunciation,
            category = Category.fromKey(category),
            difficulty = difficulty,
            isLoanword = isLoanword,
            image = image,
            targetBox = Box(targetBox[0], targetBox[1], targetBox[2], targetBox[3]),
            l10n = l10n.entries.associate { (k, v) -> Lang.of(k) to SignText(v.reading, v.meaning, v.description, v.tip, v.full) },
            credit = ImageCredit(imageCredit.title, imageCredit.author, imageCredit.license, imageCredit.licenseUrl, imageCredit.sourceUrl, imageCredit.modified),
            fullSign = full?.takeIf { it.isNotBlank() },
        )
    }

    private fun JamoDto.toDomain() = JamoCell(jamo, say, reading.entries.associate { (k, v) -> Lang.of(k) to v })
}

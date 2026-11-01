package com.signswipe.app.adapter.content

import android.content.res.AssetManager
import com.signswipe.core.domain.model.Course
import com.signswipe.core.domain.model.HangulChart
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Sign
import com.signswipe.core.port.ContentRepository

/** Reads bundled content from assets/content (copied by the copyContent Gradle task). Parsed once, then cached. */
class AssetContentRepository(private val assets: AssetManager) : ContentRepository {
    private val signs by lazy { ContentMapper.parseSigns(read("content/signs.json")) }
    private val chart by lazy { ContentMapper.parseChart(read("content/hangul_chart.json")) }
    private val languages by lazy { ContentMapper.parseLanguages(read("content/locales.json")) }
    private val courses by lazy { ContentMapper.parseCourses(read("content/courses.json"), signs) }
    private val seasons by lazy { runCatching { read("content/seasons.json") }.getOrNull()?.let { ContentMapper.parseSeasons(it, signs) }.orEmpty() }
    private val ages by lazy { ContentMapper.parseAgeProfiles(read("content/age_profiles.json"), signs, courses) }

    override fun signs(): List<Sign> = signs
    override fun chart(): HangulChart = chart
    override fun languages(): List<Lang> = languages
    override fun courses(): List<Course> = courses
    override fun seasonalPicks() = seasons
    override fun ageProfiles(): Map<com.signswipe.core.domain.model.AgeGroup, com.signswipe.core.domain.model.AgeProfile> = ages

    private fun read(path: String) = assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
}

package com.signswipe.core.fakes

import com.signswipe.core.domain.model.HangulChart
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Sign
import com.signswipe.core.port.ContentRepository

class FakeContentRepository(
    private val signs: List<Sign> = TestSigns.many(20),
    private val chart: HangulChart = HangulChart(emptyList(), emptyList(), emptyList()),
    private val languages: List<Lang> = listOf(Lang.EN, Lang.JA),
    private val courses: List<com.signswipe.core.domain.model.Course> = emptyList(),
    var ages: Map<com.signswipe.core.domain.model.AgeGroup, com.signswipe.core.domain.model.AgeProfile> = emptyMap(),
    var seasons: Map<com.signswipe.core.domain.model.Season, List<com.signswipe.core.domain.model.SignId>> = emptyMap(),
) : ContentRepository {
    override fun seasonalPicks() = seasons
    override fun signs() = signs
    override fun chart() = chart
    override fun languages() = languages
    override fun courses() = courses
    override fun ageProfiles() = ages
}

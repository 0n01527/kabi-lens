package com.signswipe.core.application

import com.signswipe.core.domain.model.AgeGroup
import com.signswipe.core.domain.model.AgeProfile
import com.signswipe.core.domain.model.Course
import com.signswipe.core.domain.model.CourseText
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Settings
import com.signswipe.core.fakes.FakeContentRepository
import com.signswipe.core.fakes.InMemorySettingsRepository
import com.signswipe.core.fakes.TestSigns
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AgeRecommendationTest {
    private val signs = TestSigns.many(4)
    private fun course(id: String) = Course(id, id, listOf(signs[0].id), mapOf(Lang.EN to CourseText(id, "")))

    @Test fun `FR-172 recommended courses follow the profile order and skip unknown ids`() = runTest {
        val content = FakeContentRepository(signs, courses = listOf(course("seoul"), course("busan"), course("hongdae")))
        content.ages = mapOf(AgeGroup.TWENTIES to AgeProfile(AgeGroup.TWENTIES, emptyList(), listOf("hongdae", "gone", "seoul")))
        val repo = InMemorySettingsRepository()
        val settings = SettingsSource(repo) { Lang.EN }
        val get = GetAgeRecommendation(content, settings)
        assertNull(get()) // not set: nothing changes on the home screen
        repo.value = Settings(lang = Lang.EN, ageGroup = AgeGroup.TWENTIES)
        val r = get()!!
        assertEquals(AgeGroup.TWENTIES, r.group)
        assertEquals(listOf("hongdae", "seoul"), r.courses.map { it.id })
        repo.value = Settings(lang = Lang.EN, ageGroup = AgeGroup.SENIOR) // a range without a profile
        assertNull(get())
    }
}

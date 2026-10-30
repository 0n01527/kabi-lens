package com.signswipe.core.domain

import com.signswipe.core.domain.model.AgeGroup
import com.signswipe.core.domain.model.AgeProfile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AgeTest {
    @Test fun `FR-170 age ranges are keys, unknown keys mean not set`() {
        assertEquals(AgeGroup.SENIOR, AgeGroup.fromKey("50plus"))
        assertEquals(AgeGroup.UNSET, AgeGroup.fromKey("1990-05-01"))
        assertEquals(AgeGroup.UNSET, AgeGroup.fromKey(null))
    }

    @Test fun `FR-170 a profile only suggests allowed session sizes and speeds`() {
        assertFailsWith<IllegalArgumentException> { AgeProfile(AgeGroup.TEENS, emptyList(), emptyList(), sessionSize = 7) }
        assertFailsWith<IllegalArgumentException> { AgeProfile(AgeGroup.TEENS, emptyList(), emptyList(), rate = 2f) }
        assertFailsWith<IllegalArgumentException> { AgeProfile(AgeGroup.UNSET, emptyList(), emptyList()) }
    }
}

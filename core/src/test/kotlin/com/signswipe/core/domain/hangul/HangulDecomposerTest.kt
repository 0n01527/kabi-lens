package com.signswipe.core.domain.hangul

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HangulDecomposerTest {
    @Test fun `TC-H01 initial, medial and final`() = assertEquals(listOf("ㅇ", "ㅑ", "ㄱ"), HangulDecomposer.decompose("약"))

    @Test fun `TC-H02 no final consonant`() = assertEquals(listOf("ㅋ", "ㅏ"), HangulDecomposer.decompose("카"))

    @Test fun `TC-H03 double final stays one block`() = assertEquals(listOf("ㄷ", "ㅏ", "ㄺ"), HangulDecomposer.decompose("닭"))

    @Test fun `TC-H04 not a syllable`() {
        assertNull(HangulDecomposer.decompose("A"))
        assertNull(HangulDecomposer.decompose("ㄱ"))
        assertNull(HangulDecomposer.decompose(" "))
        assertNull(HangulDecomposer.decompose(""))
        assertNull(HangulDecomposer.decompose("가나")) // one syllable only
    }

    @Test fun `TC-H05 range bounds`() {
        assertEquals(listOf("ㄱ", "ㅏ"), HangulDecomposer.decompose("가"))
        assertEquals(listOf("ㅎ", "ㅣ", "ㅎ"), HangulDecomposer.decompose("힣"))
        assertNull(HangulDecomposer.decompose("꯿"))
        assertNull(HangulDecomposer.decompose("힤"))
    }

    @Test fun `double initials and compound vowels`() {
        assertEquals(listOf("ㅃ", "ㅘ", "ㅆ"), HangulDecomposer.decompose("뽰"))
        assertEquals(listOf("ㅇ", "ㅢ"), HangulDecomposer.decompose("의"))
    }

    @Test fun `blocks keep every visible character and drop spaces`() {
        assertEquals(listOf("편", "의", "점"), HangulDecomposer.blocks("편의점"))
        assertEquals(listOf("화", "장", "실", "/", "W", "C"), HangulDecomposer.blocks("화장 실/WC"))
        assertEquals(emptyList(), HangulDecomposer.blocks("  "))
    }
}

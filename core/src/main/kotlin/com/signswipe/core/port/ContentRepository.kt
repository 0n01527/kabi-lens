package com.signswipe.core.port

import com.signswipe.core.domain.model.Course
import com.signswipe.core.domain.model.HangulChart
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Sign

/** Read-only bundled content (signs, Hangul chart, supported languages). DESIGN §2.4. */
interface ContentRepository {
    fun signs(): List<Sign>
    fun chart(): HangulChart
    fun languages(): List<Lang>

    /** v1.3 regional courses; adapters without course data return none. */
    fun courses(): List<Course> = emptyList()
}

/** Thrown by content adapters when bundled data is malformed. */
class ContentFormatException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

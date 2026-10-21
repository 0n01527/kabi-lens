package com.signswipe.app.ui.common

import android.text.format.DateFormat
import com.signswipe.core.domain.model.Lang
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** LR-07: short month + day in the app language ("Oct 24", "10月24日"). */
fun formatMonthDay(date: LocalDate, lang: Lang): String {
    val locale = Locale.forLanguageTag(lang.code)
    val pattern = DateFormat.getBestDateTimePattern(locale, "MMMd")
    return date.format(DateTimeFormatter.ofPattern(pattern, locale))
}

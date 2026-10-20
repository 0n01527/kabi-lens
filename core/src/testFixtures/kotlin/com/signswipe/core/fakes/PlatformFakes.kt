package com.signswipe.core.fakes

import com.signswipe.core.domain.model.Lang
import com.signswipe.core.port.AppLocale
import com.signswipe.core.port.ReminderScheduler
import java.time.LocalTime

class FakeReminderScheduler : ReminderScheduler {
    val scheduled = mutableListOf<LocalTime>()
    var cancels = 0
    override fun schedule(at: LocalTime) { scheduled += at }
    override fun cancel() { cancels++ }
}

class FakeAppLocale(var lang: Lang? = null, var device: List<String> = listOf("en-US")) : AppLocale {
    val applied = mutableListOf<Lang>()
    override fun current() = lang
    override fun apply(lang: Lang) { applied += lang; this.lang = lang }
    override fun deviceLanguageTags() = device
}

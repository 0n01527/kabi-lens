package com.signswipe.app.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import com.signswipe.core.domain.model.Lang
import java.util.Locale

/**
 * Language the UI is currently rendered in (the applied per-app locale). Used to pick sign content (LR-04).
 * v1.12: reads the whole tag, not just the language — "zh-TW"/"zh-HK" must give Traditional, not Simplified.
 */
@Composable
fun currentLang(): Lang = langOf(LocalConfiguration.current.locales[0])

fun langOf(locale: Locale?): Lang = Lang.of(locale?.toLanguageTag() ?: "en")

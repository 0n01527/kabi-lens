package com.signswipe.app.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import com.signswipe.core.domain.model.Lang

/** Language the UI is currently rendered in (the applied per-app locale). Used to pick sign content (LR-04). */
@Composable
fun currentLang(): Lang = Lang.of(LocalConfiguration.current.locales[0]?.language ?: "en")

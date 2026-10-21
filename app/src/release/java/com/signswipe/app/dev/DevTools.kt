package com.signswipe.app.dev

import androidx.compose.runtime.Composable

/** Release builds have no developer menu (FR-124). */
object DevTools {
    const val ENABLED = false

    @Suppress("UNUSED_PARAMETER")
    @Composable
    fun Menu(onClose: () -> Unit, onSampleLoaded: () -> Unit) = Unit
}

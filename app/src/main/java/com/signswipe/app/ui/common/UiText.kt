package com.signswipe.app.ui.common

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource

/**
 * Text produced by ViewModels without touching Android resources (keeps ViewModels JVM-testable, LR-03).
 * Resolved to a localized string only in Compose.
 */
sealed interface UiText {
    data class Res(@StringRes val id: Int, val args: List<Any> = emptyList()) : UiText
    data class Plural(@PluralsRes val id: Int, val count: Int, val args: List<Any> = listOf(count)) : UiText
    data class Raw(val text: String) : UiText

    companion object {
        fun res(@StringRes id: Int, vararg args: Any): UiText = Res(id, args.toList())
    }
}

/** For effects handled outside composition (e.g. a toast from a Flow). */
fun UiText.asString(res: android.content.res.Resources): String = when (this) {
    is UiText.Res -> res.getString(id, *args.toTypedArray())
    is UiText.Plural -> res.getQuantityString(id, count, *args.toTypedArray())
    is UiText.Raw -> text
}

@Composable
fun UiText.resolve(): String = when (this) {
    is UiText.Res -> stringResource(id, *args.toTypedArray())
    is UiText.Plural -> pluralStringResource(id, count, *args.toTypedArray())
    is UiText.Raw -> text
}

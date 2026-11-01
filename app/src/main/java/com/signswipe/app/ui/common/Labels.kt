package com.signswipe.app.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.signswipe.app.R
import com.signswipe.core.domain.model.Category

fun categoryLabelRes(c: Category): Int = when (c) {
    Category.FOOD -> R.string.category_food
    Category.TRANSPORT -> R.string.category_transport
    Category.SHOPPING -> R.string.category_shopping
    Category.HEALTH -> R.string.category_health
    Category.SERVICE -> R.string.category_service
    Category.PUBLIC -> R.string.category_public
    Category.SIGHTS -> R.string.category_sights
    Category.BRANDS -> R.string.category_brands
    Category.LOCAL -> R.string.category_local
}

@Composable
fun categoryLabel(c: Category): String = stringResource(categoryLabelRes(c))

/** v1.7 English-first UI: a voice actor's Korean name is shown in the reader's script (Hangul only in what is being taught). */
@androidx.compose.runtime.Composable
fun speakerLabel(name: String?): String? = when (name) {
    "필재" -> if (currentLang() == com.signswipe.core.domain.model.Lang.JA) "ピルジェ" else "Piljae"
    else -> name
}

/** v1.9 FR-170: label of an age range ("Prefer not to say" when not set). */
@androidx.compose.runtime.Composable
fun ageLabel(g: com.signswipe.core.domain.model.AgeGroup): String = androidx.compose.ui.res.stringResource(
    when (g) {
        com.signswipe.core.domain.model.AgeGroup.UNSET -> com.signswipe.app.R.string.age_none
        com.signswipe.core.domain.model.AgeGroup.TEENS -> com.signswipe.app.R.string.age_10s
        com.signswipe.core.domain.model.AgeGroup.TWENTIES -> com.signswipe.app.R.string.age_20s
        com.signswipe.core.domain.model.AgeGroup.MIDDLE -> com.signswipe.app.R.string.age_30s40s
        com.signswipe.core.domain.model.AgeGroup.SENIOR -> com.signswipe.app.R.string.age_50plus
    },
)

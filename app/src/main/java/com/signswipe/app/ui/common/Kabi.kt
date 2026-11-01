package com.signswipe.app.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.signswipe.app.R

/**
 * v1.13: Kabi (까비, "까치 버디"), the magpie mascot holding a sign.
 * DEFAULT — home, onboarding, empty screens · READING — loading / reading a photo ·
 * HAPPY — a right answer, a finished session, a sign found · CONFUSED — an error or a photo it couldn't read.
 */
enum class KabiMood(val tag: String) { DEFAULT("default"), READING("reading"), HAPPY("happy"), CONFUSED("confused") }

fun KabiMood.drawable(): Int = when (this) {
    KabiMood.DEFAULT -> R.drawable.kkabi_default
    KabiMood.READING -> R.drawable.kkabi_reading
    KabiMood.HAPPY -> R.drawable.kkabi_happy
    KabiMood.CONFUSED -> R.drawable.kkabi_confused
}

/** Decorative by default (the screen text says what happens); [describe] = true reads "Kabi, your magpie buddy". */
@Composable
fun Kabi(mood: KabiMood, modifier: Modifier = Modifier, size: Dp = 96.dp, describe: Boolean = false) {
    val name = stringResource(R.string.kabi_name)
    val season = LocalSeason.current
    Box(
        modifier
            .size(size)
            .testTag("kabi:${mood.tag}")
            .then(if (describe) Modifier.semantics { contentDescription = name } else Modifier),
    ) {
        Image(painterResource(mood.drawable()), contentDescription = null, modifier = Modifier.fillMaxSize())
        // v1.15 FR-201: the seasonal outfit (blossoms, straw hat, scarf, beanie) sits on the same canvas as every mood.
        if (season != null) {
            Image(
                painterResource(season.kabiOverlay()),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().testTag("kabi:season:${season.key}"),
            )
        }
    }
}

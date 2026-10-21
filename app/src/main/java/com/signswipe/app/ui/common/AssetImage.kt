package com.signswipe.app.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.theme.Palette

/** Bundled photo (assets/signs/…), decoded at display size; grey until loaded. */
@Composable
fun AssetImage(path: String, contentDescription: String?, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop) {
    val loader = LocalAppContainer.current.images
    BoxWithConstraints(modifier) {
        val px = with(LocalDensity.current) { maxWidth.roundToPx() }.coerceAtLeast(64)
        val bitmap: ImageBitmap? by produceState(loader.cached(path, px), path, px) { value = loader.load(path, px) }
        val b = bitmap
        if (b != null) {
            Image(b, contentDescription, Modifier.fillMaxSize(), contentScale = contentScale)
        } else {
            Box(Modifier.fillMaxSize().background(Palette.line))
        }
    }
}

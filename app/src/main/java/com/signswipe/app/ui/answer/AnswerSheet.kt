package com.signswipe.app.ui.answer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.signswipe.app.R
import com.signswipe.app.ui.common.AssetImage
import com.signswipe.app.ui.components.PopButton
import com.signswipe.app.ui.components.PopStyle
import com.signswipe.app.ui.theme.Palette
import com.signswipe.core.domain.model.Sign
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Drag distance that closes the sheet (FR-42). */
val SHEET_DISMISS_DP = 100.dp

/**
 * SCR-22 answer sheet (FR-40~42): scrim, photo strip, sheet with handle/head/body/"Got it".
 * Closes by the button, the scrim, a 100dp downward drag or system back — all go through [onClose] once.
 */
@Composable
fun AnswerSheet(
    sign: Sign,
    saved: Boolean,
    showReading: Boolean,
    onClose: () -> Unit,
    onToggleSave: () -> Unit,
    onOpenPhoto: () -> Unit,
    speak: @Composable () -> Unit = {},
    voices: @Composable () -> Unit = {},
) {
    val close by rememberUpdatedState(onClose)
    var closing by remember(sign.id) { mutableStateOf(false) }
    val done = { if (!closing) { closing = true; close() } }
    BackHandler { done() }

    val density = LocalDensity.current
    val dismissPx = with(density) { SHEET_DISMISS_DP.toPx() }
    val scope = rememberCoroutineScope()
    // Drag offset is plain state updated synchronously (a pending snapTo would make deltas read a stale value).
    var drag by remember(sign.id) { mutableFloatStateOf(0f) }
    val enter = remember(sign.id) { Animatable(1f) } // fraction of own height still below the screen
    LaunchedEffect(sign.id) { enter.animateTo(0f, tween(260)) }

    fun release() {
        scope.launch {
            if (drag > dismissPx) {
                animate(drag, drag + 2_000f, animationSpec = tween(180)) { v, _ -> drag = v }
                done()
            } else {
                animate(drag, 0f, animationSpec = tween(200)) { v, _ -> drag = v }
            }
        }
    }
    val pull = remember(sign.id) {
        // Pulling down while the body is scrolled to the top drags the sheet (HTML: only when scrollTop == 0).
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (drag > 0f && available.y < 0f) {
                    val used = maxOf(available.y, -drag)
                    drag += used
                    return Offset(0f, used)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f && source == NestedScrollSource.UserInput) {
                    drag += available.y
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (drag > 0f) {
                    release()
                    return available
                }
                return Velocity.Zero
            }
        }
    }
    val dragState = rememberDraggableState { d -> drag = (drag + d).coerceAtLeast(0f) }

    Box(Modifier.fillMaxSize().testTag("sheet:root")) {
        // Scrim: tap = next card.
        Box(
            Modifier
                .fillMaxSize()
                .background(Palette.scrim)
                .testTag("sheet:scrim")
                .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = stringResource(R.string.sheet_gotIt)) { done() },
        )
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // Photo strip above the sheet: tap = full photo.
            AssetImage(
                sign.image,
                stringResource(R.string.photo_open),
                Modifier
                    .statusBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, top = 76.dp)
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .testTag("sheet:photo")
                    .clickable(role = Role.Button, onClick = onOpenPhoto),
            )
            val maxH = maxHeight * 0.78f
            val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            val enterPx = with(density) { maxH.toPx() }
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .heightIn(max = maxH)
                    .offset { IntOffset(0, (drag + enter.value * enterPx).roundToInt()) }
                    .testTag("sheet")
                    // No clip layer here: a clipping layer that starts off-screen broke hit testing of the body
                    // (taps fell through to the photo/scrim). Rounded top = shaped backgrounds + an outline drawn on top.
                    .background(Palette.surface, shape)
                    .drawWithContent {
                        drawContent()
                        val w = 3.dp.toPx()
                        val o = shape.createOutline(androidx.compose.ui.geometry.Size(size.width - w, size.height), layoutDirection, this)
                        translate(w / 2, w / 2) { drawOutline(o, Palette.outline, style = androidx.compose.ui.graphics.drawscope.Stroke(w)) }
                    },
            ) {
                val title = stringResource(R.string.sheet_title)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Palette.unknownSoft, shape)
                        .draggable(dragState, Orientation.Vertical, onDragStopped = { release() })
                        .testTag("sheet:head")
                        .semantics { paneTitle = title }
                        .padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
                ) {
                    Box(Modifier.padding(top = 8.dp, bottom = 6.dp).align(Alignment.CenterHorizontally).width(36.dp).height(5.dp).background(Palette.unknown.copy(alpha = 0.4f), RoundedCornerShape(3.dp)))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.School, null, tint = Palette.unknownDark, modifier = Modifier.size(26.dp))
                        Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.unknownDark)
                    }
                }
                Column(
                    Modifier
                        .weight(1f, fill = false)
                        .nestedScroll(pull)
                        .verticalScroll(rememberScrollState())
                        .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 20.dp),
                ) {
                    AnswerBody(sign, showReading, saved = saved, onToggleSave = onToggleSave, speak = speak, voices = voices)
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(Palette.unknownSoft)
                        .draggable(dragState, Orientation.Vertical, onDragStopped = { release() })
                        .navigationBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 22.dp),
                ) {
                    PopButton(stringResource(R.string.sheet_gotIt), { done() }, style = PopStyle.CoralOutline, modifier = Modifier.testTag("btn:gotIt"))
                }
            }
        }
    }
}

/** SCR-23 / FR-64: whole photo on black, close button and credit; a tap anywhere closes. */
@Composable
fun FullPhoto(sign: Sign, onClose: () -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(androidx.compose.ui.graphics.Color.Black)
                .testTag("photo:full")
                .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = stringResource(R.string.common_close), onClick = onClose),
        ) {
            AssetImage(sign.image, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
            com.signswipe.app.ui.components.PopIconButton(
                Icons.Rounded.Close, stringResource(R.string.common_close), onClose,
                // v1.2: close sits top-left like every back button.
                Modifier.align(Alignment.TopStart).statusBarsPadding().padding(top = 18.dp, start = 10.dp),
            )
            Text(
                "📷 ${sign.credit.author} · ${sign.credit.license}",
                style = MaterialTheme.typography.bodySmall,
                color = androidx.compose.ui.graphics.Color(0xFFCCCCCC),
                modifier = Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = 16.dp)
                    .semantics { contentDescription = "${sign.credit.author}, ${sign.credit.license}" },
            )
        }
    }
}

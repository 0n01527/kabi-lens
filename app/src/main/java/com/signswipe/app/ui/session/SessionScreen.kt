package com.signswipe.app.ui.session

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.signswipe.app.R
import com.signswipe.app.ui.components.PopIconButton
import com.signswipe.app.ui.theme.Dimens
import com.signswipe.app.ui.theme.Palette
import com.signswipe.app.ui.theme.popShadow
import com.signswipe.core.domain.model.Answer
import com.signswipe.core.domain.swipe.DeckStack

/** Scales for the action buttons while dragging (FR-25); 1 when idle. */
data class ButtonScale(val no: Float = 1f, val yes: Float = 1f)

/** SCR-20 layout (FR-20~28). [deck] draws the cards so gestures/animations can live in one place (Phase 16). */
@Composable
fun SessionScreen(
    state: SessionUiState,
    onAction: (SessionAction) -> Unit,
    onClose: () -> Unit,
    buttonScale: ButtonScale = ButtonScale(),
    deck: @Composable BoxScope.() -> Unit = { StaticDeck(state, onAction) },
) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().testTag("screen:session")) {
        SessionTopBar(state, onClose, onToggleSound = { onAction(SessionAction.ToggleSound) })
        // v1.2: the deck keeps the photo's 3:4 shape and sits centred, so the whole photo is visible.
        Box(Modifier.weight(1f).fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 40.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.aspectRatio(3f / 4f, matchHeightConstraintsFirst = true).testTag("deck"), content = deck)
        }
        Box(Modifier.fillMaxWidth().heightIn(min = 28.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            if (state.hintsLeft > 0) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.TouchApp, null, tint = Palette.textSub, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.session_hint), style = MaterialTheme.typography.bodySmall, color = Palette.textSub, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
        ActionButtons(state.canUndo, buttonScale, onAction, Modifier.padding(top = 12.dp, bottom = 28.dp))
    }
}

@Composable
private fun SessionTopBar(state: SessionUiState, onClose: () -> Unit, onToggleSound: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        PopIconButton(Icons.Rounded.Close, stringResource(R.string.common_close), onClose, visual = 34.dp)
        Box(
            Modifier
                .weight(1f)
                .height(12.dp)
                .background(Palette.line, RoundedCornerShape(6.dp))
                .border(1.dp, Palette.outline.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                .padding(2.dp)
                .testTag("progress:${(state.progress * 100).toInt()}"),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(state.progress)
                    .background(Brush.horizontalGradient(listOf(Color(0xFF34D399), Color(0xFF2DD4BF), Color(0xFF22D3EE))), RoundedCornerShape(4.dp)),
            )
        }
        PopIconButton(
            if (state.settings.sound) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
            stringResource(R.string.session_sound),
            onToggleSound,
            visual = 34.dp,
        )
        if (state.combo >= 2) Text("⚡${state.combo}", style = MaterialTheme.typography.titleSmall, color = Palette.amberDeep)
    }
}

/** Cards behind the top one (FR-21), drawn from the back. [progress] pulls them forward while dragging. */
@Composable
fun BehindCards(state: SessionUiState, progress: Float = 0f) {
    state.behind.asReversed().forEachIndexed { i, card ->
        val level = state.behind.size - i
        val t = DeckStack.at(level, progress)
        Box(
            Modifier
                .fillMaxSize()
                .testTag("behind:$level")
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    translationY = t.translateYDp * density
                    scaleX = t.scale
                    scaleY = t.scale
                    rotationZ = t.rotationDeg
                }
                .popShadow(Dimens.popSm, Dimens.cardRadius)
                .border(1.dp, Palette.outline, CardShape),
        ) {
            CardFront(card.sign, card.kind, highlight = false)
            Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = t.veil), CardShape))
        }
    }
}

/** Phase 15 deck: static stack, tap to flip. Replaced by the gesture deck in Phase 16. */
@Composable
fun BoxScope.StaticDeck(state: SessionUiState, onAction: (SessionAction) -> Unit) {
    BehindCards(state)
    Box(
        Modifier
            .fillMaxSize()
            // v1.8: the swipe card is the one surface with a (soft) shadow — REDESIGN_V2 §2.1
            .shadow(10.dp, CardShape, clip = false, ambientColor = androidx.compose.ui.graphics.Color(0x14111111), spotColor = androidx.compose.ui.graphics.Color(0x1F111111))
            .border(1.dp, Palette.outline, CardShape)
            .clickable { onAction(SessionAction.Flip) },
    ) {
        if (state.flipped) CardBack(state.top.sign, state.settings.showReading) else CardFront(state.top.sign, state.top.kind, state.settings.highlight)
    }
}

@Composable
fun ActionButtons(canUndo: Boolean, scale: ButtonScale, onAction: (SessionAction) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        RoundAction(
            Icons.Rounded.Close, stringResource(R.string.session_notYet), 62.dp, Palette.fill, Palette.unknownDark, Color.Transparent, Color.Transparent, Palette.unknownDark,
            scale.no, enabled = true, tag = "btn:no",
        ) { onAction(SessionAction.Swiped(Answer.UNKNOWN)) }
        RoundAction(
            Icons.AutoMirrored.Rounded.Undo, stringResource(R.string.session_undo), 48.dp, Palette.surface, Palette.textSub, Palette.outline, Color.Transparent, Palette.textSub,
            1f, enabled = canUndo, tag = "btn:undo", shadow = Dimens.popSm,
        ) { onAction(SessionAction.Undo) }
        RoundAction(
            Icons.Rounded.Check, stringResource(R.string.session_canRead), 62.dp, Palette.brand, Palette.onBrand, Color.Transparent, Color.Transparent, Palette.brandDark,
            scale.yes, enabled = true, tag = "btn:yes",
        ) { onAction(SessionAction.Swiped(Answer.KNOWN)) }
    }
}

@Composable
private fun RoundAction(
    icon: ImageVector, label: String, size: Dp, fill: Color, tint: Color, border: Color, shadowColor: Color, labelColor: Color,
    scale: Float, enabled: Boolean, tag: String, shadow: Dp = Dimens.popMd, onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val sink = if (pressed && enabled) shadow else 0.dp
    Column(
        Modifier
            .alpha(if (enabled) 1f else 0.35f)
            .semantics(mergeDescendants = true) { contentDescription = label }
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .offset(y = sink)
                .size(size)
                .popShadow(shadow - sink, size / 2, shadowColor)
                .background(fill, CircleShape)
                .border(1.dp, border, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.5f)) }
        Text(label, style = MaterialTheme.typography.labelMedium, color = labelColor)
    }
}

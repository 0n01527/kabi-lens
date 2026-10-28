package com.signswipe.app.ui.audio

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.signswipe.app.R
import com.signswipe.app.ui.session.rememberReducedMotion
import com.signswipe.app.ui.components.DialogButton
import com.signswipe.app.ui.components.PopDialog
import com.signswipe.app.ui.components.PopStyle
import com.signswipe.app.ui.theme.Dimens
import com.signswipe.app.ui.theme.Palette
import com.signswipe.app.ui.theme.popShadow
import com.signswipe.core.domain.model.Voice

/** `.speak` (64dp, small 52dp): cyan tile with a speaker; pulses while playing (FR-102). */
@Composable
fun SpeakButton(playing: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, small: Boolean = false) {
    val size: Dp = if (small) 52.dp else 64.dp
    val radius: Dp = if (small) 16.dp else 20.dp
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val sink = if (pressed) Dimens.popSm else 0.dp
    val pulse = if (playing && !rememberReducedMotion()) {
        val t = rememberInfiniteTransition(label = "pulse")
        t.animateFloat(1f, 1.18f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "pulse").value
    } else {
        1f
    }
    val label = stringResource(R.string.answer_listen)
    Box(
        modifier
            .size(size + Dimens.popSm)
            .testTag("btn:speak")
            .semantics { contentDescription = label; if (playing) stateDescription = "▶" }
            .clickable(source, indication = null, role = Role.Button, onClick = onClick),
    ) {
        Box(
            Modifier
                .size(size)
                .offset(y = sink)
                .popShadow(Dimens.popSm - sink, radius)
                .background(Palette.brand, RoundedCornerShape(radius))
                .border(Dimens.border, Palette.outline, RoundedCornerShape(radius)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = Palette.ink, modifier = Modifier.size(if (small) 26.dp else 32.dp).scale(pulse))
        }
    }
}

/** `.vswitch` (FR-101): three radio buttons; a voice without clips is dashed, faded and disabled. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceSwitch(options: List<VoiceOption>, selected: Voice, onPick: (Voice) -> Unit, modifier: Modifier = Modifier, center: Boolean = true) {
    val groupLabel = stringResource(R.string.voice_label)
    // v1.2: always one row of equal-width buttons (the 3:4 card is narrower, and wrapping "Phone" onto a
    // second line looked broken). Long sub-labels shrink to fit instead of wrapping.
    Row(
        modifier.widthIn(max = 300.dp).selectableGroup().semantics { contentDescription = groupLabel },
        horizontalArrangement = Arrangement.spacedBy(6.dp, if (center) Alignment.CenterHorizontally else Alignment.Start),
    ) {
        options.forEach { o ->
            val on = o.voice == selected
            val shape = RoundedCornerShape(12.dp)
            val name = stringResource(
                when (o.voice) {
                    Voice.TYPECAST -> R.string.voice_typecast
                    Voice.GEMINI -> R.string.voice_gemini
                    Voice.DEVICE -> R.string.voice_device
                },
            )
            val sub = when {
                !o.available -> stringResource(R.string.voice_notDownloaded)
                o.voice == Voice.DEVICE -> stringResource(R.string.voice_deviceSub)
                else -> com.signswipe.app.ui.common.speakerLabel(o.speaker).orEmpty()
            }
            Column(
                Modifier
                    .weight(1f)
                    .testTag("voice:${o.voice.key}")
                    .then(if (o.available) Modifier.popShadow(Dimens.popSm, 12.dp) else Modifier.alpha(0.45f))
                    .background(if (on) Palette.brand else Palette.surface, shape)
                    .then(
                        if (o.available) {
                            Modifier.border(2.dp, Palette.outline, shape)
                        } else {
                            Modifier.dashedBorder(shape)
                        },
                    )
                    .selectable(selected = on, enabled = o.available, role = Role.RadioButton) { onPick(o.voice) }
                    .defaultMinSize(minHeight = Dimens.minTouch) // 48dp touch target (NFR-04)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                com.signswipe.app.ui.common.AutoSizeText(name, style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.sp), color = Palette.ink)
                com.signswipe.app.ui.common.AutoSizeText(sub, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.sp, lineHeight = 12.sp), color = if (on) Palette.brandDark else Palette.textSub, minFontSize = 6.sp)
            }
        }
    }
}

private fun Modifier.dashedBorder(shape: RoundedCornerShape): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val stroke = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
    onDrawWithContent {
        drawContent()
        drawOutline(outline, Palette.outline, style = stroke)
    }
}

/** DLG-03 (FR-103): no Korean TTS voice on the phone. */
@Composable
fun TtsMissingDialog(onDismiss: () -> Unit, openSettings: (Context) -> Unit = ::openTtsSettings) {
    val context = androidx.compose.ui.platform.LocalContext.current
    PopDialog(
        title = stringResource(R.string.dlg_tts_title),
        body = stringResource(R.string.dlg_tts_body),
        onDismiss = onDismiss,
        buttons = listOf(
            DialogButton(stringResource(R.string.dlg_tts_open), PopStyle.Cyan) { onDismiss(); openSettings(context) },
            DialogButton(stringResource(R.string.dlg_tts_notNow), null, onDismiss),
        ),
    )
}

/** Install Korean voice data, or the TTS settings screen when that is not offered. */
fun openTtsSettings(context: Context) {
    val install = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(install)
    } catch (e: ActivityNotFoundException) {
        runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

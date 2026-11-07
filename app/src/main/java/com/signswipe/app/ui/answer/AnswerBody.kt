package com.signswipe.app.ui.answer

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.signswipe.app.R
import com.signswipe.app.ui.common.categoryLabel
import com.signswipe.app.ui.common.currentLang
import com.signswipe.app.ui.components.PopIconButton
import com.signswipe.app.ui.theme.Palette
import com.signswipe.core.domain.hangul.HangulDecomposer
import com.signswipe.core.domain.model.Lang
import com.signswipe.core.domain.model.Sign

/**
 * FR-41 answer body shared by the answer sheet (SCR-22) and the sign detail (SCR-31).
 * [saved] null hides ☆ (detail has it in the top bar). [speak] is the listen button, [voices] the voice switch.
 */
@OptIn(ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun AnswerBody(
    sign: Sign,
    showReading: Boolean,
    modifier: Modifier = Modifier,
    saved: Boolean? = null,
    onToggleSave: () -> Unit = {},
    speak: @Composable () -> Unit = {},
    voices: @Composable () -> Unit = {},
) {
    val lang = currentLang()
    val text = sign.text(lang)
    var picked by rememberSaveable(sign.id.value) { mutableStateOf<String?>(null) }
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                HangulDecomposer.blocks(sign.hangul).forEachIndexed { i, ch ->
                    Syllable(ch, picked == "$i:$ch") { picked = "$i:$ch" }
                }
            }
            speak()
            if (saved != null) {
                PopIconButton(
                    if (saved) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    stringResource(if (saved) R.string.answer_unsave else R.string.answer_save),
                    onToggleSave,
                    tint = if (saved) Palette.amber else Palette.ink,
                    modifier = Modifier.testTag("btn:star"),
                )
            }
        }
        val sub = listOfNotNull(text.reading.takeIf { showReading }, sign.pronunciation).filter { it.isNotBlank() }
        if (sub.isNotEmpty()) {
            Text(sub.joinToString(" · "), style = MaterialTheme.typography.titleMedium, color = Palette.textSub, modifier = Modifier.padding(top = 8.dp))
        }
        Box(Modifier.padding(top = 10.dp)) { voices() }
        if (text.meaning.isNotBlank()) Text(text.meaning, style = MaterialTheme.typography.headlineSmall.copy(fontSize = 22.sp, fontWeight = FontWeight.Black), modifier = Modifier.padding(top = 16.dp))
        if (text.description.isNotBlank()) Text(text.description, style = MaterialTheme.typography.bodyLarge, color = Palette.ink, modifier = Modifier.padding(top = 6.dp))
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val cat = categoryLabel(sign.category)
            Tag("${sign.category.emoji} $cat")
            val stars = "★".repeat(sign.difficulty) + "☆".repeat(3 - sign.difficulty)
            Tag(stars, stringResource(R.string.answer_difficulty, sign.difficulty))
        }
        // v1.17: the whole sign on the photo (화일약국) and how it breaks down, when it is longer than the word taught
        val full = sign.fullSign
        if (full != null && text.fullParts.isNotBlank()) {
            Column(Modifier.padding(top = 16.dp).fillMaxWidth().testTag("answer:full")) {
                Text(stringResource(R.string.answer_fullSign), style = MaterialTheme.typography.labelLarge, color = Palette.textSub)
                FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    HangulDecomposer.blocks(full).forEachIndexed { i, ch ->
                        if (HangulDecomposer.decompose(ch) == null) Text(ch, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.align(Alignment.CenterVertically))
                        else Syllable(ch, picked == "f$i:$ch", small = true, tag = "full") { picked = "f$i:$ch" }
                    }
                }
                Text(text.fullParts, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp), color = Palette.textBody, modifier = Modifier.padding(top = 6.dp))
            }
        }
        if (text.tip.isNotBlank()) {
            Row(
                Modifier
                    .padding(top = 16.dp)
                    .fillMaxWidth()
                    .background(Palette.bg2, RoundedCornerShape(16.dp))
                    .border(1.5.dp, Palette.line, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.Lightbulb, null, tint = Palette.amber, modifier = Modifier.size(22.dp))
                Text(text.tip, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp), color = Palette.textBody)
            }
        }
        // QA Q-13: with a long description the breakdown sat below the fold; bring it into view on every tap.
        val bring = remember { BringIntoViewRequester() }
        LaunchedEffect(picked) { if (picked != null) bring.bringIntoView() }
        JamoLine(picked?.substringAfter(':'), Modifier.bringIntoViewRequester(bring))
    }
}

@Composable
private fun Syllable(ch: String, on: Boolean, small: Boolean = false, tag: String = "syl", onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    // The block keeps a 48dp touch target (NFR-04) even with the lighter, smaller glyph.
    androidx.compose.foundation.layout.Box(
        Modifier
            .testTag("$tag:$ch")
            .semantics { selected = on }
            .clickable(role = Role.Button, onClick = onClick)
            .background(if (on) Palette.brandSoft else Palette.surface, shape)
            .border(1.dp, Palette.outline, shape)
            .defaultMinSize(minWidth = 48.dp, minHeight = if (small) 48.dp else 52.dp)
            .padding(horizontal = 6.dp),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        Text(ch, style = MaterialTheme.typography.displayLarge.copy(fontSize = if (small) 24.sp else 34.sp, lineHeight = if (small) 30.sp else 42.sp, fontWeight = FontWeight.Bold))
    }
}

/** "약 = ㅇ + ㅑ + ㄱ", or the hint until a block is tapped. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JamoLine(syllable: String?, modifier: Modifier = Modifier) {
    val jamo = syllable?.let(HangulDecomposer::decompose)
    val mod = modifier.padding(top = 14.dp).heightIn(min = 22.dp).testTag("jamo").semantics { liveRegion = LiveRegionMode.Polite }
    if (syllable == null || jamo == null) {
        Text(stringResource(R.string.answer_tapSyllable), style = MaterialTheme.typography.bodyMedium, color = Palette.textSub, modifier = mod)
        return
    }
    FlowRow(mod.semantics(mergeDescendants = true) { contentDescription = "$syllable = ${jamo.joinToString(" + ")}" }, verticalArrangement = Arrangement.Center) {
        Text("$syllable = ", style = MaterialTheme.typography.titleLarge, modifier = Modifier.align(Alignment.CenterVertically))
        jamo.forEachIndexed { i, j ->
            if (i > 0) Text(" + ", style = MaterialTheme.typography.titleMedium, color = Palette.textSub, modifier = Modifier.align(Alignment.CenterVertically))
            Text(
                j,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                color = Palette.brandDark,
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .background(Palette.jamoFill, RoundedCornerShape(10.dp))
                    .border(1.dp, Palette.outline, RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp),
            )
        }
    }
}

@Composable
private fun Tag(text: String, description: String? = null) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp),
        color = Palette.knownText,
        modifier = Modifier
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
            .background(Palette.tagFill, RoundedCornerShape(10.dp))
            .border(1.5.dp, Palette.tagLine, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

/** v1.5 FR-142: tappable syllable blocks + jamo line for any Korean text (e.g. a sign the camera read that is not bundled). */
@OptIn(ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun SyllableBreakdown(text: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    var picked by rememberSaveable(text) { mutableStateOf<String?>(null) }
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                HangulDecomposer.blocks(text).forEachIndexed { i, ch -> Syllable(ch, picked == "$i:$ch") { picked = "$i:$ch" } }
            }
            trailing()
        }
        // QA Q-13: with a long description the breakdown sat below the fold; bring it into view on every tap.
        val bring = remember { BringIntoViewRequester() }
        LaunchedEffect(picked) { if (picked != null) bring.bringIntoView() }
        JamoLine(picked?.substringAfter(':'), Modifier.bringIntoViewRequester(bring))
    }
}

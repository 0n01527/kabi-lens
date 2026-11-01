package com.signswipe.app.ui.help

import androidx.compose.ui.text.font.FontWeight

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.signswipe.app.R
import com.signswipe.app.ui.common.AssetImage
import com.signswipe.app.ui.common.currentLang
import com.signswipe.app.ui.components.BackBar
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.theme.Palette
import com.signswipe.core.domain.model.Sign
import com.signswipe.core.domain.model.Voice
import com.signswipe.core.port.VoiceCatalog

@Composable
fun CreditsRoute(onBack: () -> Unit) {
    val c = LocalAppContainer.current
    CreditsScreen(c.content.signs(), c.voices, onBack)
}

/** SCR-53 (FR-92): photo note, every sign with its credit, voice sources (missing ones marked), font/icon licences. */
@Composable
fun CreditsScreen(signs: List<Sign>, voices: VoiceCatalog, onBack: () -> Unit) {
    val lang = currentLang()
    val body = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 20.sp)
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().testTag("screen:credits")) {
        BackBar(stringResource(R.string.credits_title), stringResource(R.string.common_back), onBack)
        LazyColumn(Modifier.testTag("credits:list"), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp)) {
            item { Text(stringResource(R.string.credits_photos), style = body, color = Palette.textSub, modifier = Modifier.padding(bottom = 8.dp)) }
            items(signs, key = { it.id.value }) { s ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 10.dp).testTag("credit:${s.id.value}").semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AssetImage(s.image, null, Modifier.size(44.dp, 58.dp).clip(RoundedCornerShape(10.dp)))
                    // v1.2: the sign text leads; meaning and credit follow in smaller print.
                    Column {
                        Text(s.hangul, style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold))
                        Text(s.text(lang).meaning, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold))
                        Text("📷 ${s.credit.author} · ${s.credit.license}", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 0.sp), color = Palette.textSub)
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.5.dp).background(Palette.line))
            }
            item {
                val missing = stringResource(R.string.credits_notDownloaded)
                fun mark(v: Voice) = if (voices.isAvailable(v)) "" else " $missing"
                Column(Modifier.padding(top = 16.dp).testTag("credits:voices")) {
                    Text(stringResource(R.string.credits_voices), style = body, color = Palette.textSub)
                    Text("· " + stringResource(R.string.credits_typecast) + mark(Voice.TYPECAST), style = body, color = Palette.textSub)
                    Text(
                        "· " + stringResource(R.string.credits_gemini, voices.speakerName(Voice.GEMINI) ?: "Kore", voices.modelName(Voice.GEMINI) ?: "gemini-3.1-flash-tts-preview") + mark(Voice.GEMINI),
                        style = body, color = Palette.textSub,
                    )
                    Text("· " + stringResource(R.string.credits_device), style = body, color = Palette.textSub)
                }
            }
            // v1.13: Kabi and the app icon are credited too
            item {
                Row(Modifier.fillMaxWidth().padding(top = 16.dp).testTag("credits:kabi").semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    com.signswipe.app.ui.common.Kabi(com.signswipe.app.ui.common.KabiMood.HAPPY, size = 48.dp)
                    Text(stringResource(R.string.credits_kabi), style = body, color = Palette.textSub, modifier = Modifier.weight(1f))
                }
            }
            item { Text(stringResource(R.string.credits_fonts), style = body.copy(fontStyle = FontStyle.Normal), color = Palette.textSub, modifier = Modifier.padding(top = 16.dp)) }
        }
    }
}

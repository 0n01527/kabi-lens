package com.signswipe.app.ui.help

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.automirrored.rounded.VolumeUp

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.signswipe.app.R
import com.signswipe.app.ui.audio.Speaker
import com.signswipe.app.ui.audio.SpeakerEvent
import com.signswipe.app.ui.audio.TtsMissingDialog
import com.signswipe.app.ui.common.currentLang
import com.signswipe.app.ui.components.BackBar
import com.signswipe.app.ui.components.SegmentedTabs
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.navigation.LocalToast
import com.signswipe.app.ui.theme.Dimens
import com.signswipe.app.ui.theme.Palette
import com.signswipe.app.ui.theme.popShadow
import com.signswipe.core.domain.model.HangulChart

/** SCR-51 audio: a tap speaks the jamo's Korean name (FR-90). */
class ChartViewModel(makeSpeaker: (kotlinx.coroutines.CoroutineScope) -> Speaker?) : ViewModel() {
    val speaker: Speaker? = makeSpeaker(viewModelScope)
    fun say(text: String) = speaker?.speak(text, manual = true)
    override fun onCleared() { speaker?.stop() }
}

@Composable
fun ChartRoute(onBack: () -> Unit) {
    val c = LocalAppContainer.current
    val vm: ChartViewModel = viewModel(factory = viewModelFactory { initializer { ChartViewModel { scope -> Speaker(c.pronounce, c.voices, c.updateSettings, scope) } } })
    val toast = LocalToast.current
    val res = LocalContext.current.resources
    var dialog by rememberSaveable { mutableStateOf(false) }
    vm.speaker?.let { sp ->
        LaunchedEffect(sp) {
            sp.event.collect {
                when (it) {
                    SpeakerEvent.NeedsTtsInstall -> dialog = true
                    SpeakerEvent.TtsUnavailable -> toast.show(res.getString(R.string.toast_noKoVoice))
                }
            }
        }
    }
    ChartScreen(remember(c) { c.content.chart() }, onBack) { vm.say(it) }
    if (dialog) TtsMissingDialog(onDismiss = { dialog = false })
}

@Composable
fun ChartScreen(chart: HangulChart, onBack: () -> Unit, onSay: (String) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val lang = currentLang()
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().testTag("screen:chart")) {
        BackBar(stringResource(R.string.chart_title), stringResource(R.string.common_back), onBack)
        SegmentedTabs(
            listOf(stringResource(R.string.chart_consonants), stringResource(R.string.chart_vowels), stringResource(R.string.chart_finals)),
            tab, { tab = it }, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        )
        if (tab < 2) {
            val cells = if (tab == 0) chart.consonants else chart.vowels
            LazyVerticalGrid(
                GridCells.Fixed(4),
                Modifier.testTag("chart:grid"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(cells, key = { it.jamo }) { cell ->
                    val reading = cell.reading(lang)
                    Column(
                        Modifier
                            .height(76.dp)
                            .testTag("jamo:${cell.jamo}")
                            .popShadow(Dimens.popSm, 16.dp)
                            .background(Palette.surface, RoundedCornerShape(16.dp))
                            .border(Dimens.border, Palette.outline, RoundedCornerShape(16.dp))
                            .semantics(mergeDescendants = true) { contentDescription = "${cell.jamo}, ${cell.say}, $reading" }
                            .clickable(role = Role.Button) { onSay(cell.say) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(cell.jamo, style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp))
                        Text(reading, style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp), color = Palette.textSub, maxLines = 1, textAlign = TextAlign.Center)
                    }
                }
            }
        } else {
            LazyColumn(Modifier.testTag("chart:finals"), contentPadding = PaddingValues(bottom = 16.dp)) {
                item {
                    Text(
                        stringResource(R.string.chart_finalsNote), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = Palette.textSub,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                    )
                }
                items(chart.finals, key = { it.jamo }) { row ->
                    Row(
                        Modifier
                            .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                            .fillMaxWidth()
                            .testTag("final:${row.jamo}")
                            .popShadow(Dimens.popSm, 16.dp)
                            .background(Palette.surface, RoundedCornerShape(16.dp))
                            .border(Dimens.border, Palette.outline, RoundedCornerShape(16.dp))
                            .semantics(mergeDescendants = true) { contentDescription = "${row.jamo} ← ${row.members}. ${row.example}" }
                            .clickable(role = Role.Button) { onSay(row.say) }
                            .heightIn(min = 64.dp)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(row.jamo, style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold), textAlign = TextAlign.Center, modifier = Modifier.width(36.dp))
                        // v1.2: members on top, an example word with its pronunciation below, and a sound icon —
                        // tapping plays the example word (a real word is clearer than a bare batchim sound).
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(row.members, style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, letterSpacing = 2.sp), color = Palette.textSub, maxLines = 1)
                            if (row.example.isNotBlank()) Text(row.example, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                        }
                        Box(Modifier.size(32.dp).background(Palette.brandSoft, androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
                            androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.AutoMirrored.Rounded.VolumeUp, null, tint = Palette.brandDark, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

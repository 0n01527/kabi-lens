package com.signswipe.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.signswipe.app.R
import com.signswipe.app.ui.common.asString
import com.signswipe.app.ui.components.BackBar
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.navigation.LocalToast
import com.signswipe.app.ui.onboarding.CategoryTile
import com.signswipe.app.ui.theme.Palette
import com.signswipe.core.domain.model.Category

/** SCR-52 (FR-84): tiles toggle topics; empty set = All; the last one cannot be turned off. */
@Composable
fun TopicsRoute(onBack: () -> Unit, vm: SettingsViewModel = settingsViewModel()) {
    val c = LocalAppContainer.current
    val state by vm.state.collectAsStateWithLifecycle()
    val toast = LocalToast.current
    val context = LocalContext.current
    LaunchedEffect(Unit) { vm.load() }
    LaunchedEffect(vm) { vm.effect.collect { if (it is SettingsEffect.Toast) toast.show(it.text.asString(context.resources)) } }
    val samples = remember(c) { c.content.signs().groupBy { it.category }.mapValues { it.value.first() } }
    val counts = remember(c) { c.content.signs().groupingBy { it.category }.eachCount() }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().testTag("screen:topics")) {
        BackBar(stringResource(R.string.setcats_title), stringResource(R.string.common_back), onBack)
        val topics = state?.settings?.topics ?: return@Column
        LazyVerticalGrid(
            GridCells.Fixed(2),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(span = { GridItemSpan(2) }) {
                Text(stringResource(R.string.setcats_body), style = MaterialTheme.typography.bodyLarge, color = Palette.textSub, modifier = Modifier.padding(bottom = 6.dp))
            }
            items(Category.entries) { cat ->
                CategoryTile(cat, samples[cat], topics.isEmpty() || cat in topics, count = counts[cat]) { vm.toggleTopic(cat) }
            }
        }
    }
}

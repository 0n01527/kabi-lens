package com.signswipe.app.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.signswipe.app.R
import com.signswipe.app.ui.common.AssetImage
import com.signswipe.app.ui.common.categoryLabel
import com.signswipe.app.ui.components.PopButton
import com.signswipe.app.ui.components.TextAction
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.navigation.LocalToast
import com.signswipe.app.ui.theme.Dimens
import com.signswipe.app.ui.theme.Palette
import com.signswipe.app.ui.theme.popShadow
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.Sign
import kotlinx.coroutines.launch

/** SCR-02 (FR-04). Start needs ≥1 topic; Skip = all topics. Either way onboarding is done and a session starts. */
@Composable
fun CategoriesRoute(onStarted: (sessionStarted: Boolean) -> Unit) {
    val c = LocalAppContainer.current
    val toast = LocalToast.current
    val scope = rememberCoroutineScope()
    val nothing = stringResource(R.string.toast_nothing)
    var busy by rememberSaveable { mutableStateOf(false) }
    var age by rememberSaveable { mutableStateOf(com.signswipe.core.domain.model.AgeGroup.UNSET.key) }
    fun begin(topics: Set<Category>) {
        if (busy) return // a double tap must not start two sessions or navigate twice
        busy = true
        scope.launch { start(c, topics, com.signswipe.core.domain.model.AgeGroup.fromKey(age), toast, nothing, onStarted) }
    }
    CategoriesScreen(
        c.content.signs(), onStart = { begin(it) }, onSkip = { begin(emptySet()) },
        age = com.signswipe.core.domain.model.AgeGroup.fromKey(age), onAge = { age = it.key },
    )
}

private suspend fun start(
    c: com.signswipe.app.di.AppContainer,
    topics: Set<Category>,
    age: com.signswipe.core.domain.model.AgeGroup,
    toast: com.signswipe.app.ui.components.ToastState,
    nothing: String,
    onStarted: (Boolean) -> Unit,
) {
    run {
        c.completeOnboarding(topics)
        // v1.9 FR-170: optional age range (before the first session, so its signs come first)
        if (age != com.signswipe.core.domain.model.AgeGroup.UNSET) c.updateSettings(com.signswipe.core.application.SettingsChange.Age(age))
        val started = c.startSession() != null
        if (!started) toast.show(nothing)
        onStarted(started)
    }
}

@Composable
fun CategoriesScreen(
    signs: List<Sign>,
    onStart: (Set<Category>) -> Unit,
    onSkip: () -> Unit,
    age: com.signswipe.core.domain.model.AgeGroup = com.signswipe.core.domain.model.AgeGroup.UNSET,
    onAge: (com.signswipe.core.domain.model.AgeGroup) -> Unit = {},
) {
    var selected by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val chosen = selected.map(Category::fromKey).toSet()
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().testTag("screen:categories")) {
        LazyVerticalGrid(
            GridCells.Fixed(2),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(2) }) {
                Column(Modifier.padding(top = 8.dp, bottom = 10.dp)) {
                    Text(stringResource(R.string.cat_title), style = MaterialTheme.typography.headlineMedium)
                    Text(stringResource(R.string.cat_sub), style = MaterialTheme.typography.bodyLarge, color = Palette.textSub, modifier = Modifier.padding(top = 8.dp))
                }
            }
            // v1.9 FR-170: optional age range — a range only, kept on the phone
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(2) }) {
                AgePicker(age, onAge, Modifier.padding(bottom = 6.dp))
            }
            items(Category.entries) { cat ->
                val on = cat in chosen
                CategoryTile(cat, signs.firstOrNull { it.category == cat }, on, count = signs.count { it.category == cat }) {
                    selected = if (on) selected - cat.key else selected + cat.key
                }
            }
        }
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp)) {
            PopButton(stringResource(R.string.cat_start), { onStart(chosen) }, enabled = chosen.isNotEmpty())
            TextAction(stringResource(R.string.cat_skip), onSkip)
        }
    }
}

/**
 * Topic tile (HTML `.ctile`). v1.10.2: no photo — a busy street photo per topic was hard to read at a glance.
 * A calm card instead: the topic icon in a white circle, the name, how many signs it has, and a check when chosen.
 */
@Composable
fun CategoryTile(category: Category, sample: Sign?, selected: Boolean, modifier: Modifier = Modifier, selectable: Boolean = true, count: Int? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier
            .fillMaxWidth()
            .height(72.dp)
            .clip(shape)
            .background(if (selectable && selected) Palette.brandSoft else Palette.bg2, shape)
            .then(if (selectable && selected) Modifier.border(2.dp, Palette.brand, shape) else Modifier)
            .testTag("tile:${category.key}")
            .then(
                if (selectable) Modifier.toggleable(value = selected, role = Role.Checkbox, onValueChange = { onClick() })
                else Modifier.clickable(role = Role.Button, onClick = onClick),
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // The icon circle turns into the check when chosen, so the name keeps the full width on narrow phones.
        val chosen = selectable && selected
        Box(Modifier.size(40.dp).background(if (chosen) Palette.brand else Palette.surface, CircleShape), contentAlignment = Alignment.Center) {
            if (chosen) Icon(Icons.Rounded.Check, null, tint = Palette.onBrand, modifier = Modifier.size(22.dp))
            else Text(category.emoji, style = MaterialTheme.typography.titleMedium)
        }
        Column(Modifier.weight(1f)) {
            Text(categoryLabel(category), style = MaterialTheme.typography.titleSmall, color = Palette.ink, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            if (count != null) {
                Text(
                    androidx.compose.ui.res.pluralStringResource(R.plurals.progress_cards, count, count),
                    style = MaterialTheme.typography.bodySmall, color = Palette.textSub, maxLines = 1,
                )
            }
        }
    }
}

/** v1.9 FR-170: "How old are you?" with one chip per age range; optional, defaults to not set. */
@Composable
fun AgePicker(age: com.signswipe.core.domain.model.AgeGroup, onAge: (com.signswipe.core.domain.model.AgeGroup) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().testTag("age:picker"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.age_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.age_sub), style = MaterialTheme.typography.bodySmall, color = Palette.textSub)
        @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val order = com.signswipe.core.domain.model.AgeGroup.entries.filter { it != com.signswipe.core.domain.model.AgeGroup.UNSET } + com.signswipe.core.domain.model.AgeGroup.UNSET
            order.forEach { g ->
                com.signswipe.app.ui.components.PopChip(
                    com.signswipe.app.ui.common.ageLabel(g), selected = g == age, onClick = { onAge(g) },
                    modifier = Modifier.testTag("age:${g.key}"),
                )
            }
        }
    }
}

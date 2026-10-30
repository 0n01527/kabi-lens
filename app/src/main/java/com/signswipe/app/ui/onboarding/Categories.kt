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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.signswipe.core.domain.model.AgeGroup
import com.signswipe.core.domain.model.Category
import com.signswipe.core.domain.model.Sign
import kotlinx.coroutines.launch

/**
 * SCR-02 (FR-04). v1.11 (expert review): two steps — step 1 asks only the age range, step 2 only the topics.
 * The age question used to sit above the topic grid and was easy to scroll past.
 * Start needs ≥1 topic; Skip = all topics. Either way onboarding is done and a session starts.
 */
@Composable
fun CategoriesRoute(onStarted: (sessionStarted: Boolean) -> Unit) {
    val c = LocalAppContainer.current
    val toast = LocalToast.current
    val scope = rememberCoroutineScope()
    val nothing = stringResource(R.string.toast_nothing)
    var busy by rememberSaveable { mutableStateOf(false) }
    var age by rememberSaveable { mutableStateOf<String?>(null) }
    fun begin(topics: Set<Category>) {
        if (busy) return // a double tap must not start two sessions or navigate twice
        busy = true
        scope.launch { start(c, topics, AgeGroup.fromKey(age), toast, nothing, onStarted) }
    }
    CategoriesScreen(
        c.content.signs(), onStart = { begin(it) }, onSkip = { begin(emptySet()) },
        age = age?.let(AgeGroup::fromKey), onAge = { age = it.key },
    )
}

private suspend fun start(
    c: com.signswipe.app.di.AppContainer,
    topics: Set<Category>,
    age: AgeGroup,
    toast: com.signswipe.app.ui.components.ToastState,
    nothing: String,
    onStarted: (Boolean) -> Unit,
) {
    run {
        c.completeOnboarding(topics)
        // v1.9 FR-170: optional age range (before the first session, so its signs come first)
        if (age != AgeGroup.UNSET) c.updateSettings(com.signswipe.core.application.SettingsChange.Age(age))
        val started = c.startSession() != null
        if (!started) toast.show(nothing)
        onStarted(started)
    }
}

/** [age] null = not answered yet (Continue stays off); [AgeGroup.UNSET] = "Prefer not to say". */
@Composable
fun CategoriesScreen(
    signs: List<Sign>,
    onStart: (Set<Category>) -> Unit,
    onSkip: () -> Unit,
    age: AgeGroup? = null,
    onAge: (AgeGroup) -> Unit = {},
    startOnTopics: Boolean = false,
) {
    var step by rememberSaveable { mutableStateOf(if (startOnTopics) 1 else 0) }
    androidx.activity.compose.BackHandler(enabled = step == 1 && !startOnTopics) { step = 0 }
    if (step == 0) {
        AgeStep(age, onAge, onNext = { step = 1 })
    } else {
        TopicStep(signs, onStart, onSkip, onBack = { step = 0 })
    }
}

@Composable
private fun StepBar(label: String, index: Int, onBack: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            com.signswipe.app.ui.components.PopIconButton(
                Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cat_back), onBack,
                modifier = Modifier.testTag("cat:back"),
            )
        } else {
            Box(Modifier.size(48.dp))
        }
        Text(label, style = MaterialTheme.typography.labelLarge, color = Palette.brandDark, modifier = Modifier.weight(1f).padding(start = 4.dp).testTag("step:${index + 1}"))
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(2) { i ->
            Box(Modifier.weight(1f).height(4.dp).background(if (i <= index) Palette.brand else Palette.line, RoundedCornerShape(2.dp)))
        }
    }
}

/** Step 1: the age question alone on the page, big enough to notice; Continue waits for an answer. */
@Composable
private fun AgeStep(age: AgeGroup?, onAge: (AgeGroup) -> Unit, onNext: () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().testTag("screen:categories")) {
        StepBar(stringResource(R.string.age_step), 0, null)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).testTag("age:picker"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("🎂", fontSize = 44.sp, modifier = Modifier.padding(top = 28.dp))
            Text(stringResource(R.string.age_title), style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp), color = Palette.ink)
            Text(stringResource(R.string.age_sub), style = MaterialTheme.typography.bodyMedium, color = Palette.textSub, modifier = Modifier.padding(bottom = 8.dp))
            val order = AgeGroup.entries.filter { it != AgeGroup.UNSET } + AgeGroup.UNSET
            order.forEach { g -> AgeOption(g, g == age) { onAge(g) } }
        }
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (age == null) {
                Text(stringResource(R.string.age_hint), style = MaterialTheme.typography.bodySmall, color = Palette.textSub, modifier = Modifier.padding(bottom = 8.dp).testTag("age:hint"))
            }
            PopButton(stringResource(R.string.ob_continue), onNext, enabled = age != null, modifier = Modifier.testTag("age:next"))
        }
    }
}

private fun ageEmoji(g: AgeGroup) = when (g) {
    AgeGroup.TEENS -> "🎒"
    AgeGroup.TWENTIES -> "🎧"
    AgeGroup.MIDDLE -> "💼"
    AgeGroup.SENIOR -> "🌿"
    AgeGroup.UNSET -> "🙂"
}

@Composable
private fun AgeOption(g: AgeGroup, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(shape)
            .background(if (selected) Palette.brandSoft else Palette.bg2, shape)
            .then(if (selected) Modifier.border(2.dp, Palette.brand, shape) else Modifier)
            .testTag("age:${g.key}")
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(ageEmoji(g), fontSize = 22.sp)
        Text(com.signswipe.app.ui.common.ageLabel(g), style = MaterialTheme.typography.titleMedium, color = Palette.ink, modifier = Modifier.weight(1f))
        Box(
            Modifier.size(24.dp).background(if (selected) Palette.brand else Palette.surface, CircleShape)
                .border(2.dp, if (selected) Palette.brand else Palette.line, CircleShape),
            contentAlignment = Alignment.Center,
        ) { if (selected) Icon(Icons.Rounded.Check, null, tint = Palette.onBrand, modifier = Modifier.size(16.dp)) }
    }
}

/** Step 2: topics only. */
@Composable
private fun TopicStep(signs: List<Sign>, onStart: (Set<Category>) -> Unit, onSkip: () -> Unit, onBack: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val chosen = selected.map(Category::fromKey).toSet()
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().testTag("screen:categories")) {
        StepBar(stringResource(R.string.cat_step), 1, onBack)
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

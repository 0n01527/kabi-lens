package com.signswipe.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.signswipe.app.R
import com.signswipe.app.ui.common.AssetImage
import com.signswipe.app.ui.common.asString
import com.signswipe.app.ui.components.PopButton
import com.signswipe.app.ui.components.PopStyle
import com.signswipe.app.ui.components.SectionHeader
import com.signswipe.app.ui.components.StreakPill
import com.signswipe.app.ui.components.TopBar
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.navigation.LocalToast
import com.signswipe.app.ui.onboarding.CategoryTile
import com.signswipe.app.ui.theme.Dimens
import com.signswipe.app.ui.theme.Palette
import com.signswipe.app.ui.theme.popShadow
import com.signswipe.core.domain.model.Sign
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.stats.Greeting
import com.signswipe.core.domain.stats.HeroMode
import com.signswipe.core.domain.stats.HomeSummary
import com.signswipe.core.domain.stats.WeekDay

@Composable
fun HomeRoute(onOpenSession: () -> Unit, onSeeAll: () -> Unit) {
    val c = LocalAppContainer.current
    val vm: HomeViewModel = viewModel(factory = viewModelFactory { initializer { HomeViewModel(c.homeSummary, c.startSession, c.finishSession) } })
    val state by vm.state.collectAsStateWithLifecycle()
    val toast = LocalToast.current
    val signs = androidx.compose.runtime.remember(c) { c.content.signs().associateBy { it.id } }
    val res = androidx.compose.ui.platform.LocalContext.current.resources
    val open by androidx.compose.runtime.rememberUpdatedState(onOpenSession)
    LaunchedEffect(Unit) { vm.refresh() }
    LaunchedEffect(vm) {
        vm.effect.collect { e ->
            when (e) {
                HomeEffect.OpenSession -> open()
                is HomeEffect.Toast -> toast.show(e.text.asString(res))
            }
        }
    }
    state?.let { HomeScreen(it, signs, vm::onAction, onSeeAll) }
}

@Composable
fun HomeScreen(
    s: HomeSummary,
    signs: Map<SignId, Sign>,
    onAction: (HomeAction) -> Unit,
    onSeeAll: () -> Unit,
) {
    Column(Modifier.fillMaxSize().testTag("home:content")) {
        TopBar(stringResource(R.string.app_name)) {
            StreakPill(s.streak, onClick = { onAction(HomeAction.StreakTip) }, contentDescription = stringResource(R.string.stat_streak))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp)) {
                Text(
                    stringResource(
                        when (s.greeting) {
                            Greeting.DONE -> R.string.home_hello_done
                            Greeting.BACK -> R.string.home_hello_back
                            Greeting.FIRST -> R.string.home_hello_first
                        },
                    ),
                    style = MaterialTheme.typography.headlineMedium,
                )
                WeekRow(s.week, Modifier.padding(top = 14.dp))
            }
            Hero(s, signs, Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp))
            Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp)) {
                when (val h = s.hero) {
                    HeroMode.Practice -> PopButton(stringResource(R.string.home_practice), { onAction(HomeAction.Primary) }, style = PopStyle.Cyan)
                    is HeroMode.Continue -> PopButton(stringResource(R.string.home_continue), { onAction(HomeAction.Primary) })
                    is HeroMode.Start -> PopButton(stringResource(R.string.home_start, h.cards), { onAction(HomeAction.Primary) })
                }
            }
            SectionHeader(stringResource(R.string.home_progress))
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Stat(Icons.Rounded.Verified, Palette.known, s.overall.mastered, stringResource(R.string.stat_mastered), Modifier.weight(1f))
                Stat(Icons.Rounded.School, Palette.brand, s.overall.learning, stringResource(R.string.stat_learning), Modifier.weight(1f))
                Stat(Icons.Rounded.AutoAwesome, Palette.amber, s.overall.fresh, stringResource(R.string.stat_new), Modifier.weight(1f))
            }
            SectionHeader(stringResource(R.string.home_byTopic), action = stringResource(R.string.home_seeAll), onAction = onSeeAll)
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                s.topicTiles.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { cat ->
                            CategoryTile(cat, signs.values.firstOrNull { it.category == cat }, selected = false, modifier = Modifier.weight(1f)) {
                                onAction(HomeAction.Topic(cat))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** FR-12: Monday-first week, 🔥 on done days, dashed ring on today. */
@Composable
fun WeekRow(week: List<WeekDay>, modifier: Modifier = Modifier) {
    val initials = stringResource(R.string.week_initials).codePoints().toArray().map { String(Character.toChars(it)) }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        week.forEachIndexed { i, d ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(initials.getOrElse(i) { "" }, style = MaterialTheme.typography.labelMedium, color = Palette.textSub)
                Box(
                    Modifier
                        .size(34.dp)
                        .background(if (d.done) Palette.amberSoft else Palette.surface, CircleShape)
                        .then(
                            if (d.isToday && !d.done) {
                                Modifier.drawBehind {
                                    drawCircle(Palette.ink, style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))))
                                }
                            } else {
                                Modifier.border(2.dp, Palette.ink, CircleShape)
                            },
                        )
                        .testTag("day:$i:${if (d.done) "done" else if (d.isToday) "today" else "none"}"),
                    contentAlignment = Alignment.Center,
                ) { if (d.done) Text("🔥", style = MaterialTheme.typography.titleSmall) }
            }
        }
    }
}

@Composable
private fun Hero(s: HomeSummary, signs: Map<SignId, Sign>, modifier: Modifier) {
    val shape = RoundedCornerShape(Dimens.cardRadius)
    val imgs = s.previews.mapNotNull { signs[it] }
    Box(modifier.fillMaxWidth().height(250.dp).popShadow(Dimens.popMd, Dimens.cardRadius).clip(shape).border(3.dp, Palette.ink, shape).background(Palette.ink)) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            imgs.getOrNull(0)?.let { AssetImage(it.image, null, Modifier.weight(2f).fillMaxHeight()) }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                imgs.getOrNull(1)?.let { AssetImage(it.image, null, Modifier.weight(1f).fillMaxWidth()) }
                imgs.getOrNull(2)?.let { AssetImage(it.image, null, Modifier.weight(1f).fillMaxWidth()) }
            }
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.3f to Color(0x0D000000), 1f to Color(0xCC000000))))
        if (s.doneToday) {
            Text(
                stringResource(R.string.home_doneBadge),
                style = MaterialTheme.typography.labelMedium,
                color = Palette.ink,
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).popShadow(Dimens.popSm, 10.dp)
                    .background(Palette.known, RoundedCornerShape(10.dp)).border(2.dp, Palette.ink, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
        Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
            val (title, sub) = when (val h = s.hero) {
                HeroMode.Practice -> stringResource(R.string.home_hero_done) to stringResource(R.string.home_hero_practiceSub)
                is HeroMode.Continue -> stringResource(R.string.home_hero_continue) to pluralStringResource(R.plurals.home_hero_cardsLeft, h.cardsLeft, h.cardsLeft)
                is HeroMode.Start -> stringResource(R.string.home_hero_today) to listOf(
                    pluralStringResource(R.plurals.home_reviews, h.reviews, h.reviews),
                    pluralStringResource(R.plurals.home_newSigns, h.news, h.news),
                    stringResource(R.string.home_minutes, h.minutes),
                ).joinToString(" · ")
            }
            Text(title, style = MaterialTheme.typography.headlineSmall, color = Color.White)
            Text(sub, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Stat(icon: ImageVector, tint: Color, value: Int, label: String, modifier: Modifier) {
    Row(
        modifier
            .popShadow(Dimens.popSm, 16.dp)
            .background(Palette.surface, RoundedCornerShape(16.dp))
            .border(Dimens.border, Palette.ink, RoundedCornerShape(16.dp))
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text("$value", style = MaterialTheme.typography.titleMedium)
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp), color = Palette.textSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

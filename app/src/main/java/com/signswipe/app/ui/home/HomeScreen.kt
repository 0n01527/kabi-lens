package com.signswipe.app.ui.home

import androidx.compose.foundation.clickable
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoCamera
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
import com.signswipe.app.ui.components.StatTile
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
fun HomeRoute(onOpenSession: () -> Unit, onSeeAll: () -> Unit, onScan: () -> Unit = {}) {
    val c = LocalAppContainer.current
    val vm: HomeViewModel = viewModel(factory = viewModelFactory { initializer { HomeViewModel(c.homeSummary, c.startSession, c.finishSession, c.ageRecommendation) } })
    val state by vm.state.collectAsStateWithLifecycle()
    val forYou by vm.forYou.collectAsStateWithLifecycle()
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
    val courses = androidx.compose.runtime.remember(c) { c.content.courses() }
    state?.let { HomeScreen(it, signs, vm::onAction, onSeeAll, courses, onScan, forYou) }
}

@Composable
fun HomeScreen(
    s: HomeSummary,
    signs: Map<SignId, Sign>,
    onAction: (HomeAction) -> Unit,
    onSeeAll: () -> Unit,
    courses: List<com.signswipe.core.domain.model.Course> = emptyList(),
    onScan: () -> Unit = {},
    forYou: com.signswipe.core.application.AgeRecommendation? = null,
) {
    Column(Modifier.fillMaxSize().testTag("home:content")) {
        TopBar(stringResource(R.string.app_name)) {
            // v1.5 FR-140: read a real sign with the camera
            com.signswipe.app.ui.components.PopIconButton(
                Icons.Rounded.PhotoCamera, stringResource(R.string.scan_open), onScan,
                modifier = Modifier.testTag("home:scan"),
            )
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
            com.signswipe.app.ui.components.TextAction(
                "📷 " + stringResource(R.string.scan_open), onScan,
                Modifier.padding(horizontal = 16.dp).testTag("home:scanText"), color = Palette.brandDark,
            )
            // v1.9 FR-172: courses recommended for the learner's age range (only when one is set)
            if (forYou != null) {
                SectionHeader(stringResource(R.string.home_forYou) + " · " + com.signswipe.app.ui.common.ageLabel(forYou.group))
                CourseRow(forYou.courses, signs, Modifier.testTag("home:forYou"), ranked = false, tag = "forYou") { onAction(HomeAction.Course(it)) }
            }
            // v1.3: the TOP 10 regions sit right under today's session — the new feature should be seen first.
            val regions = courses.filter { it.kind == com.signswipe.core.domain.model.CourseKind.REGION }
            val spots = courses.filter { it.kind == com.signswipe.core.domain.model.CourseKind.SPOT }
            if (regions.isNotEmpty()) {
                SectionHeader(stringResource(R.string.home_courses))
                CourseRow(regions, signs, Modifier.testTag("home:courses"), { stringResource(R.string.home_courseShare, it) }) { onAction(HomeAction.Course(it)) }
                SourceNote(stringResource(R.string.home_coursesSource), "home:coursesSource")
            }
            // v1.7 FR-160: the TOP 10 spots visitors liked most, each a walk of the signs met there.
            if (spots.isNotEmpty()) {
                SectionHeader(stringResource(R.string.home_spots))
                CourseRow(spots, signs, Modifier.testTag("home:spots"), { stringResource(R.string.home_spotShare, it) }) { onAction(HomeAction.Course(it)) }
                SourceNote(stringResource(R.string.home_spotsSource), "home:spotsSource")
            }
            SectionHeader(stringResource(R.string.home_progress))
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(Icons.Rounded.Verified, Palette.known, s.overall.mastered, stringResource(R.string.stat_mastered), Modifier.weight(1f))
                StatTile(Icons.Rounded.School, Palette.brand, s.overall.learning, stringResource(R.string.stat_learning), Modifier.weight(1f))
                StatTile(Icons.Rounded.AutoAwesome, Palette.amber, s.overall.fresh, stringResource(R.string.stat_new), Modifier.weight(1f))
            }
            SectionHeader(stringResource(R.string.home_byTopic), action = stringResource(R.string.home_seeAll), onAction = onSeeAll)
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                s.topicTiles.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { cat ->
                            CategoryTile(cat, signs.values.firstOrNull { it.category == cat }, selected = false, modifier = Modifier.weight(1f), selectable = false) {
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
                                    drawCircle(Palette.outline, style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))))
                                }
                            } else {
                                Modifier.border(1.dp, Palette.outline, CircleShape)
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
    Box(modifier.fillMaxWidth().height(220.dp).popShadow(Dimens.popMd, Dimens.cardRadius).clip(shape).border(1.dp, Palette.outline, shape).background(Palette.ink)) {
        // v1.2: one clear photo instead of a three-photo collage, so the card reads at a glance.
        imgs.firstOrNull()?.let { AssetImage(it.image, null, Modifier.fillMaxSize()) }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color(0x00000000), 1f to Color(0xD1020617))))
        if (s.doneToday) {
            Text(
                stringResource(R.string.home_doneBadge),
                style = MaterialTheme.typography.labelMedium,
                color = Palette.ink,
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).popShadow(Dimens.popSm, 10.dp)
                    .background(Palette.known, RoundedCornerShape(10.dp)).border(1.dp, Palette.outline, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
        Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
            val (title, sub) = when (val h = s.hero) {
                HeroMode.Practice -> stringResource(R.string.home_hero_done) to stringResource(R.string.home_hero_practiceSub)
                is HeroMode.Continue -> stringResource(R.string.home_hero_continue) to pluralStringResource(R.plurals.home_hero_cardsLeft, h.cardsLeft, h.cardsLeft)
                // v1.2: only the time it takes; review/new counts are on the progress tiles below.
                is HeroMode.Start -> stringResource(R.string.home_hero_today) to stringResource(R.string.home_minutes, h.minutes)
            }
            Text(title, style = MaterialTheme.typography.headlineSmall, color = Color.White)
            Text(sub, style = MaterialTheme.typography.bodyMedium, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * v1.3 FR-130: TOP 10 region cards in rank order (rank + region pill, visit share, title, sign count).
 * Horizontally scrollable so the home screen stays short.
 */
@Composable
private fun SourceNote(text: String, tag: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = Palette.textSub,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp).testTag(tag),
    )
}

@Composable
fun CourseRow(
    courses: List<com.signswipe.core.domain.model.Course>,
    signs: Map<SignId, Sign>,
    modifier: Modifier = Modifier,
    shareLabel: @Composable (String) -> String = { stringResource(R.string.home_courseShare, it) },
    /** v1.9: the age row mixes regions and spots, so it shows neither rank nor share (they belong to the TOP 10 lists). */
    ranked: Boolean = true,
    tag: String = "course",
    onOpen: (com.signswipe.core.domain.model.Course) -> Unit,
) {
    val lang = com.signswipe.app.ui.common.currentLang()
    val shape = RoundedCornerShape(18.dp)
    androidx.compose.foundation.lazy.LazyRow(
        modifier,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(courses.size, key = { courses[it].id }) { i ->
            val course = courses[i]
            val text = course.text(lang)
            val cover = course.signIds.firstNotNullOfOrNull { signs[it] }
            Box(
                Modifier
                    .size(width = 216.dp, height = 156.dp)
                    .testTag("$tag:${course.id}")
                    .popShadow(Dimens.popSm, 18.dp)
                    .clip(shape)
                    .border(1.dp, Palette.outline, shape)
                    .background(Palette.ink)
                    .clickable(role = androidx.compose.ui.semantics.Role.Button) { onOpen(course) },
            ) {
                cover?.let { AssetImage(it.image, null, Modifier.fillMaxSize()) }
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.25f to Color.Transparent, 1f to Color(0xD1020617))))
                Column(Modifier.align(Alignment.TopStart).padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        Modifier.background(Palette.surface, RoundedCornerShape(50))
                            .padding(start = 4.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (ranked && course.rank > 0) {
                            val rankLabel = stringResource(R.string.home_courseRank, course.rank)
                            Box(
                                Modifier.size(20.dp).background(Palette.ink, CircleShape)
                                    .semantics { contentDescription = rankLabel }.testTag("course:${course.id}:rank"),
                                contentAlignment = Alignment.Center,
                            ) { Text("${course.rank}", style = MaterialTheme.typography.labelSmall, color = Color.White) }
                        }
                        Text(course.place(lang), style = MaterialTheme.typography.labelMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = Palette.ink)
                    }
                    course.visitShare?.takeIf { ranked }?.let { share ->
                        Text(
                            shareLabel(java.text.DecimalFormat("0.#").format(share)),
                            style = MaterialTheme.typography.labelSmall,
                            color = Palette.ink,
                            maxLines = 1,
                            modifier = Modifier.background(Color.White.copy(alpha = 0.92f), RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Column(Modifier.align(Alignment.BottomStart).padding(start = 12.dp, end = 12.dp, bottom = 10.dp)) {
                    Text(text.title, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        pluralStringResource(R.plurals.home_courseSigns, course.signIds.size, course.signIds.size),
                        style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.9f),
                    )
                }
            }
        }
    }
}

package com.signswipe.app.ui.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.signswipe.app.R
import com.signswipe.app.ui.common.AssetImage
import com.signswipe.app.ui.common.currentLang
import com.signswipe.app.ui.components.BackBar
import com.signswipe.app.ui.components.PopButton
import com.signswipe.app.ui.components.PopChip
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.navigation.LocalToast
import com.signswipe.app.ui.theme.Palette
import com.signswipe.core.domain.model.Course
import com.signswipe.core.domain.model.CourseKind
import com.signswipe.core.domain.model.GeoPoint
import com.signswipe.core.domain.model.Sign
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.model.SessionMode
import com.signswipe.core.domain.stats.CourseMap
import com.signswipe.core.domain.stats.MapArea
import com.signswipe.core.domain.stats.MapPin
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.wrapContentHeight
import com.signswipe.core.domain.stats.PinBox
import com.signswipe.core.domain.stats.PinLayout
import com.signswipe.core.domain.stats.PlacedPin

/**
 * v1.11 FR-192 (expert review): the TOP 10 regions and spots on a casual, cartoon-style map of Korea.
 * Regions are round badges, spots are square badges, the top 3 of each list are bigger with a 🔥 rank.
 * Seoul and Busan spots sit a few km apart, so they get their own zoom boxes under the big map.
 */
@Composable
fun MapRoute(onBack: (() -> Unit)?, onOpenSession: () -> Unit) {
    val c = LocalAppContainer.current
    val toast = LocalToast.current
    val scope = rememberCoroutineScope()
    val nothing = stringResource(R.string.toast_nothing)
    val signs = remember(c) { c.content.signs().associateBy { it.id } }
    val courses = remember(c) { c.content.courses() }
    var busy by remember { mutableStateOf(false) }
    MapScreen(courses, signs, onBack) { course ->
        if (!busy) {
            busy = true
            scope.launch {
                try {
                    if (c.startSession(SessionMode.Course(course.id, course.signIds)) != null) onOpenSession() else toast.show(nothing)
                } finally {
                    busy = false
                }
            }
        }
    }
}

private enum class Filter { ALL, REGIONS, SPOTS }

@Composable
fun MapScreen(courses: List<Course>, signs: Map<SignId, Sign>, onBack: (() -> Unit)?, onStart: (Course) -> Unit) {
    var filter by rememberSaveable { mutableStateOf(Filter.ALL) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val all = remember(courses) { CourseMap.layout(courses) }
    val pins = all.filter {
        when (filter) {
            Filter.ALL -> true
            Filter.REGIONS -> it.course.kind == CourseKind.REGION
            Filter.SPOTS -> it.course.kind == CourseKind.SPOT
        }
    }
    // QA Q-07: a pin hidden by the filter no longer keeps its card open
    val selected = pins.firstOrNull { it.course.id == selectedId }?.course
    // v1.16.2: the title sat under the status bar on a real phone (edge-to-edge), like the other full screens now
    // v1.16.6: as a tab (onBack == null) the tab frame owns the system bars and there is no back button
    val frame = if (onBack != null) Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().testTag("screen:map") else Modifier.fillMaxSize()
    Column(frame) {
        if (onBack != null) BackBar(stringResource(R.string.map_title), stringResource(R.string.common_back), onBack)
        else com.signswipe.app.ui.components.TopBar(stringResource(R.string.map_title))
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Filter.ALL to R.string.map_all, Filter.REGIONS to R.string.map_regions, Filter.SPOTS to R.string.map_spots).forEach { (f, label) ->
                PopChip(stringResource(label), filter == f, { filter = f }, Modifier.testTag("map:filter:${f.name.lowercase()}"))
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Legend(Modifier.padding(top = 8.dp, bottom = 10.dp))
            MapBox(MapArea.KOREA, pins.filter { it.area == MapArea.KOREA }, selectedId, { selectedId = it.course.id }, Modifier.testTag("map:korea"))
            val seoul = pins.filter { it.area == MapArea.SEOUL }
            val busan = pins.filter { it.area == MapArea.BUSAN }
            if (seoul.isNotEmpty()) {
                InsetTitle(stringResource(R.string.map_seoul))
                MapBox(MapArea.SEOUL, seoul, selectedId, { selectedId = it.course.id }, Modifier.testTag("map:seoul"))
            }
            if (busan.isNotEmpty()) {
                InsetTitle(stringResource(R.string.map_busan))
                MapBox(MapArea.BUSAN, busan, selectedId, { selectedId = it.course.id }, Modifier.testTag("map:busan"))
            }
            Spacer(Modifier.height(16.dp))
        }
        SelectedCard(selected, signs, onStart)
    }
}

@Composable
private fun InsetTitle(text: String) = Text(
    "🔍 $text", style = MaterialTheme.typography.titleMedium, color = Palette.ink,
    modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
)

@Composable
private fun Legend(modifier: Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        LegendItem(CircleShape, false, stringResource(R.string.map_legendRegion))
        LegendItem(RoundedCornerShape(5.dp), false, stringResource(R.string.map_legendSpot))
        LegendItem(CircleShape, true, stringResource(R.string.map_legendHot))
    }
}

@Composable
private fun LegendItem(shape: androidx.compose.ui.graphics.Shape, hot: Boolean, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(14.dp).background(if (hot) Palette.brand else Palette.surface, shape).border(2.dp, INK, shape))
        Text(label, style = MaterialTheme.typography.labelMedium, color = Palette.textSub, maxLines = 1)
    }
}

private val INK = Color(0xFF26282B)
private val SEA = Color(0xFFE3F0FF)
private val WAVE = Color(0xFFBBD7F7)
private val LAND = Color(0xFFFFF3D1)
private val RIVER = Color(0xFF9CC8F5)

@Composable
private fun MapBox(area: MapArea, pins: List<MapPin>, selectedId: String?, onPick: (MapPin) -> Unit, modifier: Modifier) {
    val lang = currentLang()
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp)
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val w = maxWidth
        val h = w * area.aspect.coerceIn(0.55f, 1.75f)
        val shape = RoundedCornerShape(24.dp)
        // QA Q-04: badges are nudged apart and each name takes a free side, so nothing overlaps or runs off the box.
        val ordered = pins.sortedBy { it.course.rank }
        val placed = remember(ordered, w, lang, density) {
            val boxes = ordered.map { p ->
                val textW = with(density) { measurer.measure(p.course.place(lang), labelStyle, maxLines = 1).size.width.toDp() }
                PinBox(p.course.id, (w * p.x).value, (h * p.y).value, pinSize(p).value, (textW + LABEL_PAD * 2).value.coerceAtMost(w.value), LABEL_H.value)
            }
            PinLayout.arrange(boxes, w.value, h.value).associateBy { it.id }
        }
        Box(Modifier.width(w).height(h).clip(shape).background(SEA, shape).border(2.dp, INK, shape)) {
            Canvas(Modifier.fillMaxSize()) { drawArea(area) }
            ordered.forEach { p -> placed[p.course.id]?.let { PinView(p, it, p.course.id == selectedId, labelStyle) { onPick(p) } } }
        }
    }
}

private val LABEL_PAD = 4.dp
private val LABEL_H = 18.dp
private fun pinSize(p: MapPin): Dp = if (p.hot) 44.dp else 34.dp

/** Cartoon land: a soft drop shadow, a cream fill and a thick ink outline; little waves in the sea. */
private fun DrawScope.drawArea(area: MapArea) {
    val waveStroke = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round)
    listOf(0.12f to 0.10f, 0.80f to 0.22f, 0.10f to 0.55f, 0.85f to 0.62f, 0.62f to 0.92f, 0.20f to 0.85f).forEach { (fx, fy) ->
        val x = fx * size.width
        val y = fy * size.height
        val wv = Path().apply {
            moveTo(x, y)
            quadraticTo(x + 6.dp.toPx(), y - 5.dp.toPx(), x + 12.dp.toPx(), y)
            quadraticTo(x + 18.dp.toPx(), y + 5.dp.toPx(), x + 24.dp.toPx(), y)
        }
        drawPath(wv, WAVE, style = waveStroke)
    }
    val lands = when (area) {
        MapArea.KOREA -> listOf(path(area, KoreaShapes.MAINLAND), path(area, KoreaShapes.JEJU), path(area, KoreaShapes.UDO))
        MapArea.SEOUL -> listOf(fullRect())
        MapArea.BUSAN -> listOf(path(area, KoreaShapes.BUSAN_LAND))
    }
    val outline = Stroke(2.5.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round)
    if (area != MapArea.SEOUL) {
        translate(4.dp.toPx(), 5.dp.toPx()) { lands.forEach { drawPath(it, INK.copy(alpha = 0.16f)) } }
    }
    lands.forEach { drawPath(it, LAND) }
    if (area != MapArea.SEOUL) lands.forEach { drawPath(it, INK, style = outline) }
    if (area == MapArea.SEOUL) {
        // the Han river runs west to east across the city
        val river = path(area, KoreaShapes.HAN_RIVER, close = false)
        drawPath(river, RIVER, style = Stroke(14.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private fun DrawScope.fullRect() = Path().apply { addRect(androidx.compose.ui.geometry.Rect(Offset.Zero, size)) }

private fun DrawScope.path(area: MapArea, pts: List<GeoPoint>, close: Boolean = true): Path = Path().apply {
    pts.forEachIndexed { i, g ->
        val x = ((g.lon - area.west) / (area.east - area.west)).toFloat() * size.width
        val y = ((area.north - g.lat) / (area.north - area.south)).toFloat() * size.height
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    if (close) close()
}

@Composable
private fun PinView(p: MapPin, at: PlacedPin, selected: Boolean, labelStyle: TextStyle, onClick: () -> Unit) {
    val lang = currentLang()
    val name = p.course.place(lang)
    val size = pinSize(p)
    val shape = if (p.course.kind == CourseKind.SPOT) RoundedCornerShape(10.dp) else CircleShape
    val rankLabel = stringResource(R.string.home_courseRank, p.course.rank)
    // The tap target is 48dp around the badge (TC-UI16); the name is a separate label placed by PinLayout.
    val hit = 48.dp
    Box(
        Modifier.offset(x = at.x.dp - hit / 2, y = at.y.dp - hit / 2).size(hit)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "$name, $rankLabel" }
            .testTag("pin:${p.course.id}"),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(size)
                .background(if (selected) Palette.ink else if (p.hot) Palette.brandSoft else Palette.surface, shape)
                .border(if (p.hot || selected) 3.dp else 2.dp, if (p.hot) Palette.brand else INK, shape)
                .testTag("pin:${p.course.id}:icon"),
            contentAlignment = Alignment.Center,
        ) { Text(p.course.icon, fontSize = if (p.hot) 21.sp else 16.sp) }
        if (p.hot) {
            Box(
                Modifier.align(Alignment.Center).offset(x = size / 2 - 2.dp, y = -size / 2 + 4.dp).size(20.dp)
                    .background(Palette.amber, CircleShape).border(1.5.dp, INK, CircleShape).testTag("pin:${p.course.id}:hot"),
                contentAlignment = Alignment.Center,
            ) { Text("${p.course.rank}", fontSize = 11.sp, color = INK, style = MaterialTheme.typography.labelSmall) }
        }
    }
    at.labelRect?.let { r ->
        Text(
            name, style = labelStyle, color = INK, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            modifier = Modifier.offset(x = r.left.dp, y = r.top.dp).size((r.right - r.left).dp, (r.bottom - r.top).dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.White.copy(alpha = 0.92f))
                // the badge already reads the name; the label only keeps a tag for tests
                .clearAndSetSemantics { testTag = "pin:${p.course.id}:label" }
                .wrapContentHeight(Alignment.CenterVertically),
        )
    }
}

@Composable
private fun SelectedCard(course: Course?, signs: Map<SignId, Sign>, onStart: (Course) -> Unit) {
    val lang = currentLang()
    Column(
        Modifier.fillMaxWidth().background(Palette.surface)
            .border(1.dp, Palette.line, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .padding(16.dp).testTag("map:card"),
    ) {
        if (course == null) {
            Text("👆 " + stringResource(R.string.map_hint), style = MaterialTheme.typography.bodyMedium, color = Palette.textSub, modifier = Modifier.testTag("map:hint"))
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val cover = course.signIds.firstNotNullOfOrNull { signs[it] }
            Box(Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)).background(Palette.bg2)) { cover?.let { AssetImage(it.image, null, Modifier.fillMaxSize()) } }
            Column(Modifier.weight(1f)) {
                Text("${course.icon} ${course.place(lang)}", style = MaterialTheme.typography.titleMedium, color = Palette.ink, maxLines = 1, modifier = Modifier.testTag("map:place"))
                val share = course.visitShare?.let {
                    val pct = java.text.DecimalFormat("0.#").format(it)
                    if (course.kind == CourseKind.SPOT) stringResource(R.string.home_spotShare, pct) else stringResource(R.string.home_courseShare, pct)
                }
                Text(
                    listOfNotNull(stringResource(R.string.home_courseRank, course.rank).takeIf { course.rank > 0 }, share).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = Palette.textSub, maxLines = 1,
                )
                Text(pluralStringResource(R.plurals.home_courseSigns, course.signIds.size, course.signIds.size), style = MaterialTheme.typography.bodySmall, color = Palette.textSub)
            }
        }
        PopButton(stringResource(R.string.map_start), { onStart(course) }, modifier = Modifier.padding(top = 12.dp).testTag("map:start"))
    }
}

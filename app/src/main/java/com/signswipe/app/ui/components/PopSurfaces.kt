package com.signswipe.app.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.semantics
import com.signswipe.app.ui.theme.Dimens
import com.signswipe.app.ui.theme.Palette
import com.signswipe.app.ui.theme.popShadow

/** Card. v1.8: white surface with a 1dp hairline, no shadow (or a pale tint via [fill]). */
@Composable
fun PopCard(
    modifier: Modifier = Modifier,
    radius: Dp = 20.dp,
    fill: Color = Palette.surface,
    border: Color = Palette.outline,
    shadow: Dp = Dimens.popSm,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    Column(
        modifier.popShadow(shadow, radius, border).background(fill, shape).border(Dimens.border, border, shape).padding(contentPadding),
        content = content,
    )
}

/** `.pill.streak`: 🔥 n; grey when 0. */
@Composable
fun StreakPill(streak: Int, onClick: () -> Unit, contentDescription: String, modifier: Modifier = Modifier) {
    val zero = streak == 0
    Box(modifier.heightIn(min = Dimens.minTouch).clickable(role = Role.Button, onClickLabel = contentDescription, onClick = onClick), contentAlignment = Alignment.Center) {
        Text(
            "🔥 $streak",
            style = MaterialTheme.typography.titleSmall,
            color = if (zero) Palette.textSub else Palette.amberText,
            modifier = Modifier
                .background(if (zero) Palette.fill else Palette.amberSoft, RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

/** Chip. v1.8 (KakaoTalk style): black pill with white text when selected, grey pill otherwise, no outline. */
@Composable
fun PopChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .heightIn(min = Dimens.minTouch)
            .widthIn(min = Dimens.minTouch)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Medium),
            color = if (selected) Palette.onBrand else Palette.textBody,
            maxLines = 1,
            modifier = Modifier
                .background(if (selected) Palette.ink else Palette.fill, RoundedCornerShape(50))
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

/**
 * `.switch`: 46×28 track with a 20dp knob kept 4dp inside the track on every side, so the knob never touches or
 * overlaps the outline. Pastel sky when on.
 */
@Composable
fun PopSwitch(checked: Boolean, modifier: Modifier = Modifier) {
    val trackW = 46.dp
    val knob = 20.dp
    val inset = 4.dp
    val x by animateDpAsState(if (checked) trackW - knob - inset else inset, label = "knob")
    Box(
        modifier
            .size(width = trackW, height = 28.dp)
            .background(if (checked) Palette.brand else Palette.lineStrong, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = x)
                .size(knob)
                .background(Palette.surface, CircleShape),
        )
    }
}

/** A settings row: label left, value/control right, whole row is the touch target. */
@Composable
fun SettingRow(
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    danger: Boolean = false,
    toggle: Boolean? = null,
    /** v1.11 (expert review): a coloured rounded-square icon in front of every row, like iOS Settings. */
    icon: RowIcon? = null,
    onClick: () -> Unit,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val base = modifier.fillMaxWidth().heightIn(min = 56.dp)
    val interactive = if (toggle != null) {
        base.toggleable(value = toggle, enabled = enabled, role = Role.Switch, onValueChange = { onClick() })
    } else {
        base.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    }
    Row(
        interactive.padding(horizontal = Dimens.gutter),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val c = when {
            !enabled -> Palette.textSub.copy(alpha = 0.6f)
            danger -> Palette.unknown
            else -> Palette.ink
        }
        if (icon != null) RowIconBadge(icon, enabled)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = c, modifier = Modifier.weight(1f))
        // Every trailing item ends on the same right edge: switches, values and chevrons share one end-aligned slot.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End)) {
            if (toggle != null) PopSwitch(toggle) else trailing()
        }
    }
}

/** v1.11: icon + colour for a settings row. */
data class RowIcon(val icon: ImageVector, val color: Color)

@Composable
fun RowIconBadge(icon: RowIcon, enabled: Boolean = true) {
    Box(
        Modifier.size(30.dp).background(if (enabled) icon.color else icon.color.copy(alpha = 0.4f), RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon.icon, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
}

/**
 * v1.11: a right chevron whose drawn arrow ends on the same edge as a switch (the glyph has ~7dp of air on its
 * right inside its 24dp box, which made chevron rows and switch rows look misaligned).
 */
@Composable
fun RowChevron(value: String? = null) {
    if (value != null) Text(value, style = MaterialTheme.typography.bodyMedium, color = Palette.textSub, maxLines = 1)
    Icon(
        androidx.compose.material.icons.Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Palette.textSub,
        modifier = Modifier.size(24.dp).offset(x = 7.dp),
    )
}

/** Segmented tabs (Hangul chart). v1.8: underline tabs over a hairline (Instagram profile). */
@Composable
fun SegmentedTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .drawBehind { drawLine(Palette.outline, androidx.compose.ui.geometry.Offset(0f, size.height - 0.5f), androidx.compose.ui.geometry.Offset(size.width, size.height - 0.5f), 1.dp.toPx()) },
    ) {
        labels.forEachIndexed { i, l ->
            val on = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = Dimens.minTouch)
                    .then(if (on) Modifier.drawBehind { drawRect(Palette.ink, androidx.compose.ui.geometry.Offset(0f, size.height - 2.dp.toPx()), androidx.compose.ui.geometry.Size(size.width, 2.dp.toPx())) } else Modifier)
                    .selectable(selected = on, role = Role.Tab, onClick = { onSelect(i) }),
                contentAlignment = Alignment.Center,
            ) {
                com.signswipe.app.ui.common.AutoSizeText(l, style = MaterialTheme.typography.labelMedium, color = if (on) Palette.ink else Palette.textSub, modifier = Modifier.padding(horizontal = 4.dp))
            }
        }
    }
}

/** `.empty`: big emoji, title, body, optional action. */
@Composable
fun EmptyState(
    emoji: String,
    title: String?,
    body: String,
    modifier: Modifier = Modifier,
    /** v1.13: empty screens show Kabi (default face) instead of the emoji; null keeps the emoji. */
    kabi: com.signswipe.app.ui.common.KabiMood? = com.signswipe.app.ui.common.KabiMood.DEFAULT,
    action: (@Composable () -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (kabi != null) com.signswipe.app.ui.common.Kabi(kabi, size = 120.dp)
        else if (emoji.isNotBlank()) Text(emoji, style = MaterialTheme.typography.displayLarge)
        if (title != null) Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = Palette.textSub, textAlign = TextAlign.Center)
        if (action != null) Box(Modifier.padding(top = 12.dp)) { action() }
    }
}

data class TabItem(val route: String, val icon: ImageVector, val label: String)

/** Bottom tabs. v1.8: plain icons under a hairline; the current tab is ink with a bold label, the rest grey. */
@Composable
fun BottomTabs(items: List<TabItem>, current: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .background(Palette.surface)
            .drawBehind { drawLine(Palette.outline, androidx.compose.ui.geometry.Offset(0f, 0.5f), androidx.compose.ui.geometry.Offset(size.width, 0.5f), 1.dp.toPx()) }
            .height(Dimens.tabBarHeight)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { item ->
            val on = item.route == current
            Box(Modifier.weight(1f).padding(horizontal = 4.dp, vertical = 6.dp).selectable(selected = on, role = Role.Tab, onClick = { onSelect(item.route) })) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(item.icon, contentDescription = null, tint = if (on) Palette.ink else Palette.textSub, modifier = Modifier.size(24.dp))
                    Text(
                        item.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (on) androidx.compose.ui.text.font.FontWeight.ExtraBold else androidx.compose.ui.text.font.FontWeight.Medium),
                        color = if (on) Palette.ink else Palette.textSub,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Section header row: title left, optional small action right (`.sec`). */
@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(start = Dimens.gutter, end = 4.dp, top = 24.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        // v1.14.1 (expert): the section title is the biggest text in its block; the cards under it are smaller
        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
        if (action != null) {
            Box(Modifier.heightIn(min = Dimens.minTouch).clickable(role = Role.Button, onClick = onAction).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                Text(action, style = MaterialTheme.typography.bodySmall, color = Palette.textSub)
            }
        }
    }
}

@Composable
fun Spacer(height: Dp) = androidx.compose.foundation.layout.Spacer(Modifier.height(height))

@Composable
fun HSpacer(width: Dp) = androidx.compose.foundation.layout.Spacer(Modifier.width(width))

@Composable
fun BadgeIcon(icon: ImageVector, tint: Color, modifier: Modifier = Modifier) = Icon(icon, null, tint = tint, modifier = modifier.size(22.dp))

/** Stat tile: icon, number and a short label on a soft grey card (v1.8, Woori-style summary). */
@Composable
fun StatTile(icon: ImageVector, tint: Color, value: Int, label: String, modifier: Modifier = Modifier) {
    Row(
        modifier
            .background(Palette.bg2, RoundedCornerShape(16.dp))
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text("$value", style = MaterialTheme.typography.titleMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold))
            com.signswipe.app.ui.common.AutoSizeText(label, MaterialTheme.typography.labelSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), color = Palette.textSub, minFontSize = 7.sp)
        }
    }
}

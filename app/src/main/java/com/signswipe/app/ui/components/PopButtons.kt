package com.signswipe.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.signswipe.app.ui.theme.Dimens
import com.signswipe.app.ui.theme.Palette
import com.signswipe.app.ui.theme.popShadow

/**
 * Button variants. Colours are read on use (not frozen at enum creation) so the language theme (v1.6 FR-150)
 * reaches every button. v1.8 (REDESIGN_V2 §3): flat fills, no outline, no hard shadow —
 * Mint/Cyan are the primary accent button (white text), CoralOutline is the grey "not yet" button with
 * the orange answer colour, Ghost is the grey secondary button, Danger is a pale red destructive button.
 */
enum class PopStyle(private val f: () -> Color, private val c: () -> Color, private val b: () -> Color, private val sh: () -> Color, val shadowDepth: Dp) {
    Mint({ Palette.brand }, { Palette.onBrand }, { Color.Transparent }, { Color.Transparent }, Dimens.popMd),
    Cyan({ Palette.brand }, { Palette.onBrand }, { Color.Transparent }, { Color.Transparent }, Dimens.popMd),
    CoralOutline({ Palette.fill }, { Palette.unknownDark }, { Color.Transparent }, { Color.Transparent }, Dimens.popMd),
    Ghost({ Palette.fill }, { Palette.ink }, { Color.Transparent }, { Color.Transparent }, Dimens.popSm),
    Danger({ Palette.unknownSoft }, { Palette.unknownDark }, { Color.Transparent }, { Color.Transparent }, Dimens.popMd),
    ;

    val fill: Color get() = f()
    val content: Color get() = c()
    val border: Color get() = b()
    val shadow: Color get() = sh()
}

/**
 * Flat button (v1.8): filled rounded rectangle, 52dp, slightly see-through while pressed.
 * Disabled: grey fill and grey text, not clickable.
 */
@Composable
fun PopButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PopStyle = PopStyle.Mint,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val shape = RoundedCornerShape(Dimens.buttonRadius)
    val fill = (if (enabled) style.fill else Palette.fill).let { if (pressed && enabled) it.copy(alpha = 0.85f) else it }
    val content = if (enabled) style.content else Palette.textSub
    val border = if (enabled) style.border else Color.Transparent
    val shadow = if (enabled) style.shadow else Color.Transparent
    val sink = if (pressed && enabled) style.shadowDepth else 0.dp
    Box(
        modifier
            .fillMaxWidth()
            .height(Dimens.buttonHeight + style.shadowDepth)
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(Dimens.buttonHeight)
                .offset(y = sink)
                .popShadow(style.shadowDepth - sink, Dimens.buttonRadius, shadow)
                .background(fill, shape)
                .border(Dimens.border, border, shape),
            contentAlignment = Alignment.Center,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp)) {
                if (icon != null) Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
                com.signswipe.app.ui.common.AutoSizeText(text, MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp), color = content, textAlign = TextAlign.Center)
            }
        }
    }
}

/** Text button: secondary action under a primary button. */
@Composable
fun TextAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Palette.brandDark) {
    Box(
        modifier.fillMaxWidth().height(Dimens.minTouch).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        com.signswipe.app.ui.common.AutoSizeText(text, MaterialTheme.typography.labelLarge, color = color, textAlign = TextAlign.Center)
    }
}

/** Icon button: 40dp white circle with a hairline, 48dp touch target (v1.8: no hard shadow). */
@Composable
fun PopIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Palette.ink,
    fill: Color = Palette.surface,
    visual: Dp = 40.dp,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val sink = if (pressed) Dimens.popSm else 0.dp
    Box(
        modifier
            .size(Dimens.minTouch)
            .semantics { this.contentDescription = contentDescription }
            .clickable(source, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .offset(y = sink)
                .size(visual)
                .popShadow(Dimens.popSm - sink, visual / 2)
                .background(fill, CircleShape)
                .border(1.dp, Palette.outline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
    }
}

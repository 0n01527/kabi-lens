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
import com.signswipe.app.ui.theme.Dimens
import com.signswipe.app.ui.theme.Palette
import com.signswipe.app.ui.theme.popShadow

/** `.btn3d` variants (HTML). */
/** Colours are read on use (not frozen at enum creation) so the language theme (v1.6 FR-150) reaches every button. */
enum class PopStyle(private val f: () -> Color, private val c: () -> Color, private val b: () -> Color, private val sh: () -> Color, val shadowDepth: Dp) {
    Mint({ Palette.known }, { Palette.ink }, { Palette.outline }, { Palette.outline }, Dimens.popMd),
    Cyan({ Palette.brand }, { Palette.ink }, { Palette.outline }, { Palette.outline }, Dimens.popMd),
    CoralOutline({ Palette.surface }, { Palette.unknown }, { Palette.unknown }, { Palette.unknownDark }, Dimens.popMd),
    Ghost({ Palette.surface }, { Palette.ink }, { Palette.outline }, { Palette.outline }, Dimens.popSm),
    Danger({ Palette.surface }, { Palette.unknown }, { Palette.unknown }, { Palette.unknownDark }, Dimens.popMd),
    ;

    val fill: Color get() = f()
    val content: Color get() = c()
    val border: Color get() = b()
    val shadow: Color get() = sh()
}

/**
 * Tactile 3D button: outline, solid shadow underneath, sinks into the shadow while pressed.
 * Disabled: grey fill and shadow, not clickable.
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
    val fill = if (enabled) style.fill else Palette.line
    val content = if (enabled) style.content else Palette.textSub
    val border = if (enabled) style.border else Palette.lineStrong
    val shadow = if (enabled) style.shadow else Palette.lineStrong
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
                com.signswipe.app.ui.common.AutoSizeText(text.uppercase(), MaterialTheme.typography.labelLarge, color = content, textAlign = TextAlign.Center)
            }
        }
    }
}

/** `.textbtn`: secondary action under a primary button. */
@Composable
fun TextAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Palette.knownDark) {
    Box(
        modifier.fillMaxWidth().height(Dimens.minTouch).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        com.signswipe.app.ui.common.AutoSizeText(text.uppercase(), MaterialTheme.typography.labelLarge, color = color, textAlign = TextAlign.Center)
    }
}

/** `.iconbtn`: 38dp white circle with outline and small hard shadow, 48dp touch target. */
@Composable
fun PopIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Palette.ink,
    fill: Color = Palette.surface,
    visual: Dp = 38.dp,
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
                .border(Dimens.borderThin, Palette.outline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
    }
}

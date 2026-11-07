package com.signswipe.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.signswipe.app.ui.theme.Dimens
import com.signswipe.app.ui.theme.Palette
import com.signswipe.app.ui.theme.popShadow
import com.signswipe.core.domain.model.Sign

/** `.thumb`: 3:4 photo with the Hangul and meaning on a dark fade; tap opens the sign (SCR-24/30). */
@Composable
fun SignThumb(sign: Sign, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val meaning = sign.text(currentLang()).meaning
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f)
            .testTag("thumb:${sign.id.value}")
            .popShadow(Dimens.popMd, 18.dp)
            .clip(shape)
            .background(Color(0xFF222222))
            .border(1.dp, Palette.outline, shape)
            .semantics(mergeDescendants = true) { contentDescription = "${sign.hangul}, $meaning" }
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        AssetImage(sign.image, null, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.75f))))
        Column(Modifier.align(Alignment.BottomStart).padding(start = 12.dp, end = 12.dp, bottom = 10.dp)) {
            // QA Q-11: long names (북촌한옥마을, 감천문화마을) shrink to fit the 112dp season card instead of "감천문화…"
            AutoSizeText(sign.hangul, MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = Color.White, minFontSize = 12.sp)
            Text(thumbMeaning(meaning), style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp), color = Color.White.copy(alpha = 0.85f), maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 14.sp)
        }
    }
}

/**
 * The caption under a photo card (QA Q-11): a trailing qualifier in brackets — "Bulguksa Temple (Gyeongju)",
 * "佛国寺（庆州）" — is dropped so the name itself fits; the full meaning stays on the answer sheet and detail.
 */
internal fun thumbMeaning(meaning: String): String =
    meaning.replace(Regex("""\s*[(（][^()（）]*[)）]\s*$"""), "").ifBlank { meaning }

package com.frame.app.ui.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.frame.app.ui.components.Glass
import com.frame.app.ui.theme.FrameAccent
import com.frame.app.ui.theme.FrameGreen
import com.frame.app.ui.theme.Sizes
import com.frame.app.ui.theme.Spacing

/**
 * One-time card on a user's first visit to the camera: what the three guide
 * colours mean, with a link to the full key. Shown once; dismissing it, or
 * opening the key, hides it for good.
 */
@Composable
fun GuideHintCard(
    onLearnMore: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .widthIn(max = 360.dp)
            .background(Glass.Surface, RoundedCornerShape(Spacing.md)),
    ) {
        Column(
            modifier = Modifier.padding(start = Spacing.md, top = Spacing.sm, end = Sizes.touchTarget, bottom = Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
        ) {
            Text(
                text = "Reading the guides",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                modifier = Modifier.semantics { heading() },
            )
            HintLine(FrameAccent, "Amber: move or tilt this way")
            HintLine(FrameGreen, "Green: you've got it, take the shot")
            HintLine(Color.White, "White: the grid and level, for reference")
            Text(
                text = "What the guides mean",
                style = MaterialTheme.typography.labelLarge,
                color = FrameAccent,
                modifier = Modifier
                    .clickable(role = Role.Button, onClick = onLearnMore)
                    .padding(vertical = Spacing.sm),
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(Sizes.touchTarget)
                .clickable(role = Role.Button, onClickLabel = "Dismiss tip", onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Close, contentDescription = "Dismiss", tint = Color.White)
        }
    }
}

@Composable
private fun HintLine(color: Color, text: String) {
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(Spacing.xs)
                .background(color, CircleShape),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White,
            modifier = Modifier.padding(start = Spacing.xs),
        )
    }
}

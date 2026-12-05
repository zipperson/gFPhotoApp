package com.frame.app.ui.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.frame.app.ui.theme.FrameAi
import com.frame.app.ui.theme.FrameGreen
import com.frame.app.ui.theme.FrameAccent
import com.frame.app.ui.theme.Spacing

private data class LegendItem(val color: Color, val title: String, val body: String)

private val items = listOf(
    LegendItem(
        FrameAccent,
        "Amber: do something",
        "Brackets around you, arrows, and a tilted level. Follow the arrow or fix the tilt.",
    ),
    LegendItem(
        Color.White,
        "White: a reference",
        "The thirds grid, the small cross in the middle, and the target box for your style. " +
            "Line yourself up with the box.",
    ),
    LegendItem(
        FrameGreen,
        "Green: you've got it",
        "The box, the level and the shutter ring turn green when the shot is lined up. " +
            "That's the moment to take it.",
    ),
    LegendItem(
        FrameAi,
        "Teal: the AI's suggestion",
        "After you ask the AI coach, a teal box shows where it would put you. " +
            "Clear it from the AI sheet.",
    ),
)

/** A one-screen key to the guide colours, reachable from the More sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuideLegendSheet(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.lg)
                .padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text("What the guides mean", style = MaterialTheme.typography.titleLarge)
            items.forEach { item ->
                Row(
                    modifier = Modifier.semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = Spacing.xxs)
                            .size(Spacing.md)
                            .background(item.color, RoundedCornerShape(Spacing.xxs)),
                    )
                    Column(modifier = Modifier.padding(start = Spacing.sm)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = item.body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        )
                    }
                }
            }
        }
    }
}

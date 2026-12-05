package com.frame.app.ui.camera.hud

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.frame.app.domain.model.AppliedFilter
import com.frame.app.domain.model.PhotoFilter
import com.frame.app.ui.components.Glass
import com.frame.app.ui.components.GlassPill
import com.frame.app.ui.theme.FrameAccent
import com.frame.app.ui.theme.Spacing
import kotlin.math.roundToInt

/**
 * A horizontally scrolling row of look chips, with a strength slider underneath
 * while a look is on. The selected look is solid yellow (same "active" treatment
 * as every other control). Picking one, or moving the slider, changes the live
 * preview straight away.
 */
@Composable
fun FilterStrip(
    applied: AppliedFilter,
    onSelect: (PhotoFilter) -> Unit,
    onIntensityChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    // Bring the selected look into view when the strip opens or the look changes.
    LaunchedEffect(applied.filter) {
        listState.animateScrollToItem(PhotoFilter.entries.indexOf(applied.filter))
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            items(PhotoFilter.entries) { filter ->
                val isSelected = filter == applied.filter
                GlassPill(
                    active = isSelected,
                    onClick = { onSelect(filter) },
                    onClickLabel = "Use ${filter.displayName} look",
                    modifier = Modifier.semantics { this.selected = isSelected },
                ) {
                    Text(
                        text = filter.displayName,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        if (applied.filter.isActive) {
            StrengthSlider(
                intensity = applied.intensity,
                onIntensityChange = onIntensityChange,
                modifier = Modifier.padding(horizontal = Spacing.md),
            )
        }
    }
}

/** "Strength 70%": how much of the look is applied. 0% is the untouched photo. */
@Composable
private fun StrengthSlider(
    intensity: Float,
    onIntensityChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val percent = (intensity * 100).roundToInt()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Glass.Surface, RoundedCornerShape(Spacing.lg))
            .padding(horizontal = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Strength",
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
        )
        Slider(
            value = intensity,
            onValueChange = onIntensityChange,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = FrameAccent,
                activeTrackColor = FrameAccent,
                inactiveTrackColor = Color.White.copy(alpha = 0.3f),
            ),
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = Spacing.xs)
                .semantics {
                    contentDescription = "Look strength"
                    stateDescription = "$percent percent"
                },
        )
        Text(
            text = "$percent%",
            style = MaterialTheme.typography.labelLarge,
            color = FrameAccent,
        )
    }
}

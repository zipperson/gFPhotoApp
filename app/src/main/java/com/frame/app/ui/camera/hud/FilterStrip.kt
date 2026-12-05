package com.frame.app.ui.camera.hud

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.frame.app.domain.model.AppliedFilter
import com.frame.app.domain.model.CustomLook
import com.frame.app.domain.model.PhotoFilter
import com.frame.app.ui.components.Glass
import com.frame.app.ui.components.GlassPill
import com.frame.app.ui.theme.FrameAccent
import com.frame.app.ui.theme.Sizes
import com.frame.app.ui.theme.Spacing
import kotlin.math.roundToInt

/**
 * A horizontally scrolling row of look chips: the built-in looks, then the
 * user's imported `.cube` looks, then an "Import .cube" chip. Under it, while a
 * look is on, a strength slider; for an imported look, a row to remove it and
 * (on Android 12 and older) a note that the live preview can't show it.
 *
 * The selected look is solid amber, like every other active control.
 */
@Composable
fun FilterStrip(
    applied: AppliedFilter,
    customLooks: List<CustomLook>,
    onSelect: (PhotoFilter) -> Unit,
    onSelectCustom: (CustomLook) -> Unit,
    onImport: () -> Unit,
    onRemoveCustom: (CustomLook) -> Unit,
    onIntensityChange: (Float) -> Unit,
    /** False on Android 12 and older, where imported looks can't be previewed live. */
    customPreviewSupported: Boolean,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    // Bring the selected look into view when the strip opens or the look changes.
    val selectedIndex = applied.custom?.let { PhotoFilter.entries.size + customLooks.indexOf(it) }
        ?: PhotoFilter.entries.indexOf(applied.filter)
    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0) listState.animateScrollToItem(selectedIndex)
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            items(PhotoFilter.entries) { filter ->
                LookChip(
                    label = filter.displayName,
                    selected = applied.custom == null && filter == applied.filter,
                    onClick = { onSelect(filter) },
                )
            }
            items(customLooks, key = { it.id }) { look ->
                LookChip(
                    label = look.name,
                    selected = applied.custom == look,
                    onClick = { onSelectCustom(look) },
                )
            }
            item {
                GlassPill(
                    onClick = onImport,
                    onClickLabel = "Import a look from a .cube file",
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(Sizes.iconSmall))
                    Text(text = "Import .cube", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        if (applied.hasLook) {
            StrengthSlider(
                intensity = applied.intensity,
                onIntensityChange = onIntensityChange,
                modifier = Modifier.padding(horizontal = Spacing.md),
            )
        }

        applied.custom?.let { look ->
            // Siyot's own looks can't be removed; their row only carries the preview note.
            if (!look.builtIn || !customPreviewSupported) {
                CustomLookRow(
                    look = look,
                    showPreviewNote = !customPreviewSupported,
                    onRemove = if (look.builtIn) null else ({ onRemoveCustom(look) }),
                    modifier = Modifier.padding(horizontal = Spacing.md),
                )
            }
        }
    }
}

@Composable
private fun LookChip(label: String, selected: Boolean, onClick: () -> Unit) {
    GlassPill(
        active = selected,
        onClick = onClick,
        onClickLabel = "Use $label look",
        modifier = Modifier.semantics { this.selected = selected },
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** For a LUT look: an optional preview note, and (imported looks only) a remove action. */
@Composable
private fun CustomLookRow(
    look: CustomLook,
    showPreviewNote: Boolean,
    onRemove: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Sizes.touchTarget)
            .background(Glass.Surface, RoundedCornerShape(Spacing.lg))
            .padding(start = Spacing.md, end = if (onRemove == null) Spacing.md else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (showPreviewNote) {
                "Preview needs Android 13. Your photo still gets the look."
            } else {
                look.name
            },
            style = MaterialTheme.typography.bodySmall,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onRemove != null) Box(
            modifier = Modifier
                .defaultMinSize(minWidth = Sizes.touchTarget, minHeight = Sizes.touchTarget)
                .clickable(role = Role.Button, onClickLabel = "Remove ${look.name}", onClick = onRemove)
                .padding(horizontal = Spacing.sm),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    tint = FrameAccent,
                    modifier = Modifier.size(Sizes.iconSmall),
                )
                Text(
                    text = "Remove",
                    style = MaterialTheme.typography.labelLarge,
                    color = FrameAccent,
                    modifier = Modifier.padding(start = Spacing.xxs),
                )
            }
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

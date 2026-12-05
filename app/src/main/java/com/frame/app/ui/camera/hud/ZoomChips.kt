package com.frame.app.ui.camera.hud

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.frame.app.platform.camera.ZoomPreset
import com.frame.app.platform.camera.ZoomPresets
import com.frame.app.ui.components.GlassPill
import com.frame.app.ui.theme.Sizes
import com.frame.app.ui.theme.Spacing

/**
 * The stock camera's zoom chips, for example ".5  1x  2x". Tapping one jumps to
 * that zoom (switching to the ultra-wide camera for .5 where needed). The chip
 * for the current zoom is lit, and shows the live value while you pinch.
 * Hidden when the camera has nothing to choose between.
 */
@Composable
fun ZoomChips(
    presets: List<ZoomPreset>,
    zoom: Float,
    onSelect: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (presets.size < 2) return
    val active = ZoomPresets.activeIndex(presets, zoom)

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        presets.forEachIndexed { index, preset ->
            val isActive = index == active
            val label = ZoomPresets.label(preset, isActive, zoom)
            GlassPill(
                active = isActive,
                onClick = { onSelect(preset.ratio) },
                onClickLabel = "Zoom to ${ZoomPresets.format(preset.ratio)}",
                contentPadding = PaddingValues(horizontal = Spacing.sm),
                modifier = Modifier
                    .defaultMinSize(minWidth = Sizes.touchTarget)
                    .semantics {
                        contentDescription = "Zoom $label"
                        stateDescription = if (isActive) "Selected" else "Not selected"
                    },
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
        }
    }
}

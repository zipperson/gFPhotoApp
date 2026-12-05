package com.frame.app.ui.camera.hud

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.frame.app.domain.model.CameraMode
import com.frame.app.domain.model.CompositionResult
import com.frame.app.domain.model.SelfTimer
import com.frame.app.platform.camera.ZoomPreset
import com.frame.app.ui.camera.LastPhotoThumbnail
import com.frame.app.ui.camera.ShutterButton
import com.frame.app.ui.components.GlassCircleButton
import com.frame.app.ui.components.GlassPill
import com.frame.app.ui.theme.FrameGreen
import com.frame.app.ui.theme.Sizes
import com.frame.app.ui.theme.Spacing

/**
 * The controls you use while shooting, within thumb reach.
 *
 * Portrait, bottom-up:
 *   1. thumbnail | shutter | flip camera
 *   2. GUIDED / GROUP / MINIMAL mode strip, with the timer at the left
 *   3. live status line (Guided and Group)
 *   4. zoom chips (.5  1x  2x)
 *
 * Landscape: a control rail down the right edge, where your thumb is (More,
 * flip, shutter, gallery, timer, top to bottom). The zoom chips, status line and
 * mode strip sit at the bottom centre of the preview area left of the rail.
 */
@Composable
fun CameraBottomBar(
    composition: CompositionResult,
    mode: CameraMode,
    onModeChange: (CameraMode) -> Unit,
    analysisEnabled: Boolean,
    onResumeAnalysis: () -> Unit,
    latestPhotoUri: String?,
    onOpenGallery: () -> Unit,
    shutterEnabled: Boolean,
    onCapture: () -> Unit,
    onFlipCamera: () -> Unit,
    timer: SelfTimer,
    onCycleTimer: () -> Unit,
    countingDown: Boolean,
    shotReady: Boolean,
    /** Faces in view (group mode); drives the "Looking for faces" and count text. */
    groupCount: Int,
    zoomPresets: List<ZoomPreset>,
    /** Zoom relative to the main camera, for the chips. */
    zoom: Float,
    onZoomPreset: (Float) -> Unit,
    landscape: Boolean,
    /** Opens the More sheet; only used in landscape, where More sits in the rail. */
    onOpenMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val status: @Composable () -> Unit = {
        StatusLine(
            composition = composition,
            mode = mode,
            analysisEnabled = analysisEnabled,
            onResumeAnalysis = onResumeAnalysis,
            groupCount = groupCount,
        )
    }
    val modeRow: @Composable () -> Unit = {
        ModeRow(
            mode = mode,
            onModeChange = onModeChange,
            timer = timer,
            onCycleTimer = onCycleTimer,
            countingDown = countingDown,
        )
    }
    val chips: @Composable () -> Unit = {
        ZoomChips(presets = zoomPresets, zoom = zoom, onSelect = onZoomPreset)
    }

    if (landscape) {
        LandscapeLayout(
            modifier = modifier,
            chips = chips,
            status = status,
            mode = mode,
            onModeChange = onModeChange,
            onOpenMore = onOpenMore,
            onFlipCamera = onFlipCamera,
            shutter = { Shutter(shutterEnabled, countingDown, shotReady, onCapture) },
            latestPhotoUri = latestPhotoUri,
            onOpenGallery = onOpenGallery,
            timer = timer,
            onCycleTimer = onCycleTimer,
            countingDown = countingDown,
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        chips()
        status()
        modeRow()

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            LastPhotoThumbnail(
                photoUri = latestPhotoUri,
                onClick = onOpenGallery,
                modifier = Modifier.align(Alignment.CenterStart),
            )
            Shutter(shutterEnabled, countingDown, shotReady, onCapture)
            GlassCircleButton(
                icon = Icons.Filled.Cameraswitch,
                contentDescription = "Switch camera",
                onClick = onFlipCamera,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }
    }
}

/**
 * Width of the landscape control rail: the 80dp shutter plus a 16dp margin
 * either side. The camera screen keeps its top bar and filter chips clear of it.
 */
val LandscapeRailWidth = Sizes.shutter + Spacing.md * 2

/**
 * Landscape: the rail on the right edge, top to bottom More, flip, shutter,
 * gallery, timer, with the shutter vertically centred. The bottom stack is
 * centred in the preview area to the left of the rail. Both stay inside the
 * safe area, so the nav bar or camera cutout on either side never covers them.
 */
@Composable
private fun LandscapeLayout(
    modifier: Modifier,
    chips: @Composable () -> Unit,
    status: @Composable () -> Unit,
    mode: CameraMode,
    onModeChange: (CameraMode) -> Unit,
    onOpenMore: () -> Unit,
    onFlipCamera: () -> Unit,
    shutter: @Composable () -> Unit,
    latestPhotoUri: String?,
    onOpenGallery: () -> Unit,
    timer: SelfTimer,
    onCycleTimer: () -> Unit,
    countingDown: Boolean,
) {
    Box(modifier = modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(end = LandscapeRailWidth, bottom = Spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            chips()
            status()
            ModeStrip(mode = mode, onSelect = onModeChange)
        }

        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(LandscapeRailWidth)
                .fillMaxHeight()
                .padding(vertical = Spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            GlassCircleButton(
                icon = Icons.Filled.MoreHoriz,
                contentDescription = "More settings",
                onClick = onOpenMore,
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                GlassCircleButton(
                    icon = Icons.Filled.Cameraswitch,
                    contentDescription = "Switch camera",
                    onClick = onFlipCamera,
                )
                shutter()
                LastPhotoThumbnail(photoUri = latestPhotoUri, onClick = onOpenGallery)
            }
            // Locked while a countdown runs; the slot keeps the shutter centred.
            if (countingDown) {
                Spacer(modifier = Modifier.size(Sizes.touchTarget))
            } else {
                TimerButton(timer = timer, onClick = onCycleTimer)
            }
        }
    }
}
@Composable
private fun Shutter(
    enabled: Boolean,
    countingDown: Boolean,
    shotReady: Boolean,
    onCapture: () -> Unit,
) {
    ShutterButton(
        enabled = enabled || countingDown,
        onCapture = onCapture,
        countingDown = countingDown,
        ringColor = if (shotReady) FrameGreen else Color.White,
    )
}

/** The live guidance line (Guided and Group only). */
@Composable
private fun StatusLine(
    composition: CompositionResult,
    mode: CameraMode,
    analysisEnabled: Boolean,
    onResumeAnalysis: () -> Unit,
    groupCount: Int,
) {
    if (mode == CameraMode.MINIMAL) return
    when {
        !analysisEnabled -> GuidancePausedPill(onResume = onResumeAnalysis)
        // Nothing to judge yet; say what we're waiting for.
        mode == CameraMode.GROUP && groupCount == 0 -> GlassPill {
            Text(text = "Looking for faces", style = MaterialTheme.typography.labelLarge)
        }
        else -> StatusPill(
            result = composition,
            peopleCount = if (mode == CameraMode.GROUP) groupCount else null,
        )
    }
}

/** GUIDED / GROUP / MINIMAL, with the self-timer at the left. */
@Composable
private fun ModeRow(
    mode: CameraMode,
    onModeChange: (CameraMode) -> Unit,
    timer: SelfTimer,
    onCycleTimer: () -> Unit,
    countingDown: Boolean,
) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        // Locked while a countdown runs.
        if (!countingDown) {
            TimerButton(
                timer = timer,
                onClick = onCycleTimer,
                modifier = Modifier.align(Alignment.CenterStart),
            )
        }
        ModeStrip(mode = mode, onSelect = onModeChange)
    }
}

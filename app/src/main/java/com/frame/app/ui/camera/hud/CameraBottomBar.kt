package com.frame.app.ui.camera.hud

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cameraswitch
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
import com.frame.app.ui.theme.FrameAccent
import com.frame.app.ui.theme.FrameGreen
import com.frame.app.ui.theme.Sizes
import com.frame.app.ui.theme.Spacing

/**
 * The controls you use while shooting, within thumb reach.
 *
 * Portrait, bottom-up:
 *   1. thumbnail | shutter | flip camera
 *   2. GUIDED / GROUP / MINIMAL mode strip, timer at the left, AI at the right
 *   3. live status line (Guided and Group)
 *   4. zoom chips (.5  1x  2x)
 *
 * Landscape: the shutter, thumbnail and flip button stack down the right edge
 * (where your thumb is), and the zoom chips, status line and mode strip sit in
 * the bottom centre of the preview.
 */
@Composable
fun CameraBottomBar(
    composition: CompositionResult,
    mode: CameraMode,
    onModeChange: (CameraMode) -> Unit,
    analysisEnabled: Boolean,
    onResumeAnalysis: () -> Unit,
    adviceActive: Boolean,
    onAiClick: () -> Unit,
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
            adviceActive = adviceActive,
            onAiClick = onAiClick,
            timer = timer,
            onCycleTimer = onCycleTimer,
            countingDown = countingDown,
        )
    }
    val chips: @Composable () -> Unit = {
        ZoomChips(presets = zoomPresets, zoom = zoom, onSelect = onZoomPreset)
    }

    if (landscape) {
        Box(modifier = modifier.systemBarsPadding().padding(Spacing.md)) {
            // Bottom-centre stack, kept clear of the control column on the right.
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(end = LANDSCAPE_PANEL_WIDTH + Spacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                chips()
                status()
                modeRow()
            }
            // Shutter, flip and thumbnail down the right edge.
            Column(
                modifier = Modifier.align(Alignment.CenterEnd),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                GlassCircleButton(
                    icon = Icons.Filled.Cameraswitch,
                    contentDescription = "Switch camera",
                    onClick = onFlipCamera,
                )
                Shutter(shutterEnabled, countingDown, shotReady, onCapture)
                LastPhotoThumbnail(photoUri = latestPhotoUri, onClick = onOpenGallery)
            }
        }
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

/** Width reserved for the landscape control column (shutter 80dp plus breathing room). */
private val LANDSCAPE_PANEL_WIDTH = Sizes.shutter + Spacing.md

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

/** GUIDED / GROUP / MINIMAL, with the timer at the left and the AI button at the right. */
@Composable
private fun ModeRow(
    mode: CameraMode,
    onModeChange: (CameraMode) -> Unit,
    adviceActive: Boolean,
    onAiClick: () -> Unit,
    timer: SelfTimer,
    onCycleTimer: () -> Unit,
    countingDown: Boolean,
) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        // Timer sits opposite the AI button; locked while a countdown runs.
        if (!countingDown) {
            TimerButton(
                timer = timer,
                onClick = onCycleTimer,
                modifier = Modifier.align(Alignment.CenterStart),
            )
        }
        ModeStrip(mode = mode, onSelect = onModeChange)
        // Minimal hides the AI button, except while advice is active, so an
        // on-screen AI target can always be reopened or cleared.
        if (mode != CameraMode.MINIMAL || adviceActive) {
            AiButton(
                active = adviceActive,
                onClick = onAiClick,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }
    }
}

/**
 * The single AI control. Idle: glass circle with an amber sparkle. When advice
 * is waiting: solid amber with a dark sparkle (the shape is the same, the fill
 * changes). Tapping always opens the advice or requests it; clearing lives
 * inside the advice sheet.
 */
@Composable
private fun AiButton(
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCircleButton(
        icon = Icons.Filled.AutoAwesome,
        contentDescription = if (active) "AI tip ready" else "Get AI advice",
        onClickLabel = if (active) "Open AI advice" else "Ask the AI photo coach. Uses 1 credit",
        onClick = onClick,
        modifier = modifier,
        active = active,
        tint = if (active) null else FrameAccent,
    )
}

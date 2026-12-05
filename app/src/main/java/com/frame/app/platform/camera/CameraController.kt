package com.frame.app.platform.camera

import com.frame.app.domain.model.AppliedFilter
import kotlinx.coroutines.flow.StateFlow

/**
 * Abstraction over the device camera. CameraX implements this in Task 3; the
 * rest of the app (ViewModel/UI) depends only on this interface so the camera
 * stack is swappable and the ViewModel is testable with a fake.
 *
 * Methods are deliberately high-level (lens, flash, zoom, focus, exposure,
 * capture) rather than exposing CameraX use cases, keeping the vendor API out
 * of the app's core.
 */
interface CameraController {

    /** Observable camera state (ready, bound lens, zoom, flash, ranges, errors). */
    val state: StateFlow<CameraState>

    /** Switch between front and rear lenses, rebinding use cases. */
    fun setLens(lens: CameraLens)

    /** Set flash behavior for still capture. */
    fun setFlashMode(mode: FlashMode)

    /** Toggle the torch (continuous light), where supported. */
    fun setTorch(enabled: Boolean)

    /** Set zoom as a ratio within the device's supported range. */
    fun setZoomRatio(ratio: Float)

    /** Set zoom as a linear 0f..1f value across the supported range. */
    fun setLinearZoom(value: Float)

    /**
     * Zoom to [effective], measured against the main camera (0.5 = twice as
     * wide, 2 = twice as close). Switches between the ultra-wide and main
     * cameras as needed, on phones where they are separate.
     */
    fun zoomTo(effective: Float)

    /** Tells the camera which way the screen is turned (a `Surface.ROTATION_*`). */
    fun setDisplayRotation(rotation: Int)

    /**
     * Trigger tap-to-focus/metering at a normalized preview coordinate.
     * (0f,0f) = top-left, (1f,1f) = bottom-right.
     */
    fun focusAt(x: Float, y: Float)

    /** Set exposure compensation as an index within the device's supported range. */
    fun setExposureIndex(index: Int)

    /**
     * Capture a still photo; result delivered via [onResult]. An active
     * [filter] is baked into the saved file before the result is reported.
     */
    fun capturePhoto(filter: AppliedFilter = AppliedFilter(), onResult: (CaptureResult) -> Unit)
}

enum class CameraLens { FRONT, BACK }

enum class FlashMode { OFF, ON, AUTO }

/** Outcome of a still capture. */
sealed interface CaptureResult {
    /**
     * Saved successfully; [uri] is a string form of the MediaStore content URI.
     * [filterFailed] is true when a filter was requested but could not be
     * applied, so the photo was saved unfiltered.
     */
    data class Success(val uri: String, val filterFailed: Boolean = false) : CaptureResult
    data class Failure(val message: String, val cause: Throwable? = null) : CaptureResult
}

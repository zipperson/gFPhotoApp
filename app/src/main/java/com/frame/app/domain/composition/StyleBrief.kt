package com.frame.app.domain.composition

import com.frame.app.domain.model.PhotoStyle

/**
 * A concise, natural-language brief describing how a [PhotoStyle] should be
 * framed, derived from the same [CompositionThresholds] the rule engine uses.
 * Fed to the AI so its advice + suggested target follow the chosen style rather
 * than generic portraiture — keeping AI and rule guidance consistent.
 */
fun PhotoStyle.toBrief(): String {
    // Overhead shots have their own rules: the person-framing numbers don't apply.
    if (this == PhotoStyle.TOP_DOWN) {
        return "This is a top-down (flat lay) shot taken straight above with the phone " +
            "held flat and parallel to the surface. The main subject or arrangement " +
            "should be centered or deliberately balanced with even margins. Watch for " +
            "the photographer's shadow, uneven light, and clutter at the edges. " +
            "The target box is the area the arrangement should fill."
    }
    val t = toThresholds()
    val placement = when {
        t.thirdsTolerance <= 0f -> "Place the subject centered (symmetrical)."
        else -> "Place the subject off-center on a vertical third."
    }
    val vertical = when {
        t.preferLowSubject && t.idealVerticalCenter >= 0.65f ->
            "Position them low in the frame with lots of space above (low-angle look)."
        t.preferLowSubject ->
            "Position them a bit below center with generous headroom."
        else ->
            "Keep headroom moderate."
    }
    val size = "Target subject size: roughly ${(t.sizeIdealMin * 100).toInt()}-" +
        "${(t.sizeIdealMax * 100).toInt()}% of the frame height."
    return "$placement $vertical $size"
}

package com.frame.app.platform.cloud

import com.frame.app.domain.credits.CreditBalance
import com.frame.app.domain.scene.SceneAnalysisResult
import com.frame.app.domain.scene.SceneContext

/**
 * Pure translation between the app's types and the plain maps that Firebase
 * callable functions send and receive. Kept free of Firebase classes so the
 * contract with the server is unit-testable.
 */
object CloudMapping {

    /** Reads a balance out of the server's `{free, subscription, ...}` object. */
    fun parseBalance(data: Any?): CreditBalance? {
        val map = data as? Map<*, *> ?: return null
        val free = (map["free"] as? Number)?.toInt() ?: return null
        val subscription = (map["subscription"] as? Number)?.toInt() ?: return null
        return CreditBalance(
            free = free,
            subscription = subscription,
            subscriptionEndsAtMs = (map["subscriptionEndsAtMs"] as? Number)?.toLong(),
            planId = (map["planId"] as? String)?.takeIf { it.isNotBlank() },
        )
    }

    /** The request body for the `analyzeScene` function. */
    fun analyzeRequest(base64Jpeg: String, context: SceneContext): Map<String, Any> =
        buildMap {
            put("image", base64Jpeg)
            put("styleName", context.styleName)
            put("styleTagline", context.styleTagline)
            put("ruleSummary", context.ruleSummary)
            put("styleBrief", context.styleBrief)
            context.groupSize?.let { put("groupSize", it) }
        }

    /**
     * Maps a Firebase Functions error code name (for example "RESOURCE_EXHAUSTED")
     * to what the user should see or do.
     */
    fun errorFor(codeName: String?, message: String?): SceneAnalysisResult = when (codeName) {
        // The server uses this when the balance can't cover the request.
        "RESOURCE_EXHAUSTED" -> SceneAnalysisResult.OutOfCredits
        "UNAVAILABLE", "DEADLINE_EXCEEDED" -> SceneAnalysisResult.Offline
        "UNAUTHENTICATED", "PERMISSION_DENIED", "FAILED_PRECONDITION" ->
            SceneAnalysisResult.Unavailable(
                "Couldn't verify this device with the AI service. Update the app from Google Play and try again."
            )
        "INVALID_ARGUMENT" -> SceneAnalysisResult.Error("That photo couldn't be sent. Try again.")
        else -> SceneAnalysisResult.Error(
            message?.takeIf { it.isNotBlank() } ?: "Something went wrong. Try again."
        )
    }
}

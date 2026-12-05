package com.frame.app.platform.cloud

import android.content.Context
import com.frame.app.domain.credits.BackendResult
import com.frame.app.domain.credits.CreditBalance
import com.frame.app.domain.credits.CreditsBackend
import com.frame.app.domain.scene.SceneAnalysisResult
import com.frame.app.domain.scene.SceneAnalyzer
import com.frame.app.domain.scene.SceneContext
import com.frame.app.platform.scene.OpenAiResponseParser
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.IOException
import java.util.Base64
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Talks to Siyot's Firebase backend. One class, two roles:
 *  - [SceneAnalyzer]: sends the frame to the `analyzeScene` function, which holds
 *    the OpenAI key, spends one credit and calls OpenAI.
 *  - [CreditsBackend]: reads the balance and redeems Google Play purchases.
 *
 * The device signs in anonymously (no account, no sign-up screen); that id is
 * what the server ties credits to. App Check (Play Integrity) proves the calls
 * come from the real app. If Firebase isn't configured in this build, every call
 * reports AI as unavailable rather than crashing.
 */
class FirebaseAiBackend(
    private val context: Context,
    private val parser: OpenAiResponseParser = OpenAiResponseParser(),
) : SceneAnalyzer, CreditsBackend {

    private val isConfigured: Boolean
        get() = FirebaseApp.getApps(context).isNotEmpty()

    private val functions: FirebaseFunctions by lazy {
        FirebaseFunctions.getInstance(REGION)
    }

    override suspend fun analyze(jpegBytes: ByteArray, context: SceneContext): SceneAnalysisResult {
        if (!isConfigured) return NOT_CONFIGURED
        return try {
            signInIfNeeded()
            val base64 = Base64.getEncoder().encodeToString(jpegBytes)
            val data = call("analyzeScene", CloudMapping.analyzeRequest(base64, context))
            val map = data as? Map<*, *> ?: return SceneAnalysisResult.Error("Couldn't read the AI response.")
            val advice = (map["raw"] as? String)?.let { parser.parse(it) }
                ?: return SceneAnalysisResult.Error("Couldn't read the AI response.")
            SceneAnalysisResult.Success(
                advice = advice,
                balance = CloudMapping.parseBalance(map["balance"]),
            )
        } catch (e: FirebaseFunctionsException) {
            CloudMapping.errorFor(e.code.name, e.message)
        } catch (e: IOException) {
            SceneAnalysisResult.Offline
        } catch (e: Exception) {
            SceneAnalysisResult.Error(e.message ?: "Unexpected error")
        }
    }

    override suspend fun balance(): BackendResult<CreditBalance> = guarded {
        CloudMapping.parseBalance(call("getBalance", emptyMap<String, Any>()))
    }

    override suspend fun redeemPurchase(purchaseToken: String): BackendResult<CreditBalance> = guarded {
        CloudMapping.parseBalance(call("redeemPurchase", mapOf("purchaseToken" to purchaseToken)))
    }

    /** Runs a call that returns a balance and maps failures to [BackendResult]. */
    private suspend fun guarded(block: suspend () -> CreditBalance?): BackendResult<CreditBalance> {
        if (!isConfigured) return BackendResult.Failure(NOT_CONFIGURED.message)
        return try {
            signInIfNeeded()
            block()?.let { BackendResult.Ok(it) }
                ?: BackendResult.Failure("Couldn't read your credits.")
        } catch (e: FirebaseFunctionsException) {
            when (e.code) {
                FirebaseFunctionsException.Code.UNAVAILABLE,
                FirebaseFunctionsException.Code.DEADLINE_EXCEEDED -> BackendResult.Offline
                else -> BackendResult.Failure(e.message ?: "Couldn't reach the credits service.")
            }
        } catch (e: IOException) {
            BackendResult.Offline
        } catch (e: Exception) {
            BackendResult.Failure(e.message ?: "Unexpected error")
        }
    }

    private suspend fun call(name: String, payload: Any): Any? =
        functions.getHttpsCallable(name).call(payload).await().data

    private suspend fun signInIfNeeded() {
        val auth = FirebaseAuth.getInstance()
        if (auth.currentUser == null) auth.signInAnonymously().await()
    }

    private companion object {
        /** Must match the region the functions are deployed to. */
        const val REGION = "asia-southeast1"

        val NOT_CONFIGURED = SceneAnalysisResult.Unavailable(
            "AI coaching isn't available in this build."
        )
    }
}

/** Bridges a Play Services [Task] to a suspending call (no extra dependency). */
private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
    addOnCanceledListener { cont.cancel() }
}

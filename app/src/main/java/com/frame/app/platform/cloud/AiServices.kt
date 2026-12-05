package com.frame.app.platform.cloud

import android.content.Context
import com.frame.app.domain.credits.CreditsRepository
import com.frame.app.platform.billing.PlayBillingManager

/**
 * App-wide holder for the AI backend and the credits state, so the camera
 * screen, the AI sheet and the paywall all see the same balance. Created lazily
 * on first use.
 */
class AiServices private constructor(context: Context) {
    val backend = FirebaseAiBackend(context.applicationContext)
    val credits = CreditsRepository(backend)
    val billing by lazy { PlayBillingManager(context.applicationContext) }

    companion object {
        @Volatile
        private var instance: AiServices? = null

        fun get(context: Context): AiServices =
            instance ?: synchronized(this) {
                instance ?: AiServices(context.applicationContext).also { instance = it }
            }
    }
}

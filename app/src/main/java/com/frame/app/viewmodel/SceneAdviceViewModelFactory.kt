package com.frame.app.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.frame.app.platform.cloud.AiServices
import com.frame.app.platform.net.Connectivity

/**
 * Builds [SceneAdviceViewModel] with the Firebase-backed analyzer (the server
 * spends the credit and holds the OpenAI key), a connectivity check, and the
 * camera's frame-capture function supplied by the caller (it owns the controller).
 */
class SceneAdviceViewModelFactory(
    appContext: Context,
    private val captureFrame: suspend () -> ByteArray?,
) : ViewModelProvider.Factory {

    private val services = AiServices.get(appContext)
    private val onlineCheck: () -> Boolean = { Connectivity.isOnline(appContext) }

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(SceneAdviceViewModel::class.java)) {
            "Unknown ViewModel class: ${modelClass.name}"
        }
        return SceneAdviceViewModel(
            analyzer = services.backend,
            captureFrame = captureFrame,
            isOnline = onlineCheck,
            mayHaveCredits = { services.credits.mayHaveCredits() },
            onBalance = { services.credits.onServerBalance(it) },
        ) as T
    }
}

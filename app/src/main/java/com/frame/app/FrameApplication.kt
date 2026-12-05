package com.frame.app

import android.app.Application

/**
 * Application entry point. A deliberately thin composition root; app-wide
 * services (camera, pose, storage, AI backend) are created where they're used.
 */
class FrameApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Must happen before the first Firebase call (the AI backend's first use).
        AppCheckInstaller.install(this)
    }
}

package com.frame.app

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * Debug builds use the App Check debug provider: it prints a debug token to
 * Logcat (filter "DebugAppCheckProvider") that you register once in the Firebase
 * console under App Check > Apps > Manage debug tokens. Play Integrity doesn't
 * work for sideloaded debug builds.
 */
object AppCheckInstaller {
    fun install(context: Context) {
        if (FirebaseApp.getApps(context).isEmpty()) return // Firebase not configured
        FirebaseAppCheck.getInstance()
            .installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
    }
}

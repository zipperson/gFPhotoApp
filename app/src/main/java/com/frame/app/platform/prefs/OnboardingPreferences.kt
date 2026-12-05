package com.frame.app.platform.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.onboardingDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "siyot_onboarding",
)

/** Remembers one-time onboarding moments, such as the guide-colours hint. */
class OnboardingPreferences(private val context: Context) {

    /** True once the user has dismissed (or acted on) the guide hint. */
    val guideHintSeen: Flow<Boolean> = context.onboardingDataStore.data.map { it[KEY_GUIDE_HINT] == true }

    suspend fun markGuideHintSeen() {
        context.onboardingDataStore.edit { it[KEY_GUIDE_HINT] = true }
    }

    private companion object {
        val KEY_GUIDE_HINT = booleanPreferencesKey("guide_hint_seen")
    }
}

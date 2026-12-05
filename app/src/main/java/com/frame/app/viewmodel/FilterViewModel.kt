package com.frame.app.viewmodel

import androidx.lifecycle.ViewModel
import com.frame.app.domain.model.AppliedFilter
import com.frame.app.domain.model.PhotoFilter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Holds the selected look and how strongly it is applied. Lives in a ViewModel
 * (not screen state) so the choice survives a trip to the gallery and back. It
 * is not persisted: the app opens on the Original look.
 *
 * The strength is remembered while you try different looks, so picking another
 * look keeps the strength you settled on.
 */
class FilterViewModel : ViewModel() {
    private val _applied = MutableStateFlow(AppliedFilter())
    val applied: StateFlow<AppliedFilter> = _applied.asStateFlow()

    fun setFilter(filter: PhotoFilter) {
        _applied.update { it.copy(filter = filter) }
    }

    fun setIntensity(intensity: Float) {
        _applied.update { it.copy(intensity = intensity.coerceIn(0f, 1f)) }
    }
}

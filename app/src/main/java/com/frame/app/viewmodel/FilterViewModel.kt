package com.frame.app.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.frame.app.domain.model.AppliedFilter
import com.frame.app.domain.model.CustomLook
import com.frame.app.domain.model.PhotoFilter
import com.frame.app.domain.model.SignatureLooks
import com.frame.app.platform.filter.CustomLookStore
import com.frame.app.platform.filter.ImportResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Holds the selected look (built-in or imported) and how strongly it is
 * applied, plus the user's imported `.cube` looks. Lives in a ViewModel so the
 * choice survives a trip to the gallery and back. The selection isn't persisted
 * (the app opens on Original), but imported looks are, as files.
 *
 * The strength is remembered while you try different looks, so picking another
 * look keeps the strength you settled on.
 */
class FilterViewModel(private val store: CustomLookStore) : ViewModel() {

    private val _applied = MutableStateFlow(AppliedFilter())
    val applied: StateFlow<AppliedFilter> = _applied.asStateFlow()

    private val _looks = MutableStateFlow<List<CustomLook>>(emptyList())
    val looks: StateFlow<List<CustomLook>> = _looks.asStateFlow()

    /** A one-off line for the user (import result, errors). Cleared by [messageShown]. */
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        viewModelScope.launch {
            // Siyot's own looks first, then the user's imports.
            val signature = withContext(Dispatchers.Default) { SignatureLooks.build() }
            _looks.value = signature + store.loadAll()
        }
    }

    fun setFilter(filter: PhotoFilter) {
        _applied.update { it.copy(filter = filter, custom = null) }
    }

    fun setCustom(look: CustomLook) {
        _applied.update { it.copy(filter = PhotoFilter.NONE, custom = look) }
    }

    fun setIntensity(intensity: Float) {
        _applied.update { it.copy(intensity = intensity.coerceIn(0f, 1f)) }
    }

    /** Imports a `.cube` file the user picked, and selects it if it worked. */
    fun importLook(uri: Uri) {
        viewModelScope.launch {
            when (val result = store.import(uri)) {
                is ImportResult.Ok -> {
                    _looks.update { it + result.look }
                    setCustom(result.look)
                    _message.value = "Added \"${result.look.name}\""
                }
                is ImportResult.Error -> _message.value = result.message
            }
        }
    }

    fun removeLook(look: CustomLook) {
        if (look.builtIn) return
        viewModelScope.launch {
            store.delete(look)
            _looks.update { list -> list.filterNot { it == look } }
            if (_applied.value.custom == look) setFilter(PhotoFilter.NONE)
            _message.value = "Removed \"${look.name}\""
        }
    }

    fun messageShown() {
        _message.value = null
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(FilterViewModel::class.java))
            return FilterViewModel(CustomLookStore(context.applicationContext)) as T
        }
    }
}

package com.frame.app.viewmodel

import android.app.Activity
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.frame.app.domain.support.TipJar
import com.frame.app.domain.support.TipOffer
import com.frame.app.platform.billing.TipEvent
import com.frame.app.platform.billing.TipJarBilling
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the support page shows. */
data class TipJarUiState(
    val offers: List<TipOffer> = emptyList(),
    val loading: Boolean = true,
    /** Set after a tip goes through; the page shows a thank-you. */
    val thankYou: String? = null,
    /** A one-off line (pending payment, errors). Cleared by [TipJarViewModel.messageShown]. */
    val message: String? = null,
)

/**
 * Runs the tip jar: loads the tips Google Play sells, starts a purchase, and
 * consumes each paid tip (so it isn't refunded and the person can tip again).
 * On start it also finishes any tip left unconsumed by an earlier session.
 */
class TipJarViewModel(private val billing: TipJarBilling) : ViewModel() {

    private val _state = MutableStateFlow(TipJarUiState())
    val state: StateFlow<TipJarUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { billing.events.collect { handle(it) } }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            val offers = billing.loadTips()
            _state.update { it.copy(offers = offers, loading = false) }
            billing.unconsumedTips().forEach { billing.consume(it) }
        }
    }

    fun tip(activity: Activity, offer: TipOffer) {
        _state.update { it.copy(thankYou = null) }
        billing.launch(activity, offer)
    }

    fun messageShown() {
        _state.update { it.copy(message = null) }
    }

    private suspend fun handle(event: TipEvent) {
        when (event) {
            is TipEvent.Paid -> {
                billing.consume(event.purchase)
                _state.update { it.copy(thankYou = TipJar.thankYou(event.tip)) }
            }
            TipEvent.Cancelled -> Unit
            TipEvent.Pending -> _state.update { it.copy(message = TipJar.PENDING) }
            is TipEvent.Failed -> _state.update { it.copy(message = event.message) }
        }
    }

    override fun onCleared() {
        billing.close()
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(TipJarViewModel::class.java))
            return TipJarViewModel(TipJarBilling(context.applicationContext)) as T
        }
    }
}

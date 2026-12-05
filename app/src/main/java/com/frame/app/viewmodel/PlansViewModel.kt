package com.frame.app.viewmodel

import android.app.Activity
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.android.billingclient.api.Purchase
import com.frame.app.domain.credits.BackendResult
import com.frame.app.domain.credits.CreditBalance
import com.frame.app.domain.credits.CreditsRepository
import com.frame.app.platform.billing.PlanOffer
import com.frame.app.platform.billing.PlayBillingManager
import com.frame.app.platform.billing.PurchaseEvent
import com.frame.app.platform.cloud.AiServices
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the plans sheet shows. */
data class PlansUiState(
    val offers: List<PlanOffer> = emptyList(),
    val loading: Boolean = true,
    /** Work in progress after a purchase: verifying it with the server. */
    val busy: Boolean = false,
    /** A one-off line for the user ("Plan active", errors). Cleared by [PlansViewModel.messageShown]. */
    val message: String? = null,
)

/**
 * Connects Google Play purchases to credits.
 *
 * Flow: the user buys a plan in Google Play's sheet -> we send the purchase
 * token to the server -> the server verifies it with Google and grants the
 * plan's credits -> only then do we acknowledge the purchase to Google. If the
 * server step can't finish (offline), the purchase stays unacknowledged and is
 * retried the next time the app starts, well inside Google's three-day window.
 */
class PlansViewModel(
    private val billing: PlayBillingManager,
    private val credits: CreditsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(PlansUiState())
    val state: StateFlow<PlansUiState> = _state.asStateFlow()

    /** The balance the whole app sees. Null until the first successful read. */
    val balance: StateFlow<CreditBalance?> = credits.balance

    /** The purchase token of the plan the user currently holds, for upgrades and downgrades. */
    private var currentToken: String? = null

    init {
        viewModelScope.launch {
            billing.events.collect { handle(it) }
        }
        refresh()
    }

    /** Reloads the balance, the plans on sale, and any purchase that still needs redeeming. */
    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            credits.refresh()
            val offers = billing.loadPlans()
            _state.update { it.copy(offers = offers, loading = false) }
            restorePurchases()
        }
    }

    /** Re-redeems purchases Google says the user owns (reinstall, or an earlier failed redeem). */
    private suspend fun restorePurchases() {
        val owned = billing.ownedPurchases()
        currentToken = owned.firstOrNull()?.purchaseToken
        owned.forEach { redeem(it, announce = false) }
    }

    fun purchase(activity: Activity, offer: PlanOffer) {
        billing.launchPurchase(
            activity = activity,
            offer = offer,
            currentPlan = balance.value?.plan,
            currentPurchaseToken = currentToken,
        )
    }

    fun messageShown() {
        _state.update { it.copy(message = null) }
    }

    private suspend fun handle(event: PurchaseEvent) {
        when (event) {
            is PurchaseEvent.Purchased -> redeem(event.purchase, announce = true)
            PurchaseEvent.Cancelled -> Unit
            PurchaseEvent.Pending -> say("Your payment is pending. Your credits arrive as soon as it clears.")
            is PurchaseEvent.Failed -> say(event.message)
        }
    }

    private suspend fun redeem(purchase: Purchase, announce: Boolean) {
        _state.update { it.copy(busy = true) }
        when (val result = credits.redeem(purchase.purchaseToken)) {
            is BackendResult.Ok -> {
                currentToken = purchase.purchaseToken
                billing.acknowledge(purchase)
                if (announce) say("You're all set. ${result.value.total} credits ready.")
            }
            BackendResult.Offline -> if (announce) {
                say("Your payment went through. We'll add your credits when you're back online.")
            }
            is BackendResult.Failure -> if (announce) {
                say("Your payment went through, but we couldn't add credits yet. Reopen the app to retry.")
            }
        }
        _state.update { it.copy(busy = false) }
    }

    private fun say(text: String) {
        _state.update { it.copy(message = text) }
    }

    class Factory(context: Context) : ViewModelProvider.Factory {
        private val services = AiServices.get(context)

        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(PlansViewModel::class.java))
            return PlansViewModel(services.billing, services.credits) as T
        }
    }
}

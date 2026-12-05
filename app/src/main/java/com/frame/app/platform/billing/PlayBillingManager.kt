package com.frame.app.platform.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.frame.app.domain.credits.CreditPlan
import com.frame.app.domain.credits.SUBSCRIPTION_PRODUCT_ID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** A plan Google Play can sell right now, with the price it will charge. */
data class PlanOffer(
    val plan: CreditPlan,
    /** Localised price from Google Play, for example "₱99.00". */
    val formattedPrice: String,
    internal val details: ProductDetails,
    internal val offerToken: String,
)

/** What happened after the user went through the Play purchase sheet. */
sealed interface PurchaseEvent {
    /** A purchase completed (or was restored) and needs redeeming with the server. */
    data class Purchased(val purchase: Purchase) : PurchaseEvent
    data object Cancelled : PurchaseEvent
    /** Purchase is waiting on a slow payment method; credits come once it clears. */
    data object Pending : PurchaseEvent
    data class Failed(val message: String) : PurchaseEvent
}

/**
 * Thin wrapper over Google Play Billing for Siyot's single subscription
 * ([SUBSCRIPTION_PRODUCT_ID]) and its four base plans.
 *
 * It only talks to Google Play. Turning a purchase into credits is the server's
 * job: the caller redeems each [PurchaseEvent.Purchased] with the backend and,
 * once that succeeds, calls [acknowledge] (Google refunds purchases that are not
 * acknowledged within three days).
 */
class PlayBillingManager(context: Context) {

    private val _events = MutableSharedFlow<PurchaseEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<PurchaseEvent> = _events.asSharedFlow()

    private val client: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(PurchasesUpdatedListener { result, purchases -> onPurchasesUpdated(result, purchases) })
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    /** Connects if needed. @return true when Google Play billing is usable. */
    private suspend fun ensureConnected(): Boolean {
        if (client.isReady) return true
        val done = CompletableDeferred<Boolean>()
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                done.complete(result.responseCode == BillingClient.BillingResponseCode.OK)
            }

            override fun onBillingServiceDisconnected() {
                // Auto reconnection is enabled; the next call connects again.
            }
        })
        return done.await()
    }

    /** The plans Google Play can sell, cheapest first. Empty if billing isn't available. */
    suspend fun loadPlans(): List<PlanOffer> {
        if (!ensureConnected()) return emptyList()
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(SUBSCRIPTION_PRODUCT_ID)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build()
                )
            )
            .build()
        val result = client.queryProductDetails(params)
        if (result.billingResult.responseCode != BillingClient.BillingResponseCode.OK) return emptyList()
        val details = result.productDetailsList?.firstOrNull() ?: return emptyList()

        return details.subscriptionOfferDetails.orEmpty().mapNotNull { offer ->
            // One base plan per tier; skip trial or promo offers so the price is the plan price.
            if (offer.offerId != null) return@mapNotNull null
            val plan = CreditPlan.fromBasePlanId(offer.basePlanId) ?: return@mapNotNull null
            // The recurring phase is last.
            val price = offer.pricingPhases.pricingPhaseList.lastOrNull()?.formattedPrice
                ?: return@mapNotNull null
            PlanOffer(plan, price, details, offer.offerToken)
        }.sortedBy { it.plan.pricePesos }
    }

    /**
     * Opens Google Play's purchase sheet. If the user already has a plan
     * ([currentPurchaseToken]), the new one replaces it: upgrades take effect now
     * at the full new price, downgrades at the next renewal.
     */
    fun launchPurchase(
        activity: Activity,
        offer: PlanOffer,
        currentPlan: CreditPlan? = null,
        currentPurchaseToken: String? = null,
    ) {
        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(offer.details)
            .setOfferToken(offer.offerToken)
            .build()
        val flow = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))

        if (currentPurchaseToken != null && currentPlan != null && currentPlan != offer.plan) {
            val mode = if (offer.plan.pricePesos > currentPlan.pricePesos) {
                BillingFlowParams.SubscriptionUpdateParams.ReplacementMode.CHARGE_FULL_PRICE
            } else {
                BillingFlowParams.SubscriptionUpdateParams.ReplacementMode.DEFERRED
            }
            flow.setSubscriptionUpdateParams(
                BillingFlowParams.SubscriptionUpdateParams.newBuilder()
                    .setOldPurchaseToken(currentPurchaseToken)
                    .setSubscriptionReplacementMode(mode)
                    .build()
            )
        }

        val result = client.launchBillingFlow(activity, flow.build())
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _events.tryEmit(PurchaseEvent.Failed(messageFor(result)))
        }
    }

    /** Purchases the user already owns, for restoring after a reinstall. */
    suspend fun ownedPurchases(): List<Purchase> {
        if (!ensureConnected()) return emptyList()
        val result = client.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
        )
        if (result.billingResult.responseCode != BillingClient.BillingResponseCode.OK) return emptyList()
        return result.purchasesList.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
    }

    /** Confirms to Google that the user got what they paid for. Safe to repeat. */
    suspend fun acknowledge(purchase: Purchase) {
        if (purchase.isAcknowledged) return
        if (!ensureConnected()) return
        client.acknowledgePurchase(
            AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()
        )
    }

    private fun onPurchasesUpdated(result: BillingResult, purchases: List<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> purchases.orEmpty().forEach { purchase ->
                when (purchase.purchaseState) {
                    Purchase.PurchaseState.PURCHASED -> _events.tryEmit(PurchaseEvent.Purchased(purchase))
                    Purchase.PurchaseState.PENDING -> _events.tryEmit(PurchaseEvent.Pending)
                    else -> Unit
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> _events.tryEmit(PurchaseEvent.Cancelled)
            else -> _events.tryEmit(PurchaseEvent.Failed(messageFor(result)))
        }
    }

    private fun messageFor(result: BillingResult): String = when (result.responseCode) {
        BillingClient.BillingResponseCode.BILLING_UNAVAILABLE,
        BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
        BillingClient.BillingResponseCode.SERVICE_DISCONNECTED ->
            "Google Play isn't available right now. Try again in a moment."
        BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED ->
            "You already have this plan."
        BillingClient.BillingResponseCode.NETWORK_ERROR ->
            "No connection. Check your internet and try again."
        else -> "The purchase couldn't be completed. You weren't charged."
    }

    /** Release the connection. Call when the owner is permanently done with it. */
    fun close() {
        if (client.isReady) client.endConnection()
    }
}

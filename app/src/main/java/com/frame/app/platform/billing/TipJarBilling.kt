package com.frame.app.platform.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.consumePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.frame.app.domain.support.Tip
import com.frame.app.domain.support.TipJar
import com.frame.app.domain.support.TipOffer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** What happened after the user went through Google Play's purchase sheet. */
sealed interface TipEvent {
    /** Paid. The caller consumes it (see [TipJarBilling.consume]) and says thanks. */
    data class Paid(val purchase: Purchase, val tip: Tip?) : TipEvent
    data object Cancelled : TipEvent
    /** Waiting on a slow payment method; Google Play finishes it later. */
    data object Pending : TipEvent
    data class Failed(val message: String) : TipEvent
}

/**
 * Thin wrapper over Google Play Billing for the tip jar's one-time products.
 *
 * Tips are "consumables": once paid, [consume] tells Google the tip was
 * delivered (there's nothing to deliver, it's a thank-you) and lets the same
 * person tip again. A purchase that is never consumed or acknowledged is
 * refunded by Google after three days, so [unconsumedTips] is checked on every
 * start to finish any tip whose app was closed mid-purchase.
 *
 * No server is needed: a tip grants nothing, so there's nothing to verify.
 */
class TipJarBilling(context: Context) {

    private val _events = MutableSharedFlow<TipEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<TipEvent> = _events.asSharedFlow()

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
                // Auto reconnection is on; the next call connects again.
            }
        })
        return done.await()
    }

    /** The tips Google Play can sell, cheapest first. Empty if billing isn't available. */
    suspend fun loadTips(): List<TipOffer> {
        if (!ensureConnected()) return emptyList()
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                Tip.productIds.map { id ->
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(id)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                }
            )
            .build()
        val result = client.queryProductDetails(params)
        if (result.billingResult.responseCode != BillingClient.BillingResponseCode.OK) return emptyList()

        val offers = result.productDetailsList.orEmpty().mapNotNull { details ->
            val tip = Tip.fromProductId(details.productId) ?: return@mapNotNull null
            val price = details.oneTimePurchaseOfferDetails ?: return@mapNotNull null
            TipOffer(tip, price.formattedPrice, price.priceAmountMicros, handle = details)
        }
        return TipJar.sorted(offers)
    }

    /** Opens Google Play's purchase sheet for [offer]. */
    fun launch(activity: Activity, offer: TipOffer) {
        val details = offer.handle as? ProductDetails
        if (details == null) {
            _events.tryEmit(TipEvent.Failed("That tip isn't available right now."))
            return
        }
        val flow = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(details).build())
            )
            .build()
        val result = client.launchBillingFlow(activity, flow)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _events.tryEmit(TipEvent.Failed(messageFor(result)))
        }
    }

    /** Paid tips that were never consumed (the app closed mid-purchase, say). */
    suspend fun unconsumedTips(): List<Purchase> {
        if (!ensureConnected()) return emptyList()
        val result = client.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        )
        if (result.billingResult.responseCode != BillingClient.BillingResponseCode.OK) return emptyList()
        return result.purchasesList.filter {
            it.purchaseState == Purchase.PurchaseState.PURCHASED &&
                it.products.any { id -> Tip.fromProductId(id) != null }
        }
    }

    /** Marks a paid tip as delivered so Google keeps the payment and allows another tip. */
    suspend fun consume(purchase: Purchase): Boolean {
        if (!ensureConnected()) return false
        val result = client.consumePurchase(
            ConsumeParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()
        )
        return result.billingResult.responseCode == BillingClient.BillingResponseCode.OK
    }

    private fun onPurchasesUpdated(result: BillingResult, purchases: List<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> purchases.orEmpty().forEach { purchase ->
                when (purchase.purchaseState) {
                    Purchase.PurchaseState.PURCHASED -> _events.tryEmit(
                        TipEvent.Paid(purchase, purchase.products.firstNotNullOfOrNull { Tip.fromProductId(it) })
                    )
                    Purchase.PurchaseState.PENDING -> _events.tryEmit(TipEvent.Pending)
                    else -> Unit
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> _events.tryEmit(TipEvent.Cancelled)
            else -> _events.tryEmit(TipEvent.Failed(messageFor(result)))
        }
    }

    private fun messageFor(result: BillingResult): String = when (result.responseCode) {
        BillingClient.BillingResponseCode.BILLING_UNAVAILABLE,
        BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
        BillingClient.BillingResponseCode.SERVICE_DISCONNECTED ->
            "Google Play isn't available right now. Try again in a moment."
        BillingClient.BillingResponseCode.NETWORK_ERROR ->
            "No connection. Check your internet and try again."
        BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED ->
            "A previous tip is still being processed. Try again in a moment."
        else -> "The tip didn't go through. You weren't charged."
    }

    fun close() {
        if (client.isReady) client.endConnection()
    }
}

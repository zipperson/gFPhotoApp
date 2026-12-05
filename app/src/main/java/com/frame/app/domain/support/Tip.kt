package com.frame.app.domain.support

/**
 * The tip jar. Siyot is free; a tip is an optional thank-you that unlocks
 * nothing. Each tip is a Google Play one-time "consumable" product, so the same
 * person can tip again later.
 *
 * [productId] must match a one-time product in the Play Console (Monetize >
 * In-app products). Prices are set there, not here; the app always shows the
 * price Google Play returns.
 */
enum class Tip(val productId: String, val title: String, val blurb: String) {
    SMALL("siyot_tip_small", "Small tip", "A quick thank-you"),
    MEDIUM("siyot_tip_medium", "Buy me a coffee", "Keeps the late nights going"),
    LARGE("siyot_tip_large", "Big thanks", "Helps fund new styles and fixes");

    companion object {
        fun fromProductId(id: String): Tip? = entries.firstOrNull { it.productId == id }
        val productIds: List<String> get() = entries.map { it.productId }
    }
}

/**
 * A tip Google Play can sell right now.
 *
 * @param formattedPrice the price as Google Play shows it, in the buyer's currency
 * @param priceMicros the price in millionths, for ordering cheapest first
 * @param handle opaque billing data needed to start the purchase (null in tests)
 */
data class TipOffer(
    val tip: Tip,
    val formattedPrice: String,
    val priceMicros: Long,
    val handle: Any? = null,
)

/** Pure rules for the tip jar, kept apart from Google Play so they're unit tested. */
object TipJar {

    /** Offers in a stable order: cheapest first, ties by the order tips are declared. */
    fun sorted(offers: List<TipOffer>): List<TipOffer> =
        offers.sortedWith(compareBy<TipOffer> { it.priceMicros }.thenBy { it.tip.ordinal })

    fun thankYou(tip: Tip?): String = when (tip) {
        Tip.LARGE -> "Wow, thank you! That means a lot."
        Tip.MEDIUM -> "Thanks for the coffee!"
        else -> "Thank you for supporting Siyot!"
    }

    const val PENDING =
        "Your payment is pending. Google Play will finish it once your payment method clears."
}

package com.frame.app.domain.credits

/** Credits every new user gets once, on first use. They never expire. */
const val FREE_CREDITS = 3

/** One AI request costs this many credits. */
const val CREDITS_PER_REQUEST = 1

/** The single Google Play subscription product; each [CreditPlan] is one of its base plans. */
const val SUBSCRIPTION_PRODUCT_ID = "siyot_ai"

/**
 * A subscription plan. Siyot has ONE Play subscription product
 * ([SUBSCRIPTION_PRODUCT_ID]) with one base plan per tier, so Google Play only
 * lets a user hold one tier at a time and handles upgrades and downgrades.
 *
 * Each billing period the plan's [credits] replace whatever is left from the
 * previous period (unused credits do not roll over).
 *
 * [basePlanId] must match the base plan ids in the Play Console and the server's
 * plan table. [pricePesos] is only the list price used for the "per credit"
 * hint; the price shown at purchase time always comes from Google Play.
 */
enum class CreditPlan(
    val basePlanId: String,
    val displayName: String,
    val pricePesos: Int,
    val credits: Int,
) {
    STARTER("starter", "Starter", 99, 100),
    BASIC("basic", "Basic", 199, 300),
    PRO("pro", "Pro", 399, 700),
    PREMIUM("premium", "Premium", 699, 1300);

    /** List price per credit, in pesos, for the "cheaper per credit" hint. */
    val pesosPerCredit: Double get() = pricePesos.toDouble() / credits

    companion object {
        fun fromBasePlanId(basePlanId: String): CreditPlan? =
            entries.firstOrNull { it.basePlanId == basePlanId }
    }
}

/**
 * What the user can spend.
 *
 * @property free credits from the one-time welcome grant
 * @property subscription credits from the current billing period (0 once it ends)
 * @property subscriptionEndsAtMs when the subscription credits expire, or null
 * @property planId the active plan's base plan id, or null without a subscription
 */
data class CreditBalance(
    val free: Int = 0,
    val subscription: Int = 0,
    val subscriptionEndsAtMs: Long? = null,
    val planId: String? = null,
) {
    val total: Int get() = free + subscription
    val canAfford: Boolean get() = total >= CREDITS_PER_REQUEST
    val plan: CreditPlan? get() = planId?.let { CreditPlan.fromBasePlanId(it) }
}

/** Result of talking to the credits server. */
sealed interface BackendResult<out T> {
    data class Ok<T>(val value: T) : BackendResult<T>
    data object Offline : BackendResult<Nothing>
    data class Failure(val message: String) : BackendResult<Nothing>
}

/** The credits server: balance, and redeeming a Google Play purchase for credits. */
interface CreditsBackend {
    /** Current balance. The first call for a new user also grants [FREE_CREDITS]. */
    suspend fun balance(): BackendResult<CreditBalance>

    /**
     * Tells the server about a Google Play subscription purchase. The server
     * verifies it with Google (which also says which plan it is) and grants that
     * plan's credits, once per billing period, no matter how often this is called.
     */
    suspend fun redeemPurchase(purchaseToken: String): BackendResult<CreditBalance>
}

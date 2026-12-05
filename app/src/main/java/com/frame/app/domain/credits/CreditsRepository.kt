package com.frame.app.domain.credits

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The app-wide view of the user's credits. The server is the source of truth;
 * this keeps the latest balance it reported so the UI can show it and can skip a
 * pointless request when it is zero.
 *
 * [balance] is null until the first successful read (unknown, not zero).
 */
class CreditsRepository(private val backend: CreditsBackend) {

    private val _balance = MutableStateFlow<CreditBalance?>(null)
    val balance: StateFlow<CreditBalance?> = _balance.asStateFlow()

    /** Reads the balance from the server. The first call grants the free credits. */
    suspend fun refresh(): BackendResult<CreditBalance> = remember(backend.balance())

    /** Redeems a Google Play purchase for this period's credits. */
    suspend fun redeem(purchaseToken: String): BackendResult<CreditBalance> =
        remember(backend.redeemPurchase(purchaseToken))

    /** Takes the balance the server reported with a successful AI request. */
    fun onServerBalance(balance: CreditBalance) {
        _balance.value = balance
    }

    /**
     * False only when we KNOW the user has nothing left. An unknown balance
     * (not loaded yet, or offline) lets the request through; the server decides.
     */
    fun mayHaveCredits(): Boolean = _balance.value?.canAfford ?: true

    private fun remember(result: BackendResult<CreditBalance>): BackendResult<CreditBalance> {
        if (result is BackendResult.Ok) _balance.value = result.value
        return result
    }
}

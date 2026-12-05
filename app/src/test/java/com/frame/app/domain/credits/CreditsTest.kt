package com.frame.app.domain.credits

import com.frame.app.platform.cloud.CloudMapping
import com.frame.app.domain.scene.SceneAnalysisResult
import com.frame.app.domain.scene.SceneContext
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CreditsTest {

    // --- Plans ---

    @Test
    fun plans_matchThePriceList() {
        assertEquals(listOf(99, 199, 399, 699), CreditPlan.entries.map { it.pricePesos })
        assertEquals(listOf(100, 300, 700, 1300), CreditPlan.entries.map { it.credits })
        assertEquals(
            listOf("starter", "basic", "pro", "premium"),
            CreditPlan.entries.map { it.basePlanId },
        )
        assertEquals("siyot_ai", SUBSCRIPTION_PRODUCT_ID)
    }
    @Test
    fun plans_biggerPlansAreCheaperPerCredit() {
        val perCredit = CreditPlan.entries.map { it.pesosPerCredit }
        assertEquals(perCredit.sortedDescending(), perCredit)
    }

    @Test
    fun plans_lookUpByBasePlanId() {
        assertEquals(CreditPlan.PRO, CreditPlan.fromBasePlanId("pro"))
        assertNull(CreditPlan.fromBasePlanId("something_else"))
    }

    // --- Balance ---

    @Test
    fun balance_totalsFreeAndSubscriptionCredits() {
        val b = CreditBalance(free = 3, subscription = 97)
        assertEquals(100, b.total)
        assertTrue(b.canAfford)
    }

    @Test
    fun balance_zeroCannotAfford() {
        assertFalse(CreditBalance().canAfford)
    }

    @Test
    fun balance_knowsItsPlan() {
        assertEquals(CreditPlan.BASIC, CreditBalance(planId = "basic").plan)
        assertNull(CreditBalance().plan)
    }

    // --- Repository ---

    private class FakeBackend(
        var balanceResult: BackendResult<CreditBalance> = BackendResult.Ok(CreditBalance(free = 3)),
    ) : CreditsBackend {
        override suspend fun balance() = balanceResult
        override suspend fun redeemPurchase(purchaseToken: String) =
            BackendResult.Ok(CreditBalance(subscription = 100, planId = "starter"))
    }

    @Test
    fun repository_unknownUntilFirstRead_andLetsRequestsThrough() = runTest {
        val repo = CreditsRepository(FakeBackend())
        assertNull(repo.balance.value)
        assertTrue(repo.mayHaveCredits())
    }

    @Test
    fun repository_refreshStoresTheBalance() = runTest {
        val repo = CreditsRepository(FakeBackend())
        repo.refresh()
        assertEquals(3, repo.balance.value!!.total)
    }

    @Test
    fun repository_blocksOnlyWhenKnownEmpty() = runTest {
        val repo = CreditsRepository(FakeBackend(BackendResult.Ok(CreditBalance())))
        repo.refresh()
        assertFalse(repo.mayHaveCredits())
    }

    @Test
    fun repository_failedRefreshKeepsTheLastKnownBalance() = runTest {
        val backend = FakeBackend()
        val repo = CreditsRepository(backend)
        repo.refresh()
        backend.balanceResult = BackendResult.Offline
        repo.refresh()
        assertEquals(3, repo.balance.value!!.total)
    }

    @Test
    fun repository_redeemUpdatesTheBalance() = runTest {
        val repo = CreditsRepository(FakeBackend())
        repo.redeem("token")
        assertEquals(100, repo.balance.value!!.subscription)
        assertEquals(CreditPlan.STARTER, repo.balance.value!!.plan)
    }

    @Test
    fun repository_serverBalanceAfterARequestIsAdopted() {
        val repo = CreditsRepository(FakeBackend())
        repo.onServerBalance(CreditBalance(free = 2))
        assertEquals(2, repo.balance.value!!.total)
    }

    // --- Cloud mapping ---

    @Test
    fun mapping_parsesABalance() {
        val parsed = CloudMapping.parseBalance(
            mapOf(
                "free" to 3,
                "subscription" to 250L,
                "subscriptionEndsAtMs" to 1_800_000_000_000L,
                "planId" to "basic",
            )
        )!!
        assertEquals(3, parsed.free)
        assertEquals(250, parsed.subscription)
        assertEquals(1_800_000_000_000L, parsed.subscriptionEndsAtMs)
        assertEquals(CreditPlan.BASIC, parsed.plan)
    }

    @Test
    fun mapping_balanceWithoutAPlan_hasNullPlanAndEnd() {
        val parsed = CloudMapping.parseBalance(mapOf("free" to 3, "subscription" to 0))!!
        assertNull(parsed.subscriptionEndsAtMs)
        assertNull(parsed.planId)
    }

    @Test
    fun mapping_rejectsMalformedBalances() {
        assertNull(CloudMapping.parseBalance(null))
        assertNull(CloudMapping.parseBalance("nope"))
        assertNull(CloudMapping.parseBalance(mapOf("free" to 3)))
    }

    @Test
    fun mapping_analyzeRequest_carriesTheContext_andGroupSizeOnlyForGroups() {
        val ctx = SceneContext("Top-Down", "Straight from above", "score 80", styleBrief = "brief")
        val single = CloudMapping.analyzeRequest("QUJD", ctx)
        assertEquals("QUJD", single["image"])
        assertEquals("Top-Down", single["styleName"])
        assertEquals("brief", single["styleBrief"])
        assertFalse(single.containsKey("groupSize"))

        assertEquals(4, CloudMapping.analyzeRequest("QUJD", ctx.copy(groupSize = 4))["groupSize"])
    }

    @Test
    fun mapping_errorCodes_mapToWhatTheUserShouldSee() {
        assertTrue(CloudMapping.errorFor("RESOURCE_EXHAUSTED", null) is SceneAnalysisResult.OutOfCredits)
        assertTrue(CloudMapping.errorFor("UNAVAILABLE", null) is SceneAnalysisResult.Offline)
        assertTrue(CloudMapping.errorFor("DEADLINE_EXCEEDED", null) is SceneAnalysisResult.Offline)
        assertTrue(CloudMapping.errorFor("UNAUTHENTICATED", null) is SceneAnalysisResult.Unavailable)
        assertTrue(CloudMapping.errorFor("PERMISSION_DENIED", null) is SceneAnalysisResult.Unavailable)
        val other = CloudMapping.errorFor("INTERNAL", "Boom") as SceneAnalysisResult.Error
        assertEquals("Boom", other.message)
        val blank = CloudMapping.errorFor("INTERNAL", " ") as SceneAnalysisResult.Error
        assertTrue(blank.message.isNotBlank())
    }
}

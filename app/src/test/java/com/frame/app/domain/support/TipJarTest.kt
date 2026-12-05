package com.frame.app.domain.support

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TipJarTest {

    @Test
    fun productIds_matchThePlayConsoleSetup() {
        assertEquals(
            listOf("siyot_tip_small", "siyot_tip_medium", "siyot_tip_large"),
            Tip.productIds,
        )
    }

    @Test
    fun productIds_areUnique() {
        assertEquals(Tip.productIds.size, Tip.productIds.toSet().size)
    }

    @Test
    fun everyTip_hasATitleAndBlurb() {
        Tip.entries.forEach {
            assertTrue(it.name, it.title.isNotBlank())
            assertTrue(it.name, it.blurb.isNotBlank())
        }
    }

    @Test
    fun lookUpByProductId() {
        assertEquals(Tip.MEDIUM, Tip.fromProductId("siyot_tip_medium"))
        assertNull(Tip.fromProductId("siyot_ai"))
    }

    @Test
    fun offers_areSortedCheapestFirst() {
        val sorted = TipJar.sorted(
            listOf(
                TipOffer(Tip.LARGE, "₱249.00", 249_000_000),
                TipOffer(Tip.SMALL, "₱49.00", 49_000_000),
                TipOffer(Tip.MEDIUM, "₱99.00", 99_000_000),
            )
        )
        assertEquals(listOf(Tip.SMALL, Tip.MEDIUM, Tip.LARGE), sorted.map { it.tip })
    }

    @Test
    fun samePrice_fallsBackToDeclarationOrder() {
        val sorted = TipJar.sorted(
            listOf(TipOffer(Tip.LARGE, "x", 1), TipOffer(Tip.SMALL, "x", 1))
        )
        assertEquals(listOf(Tip.SMALL, Tip.LARGE), sorted.map { it.tip })
    }

    @Test
    fun thankYou_isSpecificToTheTip_andHasAFallback() {
        val messages = Tip.entries.map { TipJar.thankYou(it) }
        assertTrue(messages.all { it.isNotBlank() })
        assertNotEquals(TipJar.thankYou(Tip.LARGE), TipJar.thankYou(Tip.SMALL))
        assertTrue(TipJar.thankYou(null).isNotBlank())
    }
}

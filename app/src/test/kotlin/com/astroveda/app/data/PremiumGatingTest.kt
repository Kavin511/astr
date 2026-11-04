package com.astroveda.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure Play-purchase-list → isPremium mapping. Decouples the gating decision
 * from the Billing SDK so JVM tests can exercise every edge the real listener
 * is asked to classify.
 */
class PremiumGatingTest {

    private val premium = PremiumStore.PRODUCT_ID

    @Test
    fun purchasedPremiumIsPremium() {
        val list = listOf(snap(premium, PurchaseStateCode.PURCHASED, acknowledged = true))
        assertTrue(PremiumGating.isPremium(list))
    }

    @Test
    fun unacknowledgedPurchasedStillCountsAsPremium() {
        val list = listOf(snap(premium, PurchaseStateCode.PURCHASED, acknowledged = false))
        assertTrue(PremiumGating.isPremium(list))
    }

    @Test
    fun pendingDoesNotCountAsPremium() {
        val list = listOf(snap(premium, PurchaseStateCode.PENDING, acknowledged = false))
        assertFalse(PremiumGating.isPremium(list))
    }

    @Test
    fun unspecifiedStateDoesNotCountAsPremium() {
        val list = listOf(snap(premium, PurchaseStateCode.UNSPECIFIED, acknowledged = false))
        assertFalse(PremiumGating.isPremium(list))
    }

    @Test
    fun otherSkuIsIgnored() {
        val list = listOf(snap("recharge_100", PurchaseStateCode.PURCHASED, acknowledged = true))
        assertFalse(PremiumGating.isPremium(list))
    }

    @Test
    fun emptyListIsFree() {
        assertFalse(PremiumGating.isPremium(emptyList()))
    }

    @Test
    fun mixedListFindsPremium() {
        val list = listOf(
            snap("recharge_100", PurchaseStateCode.PURCHASED, acknowledged = true),
            snap(premium, PurchaseStateCode.PURCHASED, acknowledged = true),
        )
        assertTrue(PremiumGating.isPremium(list))
    }

    @Test
    fun needsAcknowledgementSelectsOnlyUnackPremium() {
        val list = listOf(
            snap(premium, PurchaseStateCode.PURCHASED, acknowledged = true),
            snap(premium, PurchaseStateCode.PURCHASED, acknowledged = false, token = "t-unack"),
            snap(premium, PurchaseStateCode.PENDING, acknowledged = false, token = "t-pending"),
            snap("recharge_100", PurchaseStateCode.PURCHASED, acknowledged = false),
        )
        val need = PremiumGating.needsAcknowledgement(list)
        assertEquals(1, need.size)
        assertEquals("t-unack", need[0].token)
    }

    @Test
    fun grantListMatchesOnlyExactSignedInUid() {
        assertTrue(PremiumGating.isGranted("uidA", "uidB, uidA"))
        assertFalse(PremiumGating.isGranted("uid", "uidA,uidB"))
        assertFalse(PremiumGating.isGranted(null, "uidA"))
        assertFalse(PremiumGating.isGranted("", ""))
        assertFalse(PremiumGating.isGranted("uidA", ""))
    }

    @Test
    fun willRenewOnlyWhileAutoRenewIsOn() {
        assertTrue(PremiumGating.willRenew(listOf(snap(premium, PurchaseStateCode.PURCHASED, acknowledged = true))))
        assertFalse(
            PremiumGating.willRenew(
                listOf(snap(premium, PurchaseStateCode.PURCHASED, acknowledged = true, autoRenewing = false)),
            ),
        )
        assertFalse(PremiumGating.willRenew(listOf(snap(premium, PurchaseStateCode.PENDING, acknowledged = false))))
        assertFalse(PremiumGating.willRenew(listOf(snap("recharge_100", PurchaseStateCode.PURCHASED, acknowledged = true))))
        assertFalse(PremiumGating.willRenew(emptyList()))
    }

    @Test
    fun obfuscatedAccountIdIsSha256Hex() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            sha256Hex("abc"),
        )
        val id = sha256Hex("3f2c1f0e-6a59-4b8e-9d1c-0b7f3a2e5d41")
        assertEquals(64, id.length)
        assertTrue(id.all { it in '0'..'9' || it in 'a'..'f' })
    }

    private fun snap(
        sku: String,
        state: Int,
        acknowledged: Boolean,
        token: String = "token",
        autoRenewing: Boolean = true,
    ): PurchaseSnapshot = PurchaseSnapshot(
        productIds = listOf(sku),
        state = state,
        acknowledged = acknowledged,
        token = token,
        autoRenewing = autoRenewing,
    )
}

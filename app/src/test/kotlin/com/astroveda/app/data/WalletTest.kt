package com.astroveda.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Wallet monetary arithmetic (paise-based, no floating point). Runs on the JVM:
 * with no [Wallet.init], persistence safely no-ops, so only the in-memory logic
 * is exercised. [Wallet] is a singleton — reset before each test.
 */
class WalletTest {

    @Before fun clear() = Wallet.reset()

    @Test
    fun creditThenBalanceInRupees() {
        Wallet.credit(12_345)  // paise
        assertEquals(12_345, Wallet.balancePaise)
        assertEquals(123.45, Wallet.balanceRupees(), 1e-9)
    }

    @Test
    fun debitSucceedsWhenAffordable() {
        Wallet.credit(500)
        assertTrue(Wallet.debit(200))
        assertEquals(300, Wallet.balancePaise)
    }

    @Test
    fun debitFailsAndPreservesBalanceWhenInsufficient() {
        Wallet.credit(100)
        assertFalse(Wallet.debit(150))
        assertEquals(100, Wallet.balancePaise)  // unchanged on failure
    }

    @Test
    fun canAffordBoundary() {
        Wallet.credit(100)
        assertTrue(Wallet.canAfford(100))
        assertFalse(Wallet.canAfford(101))
    }

    @Test(expected = IllegalArgumentException::class)
    fun nonPositiveCreditRejected() {
        Wallet.credit(0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun nonPositiveDebitRejected() {
        Wallet.debit(-5)
    }
}

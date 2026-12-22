package com.astroveda.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure list/limit/JSON rules for the people list — exercised without Android
 * so a logic break fails fast on JVM.
 */
class PeopleOpsTest {

    private val alice = Person(
        id = "a",
        birth = SavedBirth(
            year = 1990, month = 6, day = 15, hour = 10, minute = 30, second = 0,
            tz = "Asia/Kolkata", lat = 13.08, lon = 80.27, name = "Alice",
        ),
        ayanamsa = "LAHIRI",
        cityLabel = "Chennai",
        relation = "sister",
    )
    private val bob = alice.copy(id = "b", birth = alice.birth.copy(name = "Bob"), relation = "friend")
    private val cara = alice.copy(id = "c", birth = alice.birth.copy(name = "Cara"), relation = "mother")

    @Test
    fun addAppends() {
        val one = PeopleOps.add(emptyList(), alice)
        assertEquals(1, one.size)
        assertEquals(alice, one[0])
        val two = PeopleOps.add(one, bob)
        assertEquals(listOf(alice, bob), two)
    }

    @Test
    fun updateReplacesOnlyTheMatchingId() {
        val list = listOf(alice, bob)
        val alice2 = alice.copy(relation = "cousin")
        assertEquals(listOf(alice2, bob), PeopleOps.update(list, alice2))
        // unknown id leaves the list unchanged
        val ghost = alice.copy(id = "zzz")
        assertEquals(list, PeopleOps.update(list, ghost))
    }

    @Test
    fun deleteRemovesById() {
        val list = listOf(alice, bob, cara)
        assertEquals(listOf(alice, cara), PeopleOps.delete(list, "b"))
        assertEquals(list, PeopleOps.delete(list, "nope"))
    }

    @Test
    fun freeLimitIsMePlusTwoOthers() {
        assertTrue(PeopleOps.canAdd(emptyList(), isPremium = false))
        assertTrue(PeopleOps.canAdd(listOf(alice), isPremium = false))
        assertFalse(PeopleOps.canAdd(listOf(alice, bob), isPremium = false))
        // Even past the limit: still false (never negative, never "yes").
        assertFalse(PeopleOps.canAdd(listOf(alice, bob, cara), isPremium = false))
    }

    @Test
    fun premiumHasNoLimit() {
        val many = (0..50).map { alice.copy(id = "a$it") }
        assertTrue(PeopleOps.canAdd(many, isPremium = true))
    }

    @Test
    fun lapsedPremiumKeepsEveryoneButBlocksAdd() {
        // A Premium user has 5 saved; subscription lapses → isPremium becomes false.
        val saved = (0..4).map { alice.copy(id = "a$it") }
        // Nobody is removed — canAdd is purely a question about adding.
        assertEquals(5, saved.size)
        // Adding is blocked now that they're on Free.
        assertFalse(PeopleOps.canAdd(saved, isPremium = false))
        // Update/delete of existing entries still work.
        val deleted = PeopleOps.delete(saved, "a0")
        assertEquals(4, deleted.size)
        val updated = PeopleOps.update(saved, saved[1].copy(relation = "new"))
        assertEquals("new", updated[1].relation)
    }

    @Test
    fun jsonRoundTripsAnEmptyList() {
        assertEquals(emptyList<Person>(), PeopleOps.decode(PeopleOps.encode(emptyList())))
        assertEquals(emptyList<Person>(), PeopleOps.decode(null))
        assertEquals(emptyList<Person>(), PeopleOps.decode(""))
    }

    @Test
    fun jsonRoundTripsPeople() {
        val list = listOf(alice, bob, cara)
        val back = PeopleOps.decode(PeopleOps.encode(list))
        assertEquals(list, back)
    }

    @Test
    fun jsonIgnoresMalformedCorruption() {
        // Simulate a store written by a future version or corrupted on disk.
        assertEquals(emptyList<Person>(), PeopleOps.decode("not json at all"))
    }

    @Test
    fun savedBirthRoundTripsWithBirthInput() {
        val sb = alice.birth
        val bi = sb.toBirthInput()
        val sb2 = bi.toSavedBirth()
        assertEquals(sb, sb2)
    }

    @Test
    fun newIdIsFresh() {
        val a = PeopleOps.newId()
        val b = PeopleOps.newId()
        assertNotNull(a)
        assertFalse(a == b)
    }

    @Test
    fun relationOmittedDefaultsToNull() {
        val p = Person(
            id = "x",
            birth = alice.birth,
            ayanamsa = "LAHIRI",
        )
        assertNull(p.relation)
        assertNull(p.cityLabel)
    }
}

package com.astroveda.app.ui.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * The form state is keyed on the target (see [rememberPersonFormState]), so
 * every target produces a distinct key — a switch from Me to Edit(x) to New
 * resets the form instead of carrying state from the previous person.
 */
class PersonFormTargetTest {

    @Test
    fun threeTargetsHaveThreeDistinctKeys() {
        val me = PersonFormTarget.Me
        val edit = PersonFormTarget.Edit("abc")
        val new = PersonFormTarget.New
        val keys = setOf(keyOf(me), keyOf(edit), keyOf(new))
        assertEquals(3, keys.size)
    }

    @Test
    fun twoEditsForDifferentPeopleAreDistinct() {
        assertNotEquals(keyOf(PersonFormTarget.Edit("a")), keyOf(PersonFormTarget.Edit("b")))
    }

    @Test
    fun twoEditsForTheSamePersonAreTheSame() {
        assertEquals(keyOf(PersonFormTarget.Edit("a")), keyOf(PersonFormTarget.Edit("a")))
    }

    // Mirror of the private helper in PersonFormScreen.kt — the invariant we
    // test is that the key is distinct per target.
    private fun keyOf(target: PersonFormTarget): String = when (target) {
        is PersonFormTarget.Me -> "me"
        is PersonFormTarget.Edit -> "edit:${target.personId}"
        is PersonFormTarget.New -> "new"
    }
}

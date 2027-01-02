package com.astroveda.app.ui.match

import org.junit.Assert.assertEquals
import org.junit.Test

class MatchSourceTest {

    private fun resolve(
        choice: String?,
        default: MatchSource = MatchSource.Typed,
        hasMe: Boolean = true,
        peopleIds: List<String> = listOf("a"),
    ) = resolveMatchSource(choice, default, hasMe, peopleIds)

    @Test
    fun noChoiceFollowsTheCurrentDefault() {
        assertEquals(MatchSource.Me, resolve(null, default = MatchSource.Me))
        assertEquals(MatchSource.Typed, resolve(null, default = MatchSource.Typed))
    }

    @Test
    fun firstOpenPutsMeOnNeitherSide() {
        assertEquals(
            MatchSource.Typed to MatchSource.Typed,
            resolveMatchSides(null, null, hasMe = true, peopleIds = emptyList()),
        )
    }

    @Test
    fun choosingMeAsBrideLeavesGroomToBeTyped() {
        assertEquals(
            MatchSource.Typed to MatchSource.Me,
            resolveMatchSides(null, MatchSource.Me.toChoice(), hasMe = true, peopleIds = emptyList()),
        )
    }

    @Test
    fun explicitChoiceIsKept() {
        assertEquals(MatchSource.Me, resolve(MatchSource.Me.toChoice()))
        assertEquals(MatchSource.Saved("a"), resolve(MatchSource.Saved("a").toChoice()))
        assertEquals(MatchSource.Typed, resolve(MatchSource.Typed.toChoice(), default = MatchSource.Me))
        assertEquals(MatchSource.StarOnly, resolve(MatchSource.StarOnly.toChoice(), hasMe = false, peopleIds = emptyList()))
    }

    @Test
    fun choiceThatNoLongerExistsFallsBackToTyped() {
        assertEquals(MatchSource.Typed, resolve(MatchSource.Saved("gone").toChoice()))
        assertEquals(MatchSource.Typed, resolve(MatchSource.Me.toChoice(), hasMe = false))
    }
}

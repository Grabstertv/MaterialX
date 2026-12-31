package com.grabsterstudios.materialx.ui.compose

import com.grabsterstudios.materialx.data.AccountsState
import com.grabsterstudios.materialx.data.StoredAccount
import com.grabsterstudios.materialx.model.User
import com.grabsterstudios.materialx.model.Verification
import com.grabsterstudios.materialx.network.XSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PostAsTest {
    private fun accounts(vararg ids: String, active: String = ids.first()) =
        AccountsState(ids.map { StoredAccount(XSession("", it), handle = "h$it") }, active)

    @Test fun theActiveAccountUnlessAnotherIsPicked() {
        assertEquals("1", PostAs.account(null, accounts("1", "2")))
        assertEquals("2", PostAs.account("2", accounts("1", "2")))
    }

    @Test fun aSignedOutPickFallsBackToTheActiveAccount() = assertEquals("1", PostAs.account("9", accounts("1", "2")))

    @Test fun swipingGoesRoundInBothDirections() {
        val a = accounts("1", "2", "3")
        assertEquals("2", PostAs.next("1", 1, a))
        assertEquals("1", PostAs.next("3", 1, a))
        assertEquals("3", PostAs.next("1", -1, a))
        assertNull(PostAs.next("1", 1, accounts("1")))
    }

    @Test fun lengthFollowsTheAccount() {
        val u = User("1", "a", "A")
        assertEquals(280, PostAs.limit(null))
        assertEquals(280, PostAs.limit(u))
        assertEquals(25_000, PostAs.limit(u.copy(verification = Verification.Blue)))
    }
}

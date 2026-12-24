package com.grabsterstudios.materialx.data

import com.grabsterstudios.materialx.network.XSession
import com.grabsterstudios.materialx.ui.login.isWebSessionOf
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The WebView must be signed in as the app's active account. */
class WebSessionTest {
    private val one = XSession("auth_token=a1; ct0=c1; twid=u%3D1", userId = "1")

    @Test fun anotherAccountOrNoneIsNotAMatch() {
        assertFalse(isWebSessionOf(null, one))
        assertFalse(isWebSessionOf("night_mode=2", one))
        assertFalse(isWebSessionOf("auth_token=a2; ct0=c2; twid=u%3D2", one))
        assertFalse(isWebSessionOf("auth_token=a2; ct0=c2", one))
    }

    @Test fun theSameAccountMatchesEvenWithRenewedTokens() {
        assertTrue(isWebSessionOf(one.cookies, one))
        assertTrue(isWebSessionOf("auth_token=new; ct0=new; twid=u%3D1", one))
        assertTrue(isWebSessionOf("auth_token=a1; ct0=new", one.copy(userId = null)))
    }
}

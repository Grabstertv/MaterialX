package com.grabsterstudios.materialx

import com.grabsterstudios.materialx.data.ZeroSlopSettings
import com.grabsterstudios.materialx.ui.nav.NotificationsKey
import com.grabsterstudios.materialx.ui.nav.PostKey
import com.grabsterstudios.materialx.ui.nav.ProfileKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class DeepLinkTest {
    private val fromHistory = 0x00100000 // Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY

    @Test fun postWinsOverProfile() = assertEquals(PostKey("1"), deepLinkTarget(0, "1", "a", null))
    @Test fun profile() = assertEquals(ProfileKey("a"), deepLinkTarget(0, null, "a", null))
    @Test fun tab() = assertEquals(NotificationsKey, deepLinkTarget(0, null, null, "notifications"))
    @Test fun nothing() = assertNull(deepLinkTarget(0, null, null, null))
    @Test fun recentsReplayIsIgnored() = assertNull(deepLinkTarget(fromHistory, "1", null, null))

    @Test fun zeroSlopIsOffByDefault() {
        val s = ZeroSlopSettings()
        assertFalse(s.enabled)
        assertFalse(s.highlightBait)
    }
}

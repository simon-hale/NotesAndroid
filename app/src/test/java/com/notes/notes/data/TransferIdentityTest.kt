package com.notes.notes.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class TransferIdentityTest {
    @Test fun onlyMatchingWorkMayUseTheSavedSession() {
        val current = TransferAccountSnapshot("alpha", "current")
        assertEquals("current", current.accessTokenFor("prior", "alpha", "alpha"))
        assertEquals("", current.accessTokenFor("prior", "beta", "beta"))
        assertEquals("", current.accessTokenFor("prior", "alpha", "beta"))
        assertFalse(current.owns(""))
    }

    @Test fun noRememberMeRequiresTheOriginalOwner() {
        val guest = TransferAccountSnapshot("", "")
        assertEquals("prior", guest.accessTokenFor("prior", "alpha", "alpha"))
        assertEquals("", guest.accessTokenFor("prior", "alpha", "beta"))
        assertEquals("", guest.accessTokenFor("prior", "", ""))
    }
}

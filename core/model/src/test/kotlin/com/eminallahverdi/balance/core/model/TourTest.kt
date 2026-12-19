package com.eminallahverdi.balance.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TourTest {
    @Test fun `a new user is offered the first tour on Home`() {
        val progress = TourProgress()
        assertEquals(Tour.ACCOUNTS, progress.next)
        assertEquals(0, progress.doneCount)
        assertTrue(progress.showOnHome)
    }

    @Test fun `the next tour skips those done, in any order`() {
        val progress = TourProgress(setOf("adding", "accounts", "reports"))
        assertEquals(Tour.BANK, progress.next)
        assertEquals(3, progress.doneCount)
    }

    @Test fun `the card goes once every tour is done`() {
        val progress = TourProgress(Tour.entries.map { it.key }.toSet())
        assertNull(progress.next)
        assertFalse(progress.showOnHome)
    }

    @Test fun `hiding takes the card off Home with tours left`() {
        assertFalse(TourProgress(setOf("accounts"), hiddenFromHome = true).showOnHome)
    }

    @Test fun `a key from a tour that no longer exists is ignored`() {
        val progress = TourProgress(setOf("gone", "bank"))
        assertEquals(1, progress.doneCount)
        assertEquals(Tour.ACCOUNTS, progress.next)
    }
}

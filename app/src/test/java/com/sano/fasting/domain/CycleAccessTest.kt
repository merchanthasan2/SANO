package com.sano.fasting.domain

import com.sano.fasting.data.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CycleAccessTest {
    @Test fun hiddenForMenUntilSwitchedOn() {
        assertFalse(CycleAccess.allowed("male", UserSettings()))
        assertTrue(CycleAccess.allowed("male", UserSettings(cycleForOther = true)))
    }

    @Test fun shownForEveryoneElse() {
        assertTrue(CycleAccess.allowed("female", UserSettings()))
        assertTrue(CycleAccess.allowed("other", UserSettings()))
        assertTrue(CycleAccess.allowed("", UserSettings()))
        assertTrue(CycleAccess.allowed(null, UserSettings()))
    }

    @Test fun namesWhoItIsFor() {
        assertNull(CycleAccess.forWhom("female", UserSettings(cycleForOther = true, cycleOtherName = "Sara")))
        assertNull(CycleAccess.forWhom("male", UserSettings()))
        assertEquals("Sara, 32", CycleAccess.forWhom("male", UserSettings(cycleForOther = true, cycleOtherName = " Sara ", cycleOtherAge = 32)))
        assertEquals("Someone else", CycleAccess.forWhom("male", UserSettings(cycleForOther = true)))
    }

    @Test fun ageNotesOnlyWhereUseful() {
        assertNull(CycleAccess.ageNote(null))
        assertNull(CycleAccess.ageNote(30))
        assertNotNull(CycleAccess.ageNote(15))
        assertNotNull(CycleAccess.ageNote(48))
        assertNotNull(CycleAccess.ageNote(60))
    }
}

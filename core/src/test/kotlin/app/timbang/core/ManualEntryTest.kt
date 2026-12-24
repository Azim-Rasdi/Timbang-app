package app.timbang.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Invented numbers only. */
class ManualEntryTest {
    @Test fun parsesDotOrCommaAndTrims() {
        assertEquals(72.4, ManualEntry.parseKg(" 72.4 "))
        assertEquals(72.4, ManualEntry.parseKg("72,4"))
        assertEquals(65.0, ManualEntry.parseKg("65"))
    }

    @Test fun rejectsTextAndImpossibleWeights() {
        assertNull(ManualEntry.parseKg(""))
        assertNull(ManualEntry.parseKg("abc"))
        assertNull(ManualEntry.parseKg("19.9"))
        assertNull(ManualEntry.parseKg("300.1"))
        assertEquals(20.0, ManualEntry.parseKg("20"))
        assertEquals(300.0, ManualEntry.parseKg("300"))
    }

    @Test fun roundsToTwoDecimals() {
        assertEquals(72.46, ManualEntry.parseKg("72.4567"))
    }

    @Test fun flagsWeightsMoreThanThreeKgFromTheLastOne() {
        assertFalse(ManualEntry.looksOff(70.0, null))
        assertFalse(ManualEntry.looksOff(73.0, 70.0))
        assertTrue(ManualEntry.looksOff(73.1, 70.0))
        assertTrue(ManualEntry.looksOff(66.9, 70.0))
    }

    @Test fun manualReadingsAreKnownByTheirId() {
        assertTrue(ManualEntry.newId().startsWith("manual-"))
        assertTrue(ManualEntry.isManual(ManualEntry.newId()))
        assertFalse(ManualEntry.isManual("hc-123"))
        assertFalse(ManualEntry.isManual("0f8e2c1a-uuid"))
    }
}

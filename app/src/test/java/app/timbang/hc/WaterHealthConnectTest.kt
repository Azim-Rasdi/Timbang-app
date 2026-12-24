package app.timbang.hc

import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.units.Volume
import app.timbang.core.WaterEntry
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

/** Invented numbers only. */
class WaterHealthConnectTest {
    private val t = Instant.parse("2027-03-15T02:00:00Z")
    private val drink = WaterEntry("water-1", t.toEpochMilli(), 8 * 3600, 250)

    @Test fun aDrinkBecomesAHydrationRecordWithAStableId() {
        val r = hydrationRecordFor(drink)
        assertEquals(250.0, r.volume.inMilliliters, 1e-9)
        assertEquals(t, r.startTime)
        assertEquals(ZoneOffset.ofHours(8), r.startZoneOffset)
        assertEquals("timbang-water-1", r.metadata.clientRecordId)
        assertEquals(waterClientRecordId("water-1"), r.metadata.clientRecordId)
    }

    @Test fun otherAppsWaterIsReadButTimbangsOwnIsSkipped() {
        val mine = hydrationRecordFor(drink)
        val theirs = HydrationRecord(t.plusSeconds(600), ZoneOffset.ofHours(8), t.plusSeconds(601), ZoneOffset.ofHours(8),
            Volume.milliliters(330.4), Metadata.manualEntry())
        val read = otherAppsWater(listOf(mine, theirs), ownPackage = "app.timbang")
        assertEquals(1, read.size)
        val w = read.single()
        assertEquals(330, w.ml)
        assertEquals(true, w.fromOtherApp)
        assertEquals(t.plusSeconds(600).toEpochMilli(), w.timeMillis)
        assertEquals(8 * 3600, w.zoneOffsetSeconds)
    }
}

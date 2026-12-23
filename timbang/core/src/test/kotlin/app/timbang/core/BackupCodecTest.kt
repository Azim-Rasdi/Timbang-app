package app.timbang.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.OffsetDateTime

/** Invented people and readings only. */
class BackupCodecTest {
    private val owner = Person(
        "p1", "Owner", Sex.MALE, LocalDate.of(1990, 3, 4), 172.0, sendsToHealthConnect = true,
        goal = Goal(LocalDate.of(2026, 12, 7), 100.0, 85.0, LocalDate.of(2027, 6, 1)),
    )
    private val child = Person("p2", "Child", null, null, null, sendsToHealthConnect = false, goal = null)

    private fun reading(id: String, time: String, person: String?, kg: Double, full: Boolean = true): Reading {
        val t = OffsetDateTime.parse(time)
        return Reading(
            id, t.toInstant().toEpochMilli(), t.offset.totalSeconds, person, kg, if (full) 512 else null,
            if (full) Composition(30.1, 28.2, 67.2, 3.1, 52.4, 12.0, 1900.5, 33.3) else Composition(null, null, null, null, null, null, null),
            if (full) HcStatus.WRITTEN else HcStatus.NOT_SENT,
        )
    }

    private val r1 = reading("r1", "2027-01-02T07:01:40+08:00", "p1", 97.65)
    private val r2 = reading("r2", "2027-01-03T06:59:00.250+08:00", null, 33.2, full = false)
    private val backup = Backup(
        backupTime = "2027-01-03T23:00:00+08:00", scaleAddress = "00:11:22:33:44:55",
        people = listOf(owner, child), readings = listOf(r2, r1),
    )

    @Test fun roundTrip() {
        val decoded = BackupCodec.decode(BackupCodec.encode(backup)).getOrThrow()
        assertEquals(backup.copy(readings = listOf(r1, r2)), decoded)
    }

    @Test fun activityAndPaceSurviveARoundTrip() {
        val b = backup.copy(people =
            listOf(child.copy(activity = Activity.MODERATE, pace = Pace.GENTLE)))
        val back = BackupCodec.decode(BackupCodec.encode(b)).getOrThrow().people.single()
        assertEquals(Activity.MODERATE, back.activity)
        assertEquals(Pace.GENTLE, back.pace)
        assertTrue(BackupCodec.encode(b).contains("\"activity\": \"moderate\""))
    }

    @Test fun olderBackupsWithoutActivityReadAsUnsetAndSteady() {
        val b = backup.copy(people = listOf(child))
        val text = BackupCodec.encode(b).replace(Regex("\\s*\"activity\": [^,]*,"), "").replace(Regex("\\s*\"pace\": [^,]*,"), "")
        val back = BackupCodec.decode(text).getOrThrow().people.single()
        assertEquals(null, back.activity)
        assertEquals(Pace.STEADY, back.pace)
    }

    private val days = listOf(
        ActivityDay(LocalDate.of(2027, 1, 2), 8200, 32, 310.5, listOf("Run 32 min")),
        ActivityDay(LocalDate.of(2027, 1, 1), 4100, 0, null, emptyList()),
    )

    @Test fun activityDaysSurviveARoundTripOldestFirst() {
        val b = backup.copy(activity = days)
        val json = BackupCodec.encode(b)
        for (name in listOf("\"activity\"", "\"date\"", "\"steps\"", "\"exercise_min\"", "\"active_kcal\"", "\"workouts\"")) {
            assertTrue(json.contains(name), "missing $name")
        }
        assertTrue(json.indexOf("\"2027-01-01\"") < json.indexOf("\"2027-01-02\""))
        assertEquals(days.reversed(), BackupCodec.decode(json).getOrThrow().activity)
    }

    @Test fun olderBackupsWithoutActivityDaysReadAsNone() {
        val text = BackupCodec.encode(backup).replace(Regex(",\\s*\"activity\": \\[\\s*]"), "")
        assertTrue(!text.contains("\"activity\": ["), text)
        assertEquals(emptyList<ActivityDay>(), BackupCodec.decode(text).getOrThrow().activity)
    }

    @Test fun mergingActivityKeepsOneRowPerDayWithTheBackupWinning() {
        val phone = listOf(ActivityDay(LocalDate.of(2027, 1, 2), 100, 0, null, emptyList()), ActivityDay(LocalDate.of(2027, 1, 3), 9000, 0, null, emptyList()))
        val merged = BackupCodec.mergeActivity(phone, days)
        assertEquals(listOf(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 2), LocalDate.of(2027, 1, 3)), merged.map { it.date })
        assertEquals(8200L, merged[1].steps)
    }

    @Test fun waterAndWaterGoalSurviveARoundTrip() {
        val water = listOf(
            WaterEntry("w2", 1800003600000, 28800, 500),
            WaterEntry("w1", 1800000000000, 28800, 250, hcStatus = HcStatus.WRITTEN),
            WaterEntry("hc-x", 1800001000000, 28800, 300, fromOtherApp = true),
        )
        val b = backup.copy(people = listOf(owner.copy(waterGoalMl = 2500)), water = water)
        val json = BackupCodec.encode(b)
        for (name in listOf("\"water\"", "\"ml\"", "\"other_app\"", "\"water_goal_ml\"")) assertTrue(json.contains(name), "missing $name")
        assertTrue(json.indexOf("\"w1\"") < json.indexOf("\"w2\""), "oldest first")
        val back = BackupCodec.decode(json).getOrThrow()
        assertEquals(water.sortedBy { it.timeMillis }, back.water)
        assertEquals(2500, back.people.single().waterGoalMl)
    }

    @Test fun olderBackupsWithoutWaterReadAsNone() {
        val text = BackupCodec.encode(backup).replace(Regex(",\\s*\"water\": \\[\\s*]"), "").replace(Regex("\\s*\"water_goal_ml\": null,"), "")
        assertTrue(!text.contains("\"water\"") && !text.contains("water_goal_ml"), text)
        val back = BackupCodec.decode(text).getOrThrow()
        assertEquals(emptyList<WaterEntry>(), back.water)
        assertEquals(null, back.people.first().waterGoalMl)
    }

    @Test fun olderBackupWithWeightRangeStillReads() {
        val old = BackupCodec.encode(backup).replace("\"height_cm\": 172.0,", "\"height_cm\": 172.0,\n      \"weight_range_kg\": [70.0, 110.0],")
        assertTrue(old.contains("weight_range_kg"), old)
        assertEquals(owner, BackupCodec.decode(old).getOrThrow().people.first { it.id == "p1" })
    }

    @Test fun fieldNamesMatchSpec() {
        val json = BackupCodec.encode(backup)
        for (name in listOf("\"app\"", "\"backup_time\"", "\"scale\"", "\"address\"", "\"birth_date\"", "\"height_cm\"",
            "\"health_connect\"", "\"start_kg\"", "\"goal_date\"", "\"weight_kg\"",
            "\"impedance_ohm\"", "\"body_fat_pct\"", "\"lean_mass_kg\"", "\"bone_mass_kg\"", "\"body_water_pct\"",
            "\"visceral_fat\"", "\"bmr_kcal\"", "\"muscle_pct\"")) {
            assertTrue(json.contains(name), "missing $name")
        }
        assertTrue(json.contains("\"2027-01-02T07:01:40+08:00\""), "time should be local with offset")
    }

    @Test fun readingsOldestFirst() {
        val json = BackupCodec.encode(backup)
        assertTrue(json.indexOf("\"r1\"") < json.indexOf("\"r2\""))
    }

    @Test fun decodeRejectsForeignFile() {
        assertTrue(BackupCodec.decode("""{"app":"Other"}""").isFailure)
        val newer = BackupCodec.encode(backup).replace("\"version\": 1", "\"version\": 99")
        assertTrue(newer.contains("\"version\": 99"))
        assertTrue(BackupCodec.decode(newer).isFailure)
    }

    @Test fun decodeRejectsGarbage() {
        assertTrue(BackupCodec.decode("not json").isFailure)
        assertTrue(BackupCodec.decode("").isFailure)
        assertTrue(BackupCodec.decode("""{"app":"Timbang","readings":[{"id":1}]}""").isFailure)
    }

    @Test fun mergeSkipsExisting() {
        val changed = r1.copy(weightKg = 1.0)
        val merged = BackupCodec.merge(existing = listOf(r1), incoming = listOf(changed, r2))
        assertEquals(listOf(r1, r2), merged)
    }
}

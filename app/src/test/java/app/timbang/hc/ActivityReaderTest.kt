package app.timbang.hc

import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.metadata.Metadata
import app.timbang.core.ActivityDay
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** Invented numbers only. */
class ActivityReaderTest {
    private val zone = ZoneId.of("Asia/Kuala_Lumpur")
    private val off = ZoneOffset.ofHours(8)
    private fun at(day: Int, h: Int, m: Int) = Instant.parse("2027-03-%02dT%02d:%02d:00+08:00".format(day, h, m).replace("+08:00", "Z")).minusSeconds(8 * 3600)
    private fun session(day: Int, h: Int, m: Int, minutes: Int, type: Int, origin: String = "com.example.watch") = ExerciseSessionRecord(
        startTime = at(day, h, m), startZoneOffset = off, endTime = at(day, h, m).plusSeconds(minutes * 60L), endZoneOffset = off,
        exerciseType = type, metadata = Metadata.manualEntry(),
    )

    @Test fun namesForCommonWorkouts() {
        assertEquals("Run", exerciseName(ExerciseSessionRecord.EXERCISE_TYPE_RUNNING))
        assertEquals("Walk", exerciseName(ExerciseSessionRecord.EXERCISE_TYPE_WALKING))
        assertEquals("Badminton", exerciseName(ExerciseSessionRecord.EXERCISE_TYPE_BADMINTON))
        assertEquals("Workout", exerciseName(ExerciseSessionRecord.EXERCISE_TYPE_OTHER_WORKOUT))
    }

    @Test fun daysCombineStepsCaloriesAndWorkouts() {
        val days = activityDays(
            steps = mapOf(LocalDate.of(2027, 3, 1) to 8200L, LocalDate.of(2027, 3, 2) to 300L),
            activeKcal = mapOf(LocalDate.of(2027, 3, 1) to 310.4),
            sessions = listOf(
                session(1, 6, 30, 32, ExerciseSessionRecord.EXERCISE_TYPE_RUNNING),
                session(1, 6, 31, 30, ExerciseSessionRecord.EXERCISE_TYPE_RUNNING), // same run from a second app
                session(3, 20, 0, 45, ExerciseSessionRecord.EXERCISE_TYPE_BADMINTON),
            ),
            zone = zone,
        )
        assertEquals(
            listOf(
                ActivityDay(LocalDate.of(2027, 3, 1), 8200, 32, 310.4, listOf("Run 32 min")),
                ActivityDay(LocalDate.of(2027, 3, 2), 300, 0, null, emptyList()),
                ActivityDay(LocalDate.of(2027, 3, 3), 0, 45, null, listOf("Badminton 45 min")),
            ),
            days,
        )
    }

    @Test fun aLateWorkoutBelongsToTheLocalDay() {
        // 23:30 local on the 4th is 15:30 UTC on the 4th; 07:30 local on the 5th is 23:30 UTC on the 4th.
        val days = activityDays(emptyMap(), emptyMap(), listOf(session(5, 7, 30, 20, ExerciseSessionRecord.EXERCISE_TYPE_WALKING)), zone)
        assertEquals(LocalDate.of(2027, 3, 5), days.single().date)
    }
}

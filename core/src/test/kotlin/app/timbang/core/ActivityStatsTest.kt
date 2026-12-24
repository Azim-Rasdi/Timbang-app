package app.timbang.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

/** Invented numbers only. */
class ActivityStatsTest {
    private val today = LocalDate.of(2027, 3, 15)
    private fun days(n: Int, steps: Long, exercise: Int = 0) =
        (0 until n).map { ActivityDay(today.minusDays(it.toLong()), steps, exercise, null, emptyList()) }

    @Test fun stepBands() {
        assertEquals(Activity.SEDENTARY, ActivityStats.fromSteps(4999.0))
        assertEquals(Activity.LIGHT, ActivityStats.fromSteps(5000.0))
        assertEquals(Activity.MODERATE, ActivityStats.fromSteps(7500.0))
        assertEquals(Activity.VERY, ActivityStats.fromSteps(10000.0))
    }

    @Test fun exerciseBands() {
        assertEquals(Activity.SEDENTARY, ActivityStats.fromExercise(59))
        assertEquals(Activity.LIGHT, ActivityStats.fromExercise(60))
        assertEquals(Activity.MODERATE, ActivityStats.fromExercise(150))
        assertEquals(Activity.VERY, ActivityStats.fromExercise(300))
    }

    @Test fun suggestionTakesTheHigherOfStepsAndExercise() {
        // 6000 steps = Light, but 40 min a day × 7 = 280 min a week = Moderate.
        assertEquals(Activity.MODERATE, ActivityStats.summary(days(14, 6000, 40), today).suggestion)
        // 11000 steps = Very beats no exercise.
        assertEquals(Activity.VERY, ActivityStats.summary(days(14, 11000), today).suggestion)
    }

    @Test fun noSuggestionWithFewerThanTenDaysOfSteps() {
        assertNull(ActivityStats.summary(days(9, 8000), today).suggestion)
        assertEquals(Activity.MODERATE, ActivityStats.summary(days(10, 8000), today).suggestion)
    }

    @Test fun daysUnder500StepsDoNotCount() {
        // phone left on the table: 200 steps is a missing day, not a lazy one.
        val d = days(7, 8000) + (7 until 14).map { ActivityDay(today.minusDays(it.toLong()), 200, 0, null, emptyList()) }
        val s = ActivityStats.summary(d, today)
        assertNull(s.suggestion) // only 7 real days
        assertNull(s.avgStepsPrev7)
    }

    @Test fun averagesTodayAndWeekBars() {
        val d = (0 until 14).map { ActivityDay(today.minusDays(it.toLong()), if (it < 7) 9000L else 6000L, 0, 120.0, emptyList()) }
        val s = ActivityStats.summary(d, today)
        // the 7-day average is the 7 days before today (today is still going)
        assertEquals(8571, s.avgSteps7) // 6 × 9000 + 6000 over 7
        assertEquals(6000, s.avgStepsPrev7)
        assertEquals(9000L, s.todaySteps)
        assertEquals(7, s.week.size)
        assertEquals(today, s.week.last().date)
        assertEquals(120, s.activeKcal7)
    }

    @Test fun exerciseThisWeekAndLatestWorkouts() {
        val d = listOf(
            ActivityDay(today, 5000, 30, null, listOf("Run 30 min")),
            ActivityDay(today.minusDays(2), 5000, 45, null, listOf("Cycling 45 min")),
            ActivityDay(today.minusDays(9), 5000, 60, null, listOf("Swim 60 min")),
        )
        val s = ActivityStats.summary(d, today)
        assertEquals(75, s.exerciseMinWeek)
        assertEquals(listOf("Run 30 min", "Cycling 45 min", "Swim 60 min"), s.recentWorkouts)
    }

    @Test fun overlappingWorkoutsFromTwoAppsCountOnce() {
        fun t(h: Int, m: Int) = Instant.parse("2027-03-15T%02d:%02d:00Z".format(h, m))
        val list = listOf(
            Workout(t(7, 0), t(7, 40), "Run"), // watch app
            Workout(t(7, 2), t(7, 38), "Running"), // phone app, same run
            Workout(t(18, 0), t(18, 30), "Walk"),
        )
        val merged = ActivityStats.mergeWorkouts(list)
        assertEquals(listOf("Run", "Walk"), merged.map { it.name })
        assertEquals(70, merged.sumOf { it.minutes })
    }

    @Test fun backToBackWorkoutsAreKept() {
        fun t(h: Int, m: Int) = Instant.parse("2027-03-15T%02d:%02d:00Z".format(h, m))
        val list = listOf(Workout(t(7, 0), t(7, 40), "Run"), Workout(t(7, 30), t(8, 30), "Gym"))
        assertEquals(2, ActivityStats.mergeWorkouts(list).size) // 10 min overlap is under half of either
    }

    @Test fun nothingWithNoData() {
        val s = ActivityStats.summary(emptyList(), today)
        assertNull(s.avgSteps7); assertNull(s.todaySteps); assertNull(s.suggestion); assertNull(s.activeKcal7)
        assertEquals(0, s.exerciseMinWeek)
        assertEquals(false, s.hasData)
    }
}

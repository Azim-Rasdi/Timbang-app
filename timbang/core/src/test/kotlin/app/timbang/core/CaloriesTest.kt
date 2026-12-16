package app.timbang.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneOffset

/** Invented numbers only. */
class CaloriesTest {
    @Test fun bmrUsesLeanMassWhenKnown() {
        val b = Calories.bmr(80.0, 175.0, 40, Sex.MALE, leanKg = 60.0)!!
        assertEquals(370 + 21.6 * 60, b.kcal, 1e-9)
        assertEquals(Calories.Method.LEAN_MASS, b.method)
    }

    @Test fun bmrFallsBackToMifflinStJeor() {
        assertEquals(10 * 80.0 + 6.25 * 175 - 5 * 40 + 5, Calories.bmr(80.0, 175.0, 40, Sex.MALE, null)!!.kcal, 1e-9)
        assertEquals(10 * 60.0 + 6.25 * 160 - 5 * 30 - 161, Calories.bmr(60.0, 160.0, 30, Sex.FEMALE, null)!!.kcal, 1e-9)
        assertEquals(Calories.Method.HEIGHT_AGE, Calories.bmr(60.0, 160.0, 30, Sex.FEMALE, null)!!.method)
    }

    @Test fun bmrNeedsHeightAgeAndSexWithoutLeanMass() {
        assertNull(Calories.bmr(80.0, null, 40, Sex.MALE, null))
        assertNull(Calories.bmr(80.0, 175.0, null, Sex.MALE, null))
        assertNull(Calories.bmr(80.0, 175.0, 40, null, null))
    }

    private val bmr = Calories.Bmr(1800.0, Calories.Method.HEIGHT_AGE)

    @Test fun steadyPaceIsAbout550KcalUnderDailyBurn() {
        val t = Calories.target(bmr, Activity.MODERATE, Pace.STEADY, 90.0, Sex.MALE, neededKgPerWeek = null)!!
        assertEquals(1800 * 1.55, t.tdee, 1e-9)
        assertEquals(0.5 * 7700 / 7, t.deficit, 1e-9)
        assertEquals(t.tdee - t.deficit, t.kcal, 1e-9)
        assertEquals(0.5, t.kgPerWeek, 1e-9)
        assertNull(t.limit)
    }

    @Test fun goalPaceIsCappedAtOnePercentAWeek() {
        val t = Calories.target(bmr, Activity.VERY, Pace.GOAL, 90.0, Sex.MALE, neededKgPerWeek = 1.5)!!
        assertEquals(0.9, t.kgPerWeek, 1e-9)
        assertEquals(Calories.Limit.MAX_RATE, t.limit)
    }

    @Test fun neverBelowBmr() {
        val t = Calories.target(bmr, Activity.SEDENTARY, Pace.GOAL, 120.0, Sex.MALE, neededKgPerWeek = 1.0)!!
        assertEquals(1800.0, t.kcal, 1e-9)
        assertEquals(1800 * 1.2 - 1800, t.deficit, 1e-9)
        assertEquals((1800 * 1.2 - 1800) * 7 / 7700, t.kgPerWeek, 1e-9)
        assertEquals(Calories.Limit.BMR, t.limit)
    }

    @Test fun neverBelowTheFloorForTheSex() {
        val small = Calories.Bmr(1100.0, Calories.Method.HEIGHT_AGE)
        val t = Calories.target(small, Activity.LIGHT, Pace.STEADY, 55.0, Sex.FEMALE, null)!!
        assertEquals(1200.0, t.kcal, 1e-9)
        assertEquals(Calories.Limit.FLOOR, t.limit)
        val m = Calories.target(Calories.Bmr(1300.0, Calories.Method.HEIGHT_AGE), Activity.LIGHT, Pace.STEADY, 65.0, Sex.MALE, null)!!
        assertEquals(1500.0, m.kcal, 1e-9)
    }

    @Test fun dailyBurnBelowTheFloorMeansNoDeficit() {
        val tiny = Calories.Bmr(1000.0, Calories.Method.HEIGHT_AGE)
        val t = Calories.target(tiny, Activity.SEDENTARY, Pace.STEADY, 45.0, Sex.FEMALE, null)!!
        assertEquals(1200.0, t.kcal, 1e-9)
        assertEquals(0.0, t.deficit, 1e-9)
        assertEquals(0.0, t.kgPerWeek, 1e-9)
    }

    @Test fun goalPaceWithNothingLeftOrDatePassed() {
        val done = Calories.target(bmr, Activity.LIGHT, Pace.GOAL, 80.0, Sex.MALE, neededKgPerWeek = -0.2)!!
        assertEquals(done.tdee, done.kcal, 1e-9)
        assertNull(Calories.target(bmr, Activity.LIGHT, Pace.GOAL, 80.0, Sex.MALE, neededKgPerWeek = null))
    }

    @Test fun actualDeficitFromTheTrend() {
        assertEquals(500.0, Calories.deficitFromTrend(-500.0 * 7 / 7700)!!, 1e-9)
        assertEquals(-110.0, Calories.deficitFromTrend(0.1)!!, 1e-9)
        assertNull(Calories.deficitFromTrend(null))
    }

    @Test fun paceIsTheSlopeOfTheSevenDayAverage() {
        val today = LocalDate.of(2027, 3, 31)
        fun r(d: LocalDate, kg: Double) = DayPoint(d, Reading("$d", d.atTime(7, 0).toInstant(ZoneOffset.ofHours(8)).toEpochMilli(),
            8 * 3600, "me", kg, null, BodyComposition.compute(kg, null, null, null, null), HcStatus.NOT_SENT))
        val points = (0..30).map { today.minusDays(30L - it) }.map { r(it, 90.0 - 0.1 * (it.dayOfYear - today.minusDays(30).dayOfYear)) }
        assertEquals(-0.7, Progress.paceKgPerWeek(points, today)!!, 1e-6)
        assertNull(Progress.paceKgPerWeek(points.takeLast(10), today))
    }
}

class CaloriePlanTest {
    private val today = LocalDate.of(2027, 3, 31)
    private val me = Person("me", "Owner", Sex.MALE, LocalDate.of(1987, 1, 1), 175.0, true, null, Activity.LIGHT, Pace.STEADY)

    private fun p(daysAgo: Long, kg: Double, lean: Double? = null): DayPoint {
        val d = today.minusDays(daysAgo)
        val c = BodyComposition.compute(kg, null, null, null, null).copy(leanMassKg = lean)
        return DayPoint(d, Reading("$d", d.atTime(7, 0).toInstant(ZoneOffset.ofHours(8)).toEpochMilli(), 8 * 3600, "me", kg, null, c, HcStatus.NOT_SENT))
    }

    @Test fun asksForActivityFirst() {
        assertEquals(CaloriePlan.NeedsActivity, CaloriePlan.of(me.copy(activity = null), listOf(p(0, 90.0)), today, null))
    }

    @Test fun asksForDetailsWithoutLeanMassOrHeight() {
        assertEquals(CaloriePlan.NeedsDetails, CaloriePlan.of(me.copy(heightCm = null), listOf(p(0, 90.0)), today, null))
    }

    @Test fun nothingWithoutAWeight() {
        assertNull(CaloriePlan.of(me, emptyList(), today, null))
    }

    @Test fun usesTheSevenDayAverageAndRecentLeanMass() {
        val plan = CaloriePlan.of(me, listOf(p(3, 91.0, lean = 62.0), p(0, 89.0)), today, null) as CaloriePlan.Ready
        assertEquals(Calories.Method.LEAN_MASS, plan.method)
        assertEquals(370 + 21.6 * 62.0, plan.target.bmr, 1e-9)
        assertEquals(90.0, plan.weightKg, 1e-9)
        assertNull(plan.trendDeficit)
    }

    @Test fun oldLeanMassIsNotUsed() {
        val plan = CaloriePlan.of(me, listOf(p(20, 91.0, lean = 62.0), p(0, 89.0)), today, null) as CaloriePlan.Ready
        assertEquals(Calories.Method.HEIGHT_AGE, plan.method)
    }

    @Test fun goalPaceWithThePassedDateFallsBackToSteady() {
        val plan = CaloriePlan.of(me.copy(pace = Pace.GOAL), listOf(p(0, 89.0)), today, neededKgPerWeek = null) as CaloriePlan.Ready
        assertEquals(Pace.STEADY, plan.pace)
    }
}

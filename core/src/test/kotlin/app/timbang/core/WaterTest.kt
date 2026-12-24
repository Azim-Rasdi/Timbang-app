package app.timbang.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneOffset

/** Invented numbers only. */
class WaterTest {
    private val today = LocalDate.of(2027, 3, 15)
    private val off = 8 * 3600
    private fun at(day: LocalDate, h: Int) = day.atTime(h, 0).toInstant(ZoneOffset.ofTotalSeconds(off)).toEpochMilli()
    private var n = 0
    private fun drink(day: LocalDate, ml: Int, h: Int = 10, other: Boolean = false) =
        WaterEntry("w${n++}", at(day, h), off, ml, fromOtherApp = other)

    @Test fun automaticGoalIs35MlPerKgRoundedTo100() {
        assertEquals(3000, Water.autoGoalMl(85.0)) // 2975 → 3000
        assertEquals(2100, Water.autoGoalMl(60.0))
        assertNull(Water.autoGoalMl(null))
    }

    @Test fun automaticGoalStaysSensible() {
        assertEquals(1500, Water.autoGoalMl(30.0))
        assertEquals(4000, Water.autoGoalMl(160.0))
    }

    @Test fun ownGoalWinsOverAutomatic() {
        assertEquals(2500, Water.goalMl(2500, 85.0))
        assertEquals(3000, Water.goalMl(null, 85.0))
    }

    @Test fun todayWeekAndStreak() {
        val entries = listOf(
            drink(today, 250), drink(today, 500, 13),
            drink(today.minusDays(1), 3000), drink(today.minusDays(2), 2000, other = true), drink(today.minusDays(2), 1000),
            drink(today.minusDays(3), 1000), drink(today.minusDays(4), 3500),
        )
        val s = Water.summary(entries, goalMl = 3000, today = today)
        assertEquals(750, s.todayMl)
        assertEquals(3000, s.goalMl)
        assertEquals(7, s.week.size)
        assertEquals(today, s.week.last().date)
        assertEquals(1000, s.week[3].ml) // 3 days ago
        // Yesterday and the day before reached 3 L; 3 days ago didn't. Today doesn't break it while it's still going.
        assertEquals(2, s.streak)
    }

    @Test fun todayCountsInTheStreakOnceReached() {
        val s = Water.summary(listOf(drink(today, 3000), drink(today.minusDays(1), 3000)), 3000, today)
        assertEquals(2, s.streak)
    }

    @Test fun aDrinkBelongsToTheLocalDayItWasLogged() {
        // 23:30 at +08:00 on the 14th is 15:30 UTC: still the 14th locally.
        val late = WaterEntry("late", today.minusDays(1).atTime(23, 30).toInstant(ZoneOffset.ofHours(8)).toEpochMilli(), off, 250)
        assertEquals(0, Water.summary(listOf(late), 3000, today).todayMl)
        assertEquals(250, Water.summary(listOf(late), 3000, today).week[5].ml)
    }

    @Test fun lastOwnEntryTodayIsWhatUndoRemoves() {
        val mine = drink(today, 250, 9)
        val theirs = drink(today, 300, 11, other = true)
        assertEquals(mine.id, Water.undoable(listOf(mine, theirs, drink(today.minusDays(1), 500, 20)), today)?.id)
        assertNull(Water.undoable(listOf(theirs), today))
    }

    @Test fun mergingKeepsOnePerIdOldestFirst() {
        val a = drink(today.minusDays(1), 250); val b = drink(today, 500)
        assertEquals(listOf(a, b), Water.merge(listOf(b), listOf(a, b.copy(ml = 999))))
    }
}

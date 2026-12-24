package app.timbang.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.roundToInt

/**
 * One drink. Timbang's own entries go to Health Connect ([hcStatus]); [fromOtherApp] entries were read from it
 * (another app logged them) and are only counted, never written back.
 */
data class WaterEntry(
    val id: String,
    val timeMillis: Long,
    val zoneOffsetSeconds: Int,
    val ml: Int,
    val fromOtherApp: Boolean = false,
    val hcStatus: HcStatus = if (fromOtherApp) HcStatus.NOT_SENT else HcStatus.PENDING,
) {
    /** The local day where it was logged. */
    val date: LocalDate get() = Instant.ofEpochMilli(timeMillis).atOffset(ZoneOffset.ofTotalSeconds(zoneOffsetSeconds)).toLocalDate()
}

data class WaterBar(val date: LocalDate, val ml: Int)

/** What the Water card shows: today against the goal, the last 7 days, and days in a row at the goal. */
data class WaterSummary(val todayMl: Int, val goalMl: Int?, val week: List<WaterBar>, val streak: Int)

object Water {
    const val ML_PER_KG = 35
    const val MIN_GOAL_ML = 1500
    const val MAX_GOAL_ML = 4000
    val QUICK_ML = listOf(250, 500)

    /** 35 ml per kg of body weight, to the nearest 100 ml, kept between 1.5 and 4 litres. */
    fun autoGoalMl(weightKg: Double?): Int? = weightKg?.let {
        ((it * ML_PER_KG / 100).roundToInt() * 100).coerceIn(MIN_GOAL_ML, MAX_GOAL_ML)
    }

    /** The person's own goal if they set one, else the automatic one. */
    fun goalMl(ownGoalMl: Int?, weightKg: Double?): Int? = ownGoalMl ?: autoGoalMl(weightKg)

    fun summary(entries: List<WaterEntry>, goalMl: Int?, today: LocalDate): WaterSummary {
        val byDay = entries.groupBy { it.date }.mapValues { (_, e) -> e.sumOf { it.ml } }
        val todayMl = byDay[today] ?: 0
        var streak = 0
        if (goalMl != null && goalMl > 0) {
            // Today joins the run once reached; until then the run counts up to yesterday.
            var d = if (todayMl >= goalMl) today else today.minusDays(1)
            while ((byDay[d] ?: 0) >= goalMl) { streak++; d = d.minusDays(1) }
        }
        val week = (6 downTo 0).map { today.minusDays(it.toLong()) }.map { WaterBar(it, byDay[it] ?: 0) }
        return WaterSummary(todayMl, goalMl, week, streak)
    }

    /** The latest of today's own entries: the one Undo removes. Other apps' entries are left alone. */
    fun undoable(entries: List<WaterEntry>, today: LocalDate): WaterEntry? =
        entries.filter { !it.fromOtherApp && it.date == today }
            .withIndex()
            .maxWithOrNull(compareBy({ it.value.timeMillis }, { it.index }))
            ?.value

    /** [existing] plus [incoming] entries whose id isn't there yet, oldest first. */
    fun merge(existing: List<WaterEntry>, incoming: List<WaterEntry>): List<WaterEntry> {
        val ids = existing.mapTo(HashSet()) { it.id }
        return (existing + incoming.filter { it.id !in ids }.distinctBy { it.id }).sortedBy { it.timeMillis }
    }
}

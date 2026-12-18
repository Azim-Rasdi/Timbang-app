package app.timbang.core

import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** One day of movement for the owner, read from Health Connect. [workouts] are labels like "Run 32 min". */
data class ActivityDay(
    val date: LocalDate,
    val steps: Long,
    val exerciseMin: Int,
    val activeKcal: Double?,
    val workouts: List<String>,
)

/** One exercise session as Health Connect gives it. */
data class Workout(val start: Instant, val end: Instant, val name: String) {
    val minutes: Int get() = Duration.between(start, end).toMinutes().toInt().coerceAtLeast(0)
    val label: String get() = "$name $minutes min"
}

data class StepBar(val date: LocalDate, val steps: Long)

/**
 * What the Activity card shows. [avgSteps7] covers the 7 days before today (today is still going);
 * [avgStepsPrev7] the 7 before that. [suggestion] is null until there are [MIN_DAYS] real days of steps.
 */
data class ActivitySummary(
    val avgSteps7: Int?,
    val avgStepsPrev7: Int?,
    val todaySteps: Long?,
    val week: List<StepBar>,
    val exerciseMinWeek: Int,
    val recentWorkouts: List<String>,
    val activeKcal7: Int?,
    val stepsLevel: Activity?,
    val exerciseLevel: Activity?,
    val suggestion: Activity?,
) {
    val hasData: Boolean get() = todaySteps != null || avgSteps7 != null || exerciseMinWeek > 0 || recentWorkouts.isNotEmpty()
}

object ActivityStats {
    /** Fewer steps than this means the phone or watch wasn't carried: the day is treated as missing. */
    const val MIN_STEPS = 500L
    /** Real step days needed in the last 14 before suggesting an activity level. */
    const val MIN_DAYS = 10

    fun fromSteps(avgSteps: Double): Activity = when {
        avgSteps >= 10_000 -> Activity.VERY
        avgSteps >= 7_500 -> Activity.MODERATE
        avgSteps >= 5_000 -> Activity.LIGHT
        else -> Activity.SEDENTARY
    }

    fun fromExercise(minPerWeek: Int): Activity = when {
        minPerWeek >= 300 -> Activity.VERY
        minPerWeek >= 150 -> Activity.MODERATE
        minPerWeek >= 60 -> Activity.LIGHT
        else -> Activity.SEDENTARY
    }

    /** Two apps often record the same session: when two overlap by more than half of the shorter, keep the longer. */
    fun mergeWorkouts(list: List<Workout>): List<Workout> {
        val kept = mutableListOf<Workout>()
        for (w in list.sortedByDescending { it.minutes }) {
            val duplicate = kept.any { k ->
                val overlap = Duration.between(maxOf(k.start, w.start), minOf(k.end, w.end)).toMinutes()
                overlap * 2 > minOf(k.minutes, w.minutes)
            }
            if (!duplicate) kept += w
        }
        return kept.sortedBy { it.start }
    }

    fun summary(days: List<ActivityDay>, today: LocalDate): ActivitySummary {
        val byDate = days.associateBy { it.date }
        fun between(from: Long, to: Long) = (from..to).mapNotNull { byDate[today.minusDays(it)] }
        fun avgSteps(list: List<ActivityDay>, min: Int): Double? =
            list.filter { it.steps >= MIN_STEPS }.takeIf { it.size >= min }?.map { it.steps }?.average()

        val last14 = between(0, 13)
        val realDays = last14.count { it.steps >= MIN_STEPS }
        val stepsLevel = if (realDays >= MIN_DAYS) avgSteps(last14, MIN_DAYS)?.let(::fromSteps) else null
        val exerciseLevel = if (realDays >= MIN_DAYS) fromExercise(last14.sumOf { it.exerciseMin } / 2) else null
        val suggestion = listOfNotNull(stepsLevel, exerciseLevel).maxByOrNull { it.ordinal }

        return ActivitySummary(
            avgSteps7 = avgSteps(between(1, 7), 3)?.let { Math.round(it).toInt() },
            avgStepsPrev7 = avgSteps(between(8, 14), 3)?.let { Math.round(it).toInt() },
            todaySteps = byDate[today]?.steps,
            week = (6 downTo 0).map { val d = today.minusDays(it.toLong()); StepBar(d, byDate[d]?.steps ?: 0) },
            exerciseMinWeek = between(0, 6).sumOf { it.exerciseMin },
            recentWorkouts = between(0, 27).flatMap { it.workouts }.take(5),
            activeKcal7 = between(1, 7).mapNotNull { it.activeKcal }.takeIf { it.isNotEmpty() }?.average()?.let { Math.round(it).toInt() },
            stepsLevel = stepsLevel,
            exerciseLevel = exerciseLevel,
            suggestion = suggestion,
        )
    }
}

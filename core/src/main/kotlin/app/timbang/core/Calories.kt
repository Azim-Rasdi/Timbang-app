package app.timbang.core

import java.time.LocalDate

/** How much someone moves in a normal week; turns BMR into daily burn (TDEE). */
enum class Activity(val label: String, val hint: String, val factor: Double) {
    SEDENTARY("Sedentary", "Desk job, little exercise", 1.2),
    LIGHT("Light", "Exercise 1–3 days a week", 1.375),
    MODERATE("Moderate", "Exercise 3–5 days a week", 1.55),
    VERY("Very active", "Hard exercise 6–7 days a week", 1.725),
}

/** How fast to lose: a fixed kg per week, or whatever the goal date needs ([kgPerWeek] null). */
enum class Pace(val label: String, val kgPerWeek: Double?) {
    GENTLE("Gentle", 0.25),
    STEADY("Steady", 0.5),
    GOAL("By goal date", null),
}

/**
 * A daily calorie suggestion. BMR here uses standard formulas, not the scale-app one (which jumps to
 * 5000 kcal for heavier people): Katch-McArdle from lean mass, else Mifflin-St Jeor.
 * Never below BMR, never below [FLOOR_MALE]/[FLOOR_FEMALE], never faster than [MAX_RATE] of body weight a week.
 */
object Calories {
    const val KCAL_PER_KG = 7700.0
    const val MAX_RATE = 0.01
    const val FLOOR_MALE = 1500.0
    const val FLOOR_FEMALE = 1200.0

    enum class Method { LEAN_MASS, HEIGHT_AGE }
    enum class Limit { MAX_RATE, BMR, FLOOR }

    data class Bmr(val kcal: Double, val method: Method)

    /** [kcal] a day to eat; [deficit] = [tdee] − [kcal]; [limit] says which safety rule cut the pace, if any. */
    data class Target(val bmr: Double, val tdee: Double, val kcal: Double, val deficit: Double, val kgPerWeek: Double, val limit: Limit?)

    fun bmr(weightKg: Double, heightCm: Double?, age: Int?, sex: Sex?, leanKg: Double?): Bmr? {
        if (leanKg != null && leanKg > 0) return Bmr(370 + 21.6 * leanKg, Method.LEAN_MASS)
        if (heightCm == null || age == null || sex == null) return null
        val base = 10 * weightKg + 6.25 * heightCm - 5 * age
        return Bmr(base + if (sex == Sex.MALE) 5 else -161, Method.HEIGHT_AGE)
    }

    /** Null when the pace is [Pace.GOAL] and the goal date has passed ([neededKgPerWeek] null). */
    fun target(bmr: Bmr, activity: Activity, pace: Pace, weightKg: Double, sex: Sex?, neededKgPerWeek: Double?): Target? {
        val tdee = bmr.kcal * activity.factor
        var rate = (pace.kgPerWeek ?: neededKgPerWeek ?: return null).coerceAtLeast(0.0)
        var limit: Limit? = null
        val maxRate = weightKg * MAX_RATE
        if (rate > maxRate + 1e-9) { rate = maxRate; limit = Limit.MAX_RATE }
        var kcal = tdee - rate * KCAL_PER_KG / 7
        val floor = if (sex == Sex.FEMALE) FLOOR_FEMALE else FLOOR_MALE
        val lowest = maxOf(bmr.kcal, floor)
        if (rate > 0 && kcal < lowest - 1e-9) {
            kcal = minOf(lowest, tdee)
            limit = if (bmr.kcal >= floor) Limit.BMR else Limit.FLOOR
        }
        val deficit = tdee - kcal
        return Target(bmr.kcal, tdee, kcal, deficit, deficit * 7 / KCAL_PER_KG, limit)
    }

    /** The deficit the weight trend shows: losing 0.5 kg a week ≈ 550 kcal a day. Negative = surplus. */
    fun deficitFromTrend(kgPerWeek: Double?): Double? = kgPerWeek?.let { -it * KCAL_PER_KG / 7 }
}

/** What the calorie card shows for one person. */
sealed interface CaloriePlan {
    /** Activity level not chosen yet. */
    data object NeedsActivity : CaloriePlan
    /** No recent lean mass and missing height, birth date or sex. */
    data object NeedsDetails : CaloriePlan

    /**
     * [pace] is the one used ([Pace.GOAL] falls back to [Pace.STEADY] once the goal date has passed);
     * [trendDeficit] is what the last weeks of weigh-ins show, null until there are two weeks of them.
     */
    data class Ready(
        val target: Calories.Target,
        val method: Calories.Method,
        val weightKg: Double,
        val pace: Pace,
        val trendDeficit: Double?,
    ) : CaloriePlan

    companion object {
        /** Lean mass older than this is not used for BMR. */
        const val LEAN_DAYS = 14L

        /** Null with no weigh-ins at all. */
        fun of(person: Person, points: List<DayPoint>, today: LocalDate, neededKgPerWeek: Double?): CaloriePlan? {
            val weight = DashboardStats.avg7(points, today) ?: points.lastOrNull()?.reading?.weightKg ?: return null
            val activity = person.activity ?: return NeedsActivity
            val lean = points.lastOrNull {
                it.reading.composition.leanMassKg != null && !it.date.isBefore(today.minusDays(LEAN_DAYS))
            }?.reading?.composition?.leanMassKg
            val bmr = Calories.bmr(weight, person.heightCm, person.ageOn(today), person.sex, lean) ?: return NeedsDetails
            val pace = if (person.pace == Pace.GOAL && neededKgPerWeek == null) Pace.STEADY else person.pace
            val target = Calories.target(bmr, activity, pace, weight, person.sex, neededKgPerWeek)!!
            return Ready(target, bmr.method, weight, pace, Calories.deficitFromTrend(Progress.paceKgPerWeek(points, today)))
        }
    }
}

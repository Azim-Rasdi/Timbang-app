package app.timbang.hc

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.ExerciseSessionRecord.Companion as E
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import app.timbang.core.ActivityDay
import app.timbang.core.ActivityStats
import app.timbang.core.Workout
import app.timbang.data.Repository
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId

/** A short name for a Health Connect exercise type, as shown on the Activity card and in the backup. */
fun exerciseName(type: Int): String = when (type) {
    E.EXERCISE_TYPE_RUNNING, E.EXERCISE_TYPE_RUNNING_TREADMILL -> "Run"
    E.EXERCISE_TYPE_WALKING -> "Walk"
    E.EXERCISE_TYPE_HIKING -> "Hike"
    E.EXERCISE_TYPE_BIKING, E.EXERCISE_TYPE_BIKING_STATIONARY -> "Cycling"
    E.EXERCISE_TYPE_SWIMMING_POOL, E.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> "Swim"
    E.EXERCISE_TYPE_STRENGTH_TRAINING, E.EXERCISE_TYPE_WEIGHTLIFTING, E.EXERCISE_TYPE_CALISTHENICS -> "Strength"
    E.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> "HIIT"
    E.EXERCISE_TYPE_YOGA -> "Yoga"
    E.EXERCISE_TYPE_PILATES -> "Pilates"
    E.EXERCISE_TYPE_ELLIPTICAL -> "Elliptical"
    E.EXERCISE_TYPE_ROWING_MACHINE, E.EXERCISE_TYPE_ROWING -> "Rowing"
    E.EXERCISE_TYPE_STAIR_CLIMBING, E.EXERCISE_TYPE_STAIR_CLIMBING_MACHINE -> "Stairs"
    E.EXERCISE_TYPE_BADMINTON -> "Badminton"
    E.EXERCISE_TYPE_SOCCER -> "Football"
    E.EXERCISE_TYPE_BASKETBALL -> "Basketball"
    E.EXERCISE_TYPE_VOLLEYBALL -> "Volleyball"
    E.EXERCISE_TYPE_TENNIS -> "Tennis"
    E.EXERCISE_TYPE_TABLE_TENNIS -> "Table tennis"
    E.EXERCISE_TYPE_MARTIAL_ARTS -> "Martial arts"
    E.EXERCISE_TYPE_DANCING -> "Dance"
    E.EXERCISE_TYPE_GOLF -> "Golf"
    else -> "Workout"
}

/**
 * Daily rows from what Health Connect holds: [steps] and [activeKcal] per local day (already de-duplicated by its
 * aggregate), and exercise [sessions], where the same session written by two apps counts once.
 */
fun activityDays(
    steps: Map<LocalDate, Long>,
    activeKcal: Map<LocalDate, Double>,
    sessions: List<ExerciseSessionRecord>,
    zone: ZoneId,
): List<ActivityDay> {
    val workouts = ActivityStats.mergeWorkouts(sessions.map { Workout(it.startTime, it.endTime, exerciseName(it.exerciseType)) })
        .groupBy { it.start.atZone(zone).toLocalDate() }
    return (steps.keys + activeKcal.keys + workouts.keys).sorted().map { d ->
        val w = workouts[d].orEmpty()
        ActivityDay(d, steps[d] ?: 0, w.sumOf { it.minutes }, activeKcal[d], w.map { it.label })
    }
}

/** Reads the owner's steps, workouts and active calories (read-only) and keeps a daily copy in the database. */
class ActivityReader(private val context: Context, private val repo: Repository, private val zone: () -> ZoneId = ZoneId::systemDefault) {
    private val steps = HealthPermission.getReadPermission(StepsRecord::class)
    private val exercise = HealthPermission.getReadPermission(ExerciseSessionRecord::class)
    private val calories = HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class)

    /** Asked for from the Activity card; history lets the first import reach back past 30 days. */
    val permissions: Set<String> = setOf(steps, exercise, calories, HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY)

    private fun client(): HealthConnectClient? =
        if (HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE) HealthConnectClient.getOrCreate(context) else null

    fun isAvailable(): Boolean = client() != null

    /** True once steps or workouts may be read. */
    suspend fun canRead(): Boolean = client()?.permissionController?.getGrantedPermissions()?.let { steps in it || exercise in it } == true

    /**
     * Refreshes the last [REFRESH_DAYS] days; the first time, reaches back to the goal start (at most a year),
     * or 30 days without the history permission. Returns false when nothing could be read.
     */
    suspend fun sync(today: LocalDate = LocalDate.now(zone())): Boolean {
        return try {
            val c = client() ?: return false
            val granted = c.permissionController.getGrantedPermissions()
            if (steps !in granted && exercise !in granted) return false
            val zone = zone()
            val first = repo.activity().isEmpty()
            val from = if (!first) today.minusDays(REFRESH_DAYS) else {
                val goalStart = repo.people().first().firstOrNull { it.sendsToHealthConnect }?.goal?.startDate
                val limit = if (HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY in granted) today.minusYears(1) else today.minusDays(29)
                maxOf(goalStart ?: limit, limit)
            }
            val range = TimeRangeFilter.between(from.atStartOfDay(), today.plusDays(1).atStartOfDay())
            val metrics = buildSet {
                if (steps in granted) add(StepsRecord.COUNT_TOTAL)
                if (calories in granted) add(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)
            }
            val stepsByDay = mutableMapOf<LocalDate, Long>()
            val kcalByDay = mutableMapOf<LocalDate, Double>()
            if (metrics.isNotEmpty()) {
                for (g in c.aggregateGroupByPeriod(AggregateGroupByPeriodRequest(metrics, range, Period.ofDays(1)))) {
                    val d = g.startTime.toLocalDate()
                    g.result[StepsRecord.COUNT_TOTAL]?.let { stepsByDay[d] = it }
                    g.result[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.let { kcalByDay[d] = it.inKilocalories }
                }
            }
            val sessions = mutableListOf<ExerciseSessionRecord>()
            if (exercise in granted) {
                var token: String? = null
                do {
                    val page = c.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, range, pageSize = 1000, pageToken = token))
                    sessions += page.records
                    token = page.pageToken
                } while (token != null)
            }
            repo.saveActivity(activityDays(stepsByDay, kcalByDay, sessions, zone))
            true
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        const val REFRESH_DAYS = 28L
    }
}

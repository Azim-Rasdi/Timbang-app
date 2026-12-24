package app.timbang.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import app.timbang.core.ActivityDay
import java.time.LocalDate

/** One day of the owner's movement from Health Connect. [workouts] holds labels such as "Run 32 min", one per line. */
@Entity(tableName = "activity_days")
data class ActivityEntity(
    @PrimaryKey val date: String,
    val steps: Long,
    val exerciseMin: Int,
    val activeKcal: Double?,
    val workouts: String,
) {
    fun toDay() = ActivityDay(LocalDate.parse(date), steps, exerciseMin, activeKcal, workouts.lines().filter { it.isNotBlank() })

    companion object {
        fun from(d: ActivityDay) = ActivityEntity(d.date.toString(), d.steps, d.exerciseMin, d.activeKcal, d.workouts.joinToString("\n"))
    }
}

package app.timbang.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset

/** Everything the app keeps, as written to timbang-backup.json. */
data class Backup(
    val app: String = APP,
    val version: Int = VERSION,
    val backupTime: String,
    val scaleAddress: String?,
    val people: List<Person>,
    val readings: List<Reading>,
    /** The owner's steps and workouts from Health Connect, one row per day. Older files have none. */
    val activity: List<ActivityDay> = emptyList(),
    /** The owner's drinks, oldest first. Older files have none. */
    val water: List<WaterEntry> = emptyList(),
) {
    companion object {
        const val APP = "Timbang"
        const val VERSION = 1
    }
}

object BackupCodec {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

    fun encode(b: Backup): String = json.encodeToString(BackupDto.serializer(), b.toDto())

    /** Fails, without throwing, on a file that isn't a Timbang backup this version can read. */
    fun decode(text: String): Result<Backup> = runCatching {
        val dto = json.decodeFromString(BackupDto.serializer(), text)
        require(dto.app == Backup.APP) { "Not a Timbang backup" }
        require(dto.version >= 1) { "Invalid backup version (${dto.version})" }
        require(dto.version <= Backup.VERSION) { "Backup is from a newer Timbang (version ${dto.version})" }
        dto.toBackup()
    }

    /** Canonical ordering for reliable equality comparison after encode/decode round-trips. */
    fun normalize(b: Backup): Backup = b.copy(
        readings = b.readings.sortedWith(compareBy({ it.timeMillis }, { it.id })),
        activity = b.activity.sortedBy { it.date },
        water = b.water.sortedWith(compareBy({ it.timeMillis }, { it.id })),
    )

    private val macRegex = Regex("^[0-9A-Fa-f]{2}(:[0-9A-Fa-f]{2}){5}$")

    /** True for a standard colon-separated Bluetooth MAC address (e.g. AA:BB:CC:DD:EE:FF). */
    fun isValidMac(address: String): Boolean = macRegex.matches(address)

    /** [existing] plus the [incoming] readings whose id isn't already there, oldest first. */
    fun merge(existing: List<Reading>, incoming: List<Reading>): List<Reading> {
        val ids = existing.mapTo(HashSet()) { it.id }
        return (existing + incoming.filter { it.id !in ids }.distinctBy { it.id }).sortedBy { it.timeMillis }
    }

    /** One row per day: the [incoming] (backup) row wins over the [existing] one for the same date. Oldest first. */
    fun mergeActivity(existing: List<ActivityDay>, incoming: List<ActivityDay>): List<ActivityDay> =
        (existing.associateBy { it.date } + incoming.associateBy { it.date }).values.sortedBy { it.date }

    private fun Backup.toDto() = BackupDto(
        app, version, backupTime, ScaleDto(scaleAddress),
        people.map { it.toDto() }, readings.sortedWith(compareBy({ it.timeMillis }, { it.id })).map { it.toDto() },
        activity.sortedBy { it.date }.map { ActivityDto(it.date.toString(), it.steps, it.exerciseMin, it.activeKcal, it.workouts) },
        water.sortedWith(compareBy({ it.timeMillis }, { it.id })).map {
            val t = OffsetDateTime.ofInstant(Instant.ofEpochMilli(it.timeMillis), ZoneOffset.ofTotalSeconds(it.zoneOffsetSeconds))
            WaterDto(it.id, t.toString(), it.ml, it.fromOtherApp, it.hcStatus.name.lowercase())
        },
    )

    private fun BackupDto.toBackup() = Backup(
        app, version, backupTime ?: "", scale?.address?.takeIf(::isValidMac), people.map { it.toPerson() }, readings.map { it.toReading() },
        activity.map {
            require(it.steps >= 0 && it.exerciseMin >= 0) { "Invalid activity counts in backup" }
            require(it.activeKcal == null || (it.activeKcal.isFinite() && it.activeKcal >= 0)) { "Invalid active calories in backup" }
            ActivityDay(LocalDate.parse(it.date), it.steps, it.exerciseMin, it.activeKcal, it.workouts)
        },
        water.map {
            require(it.ml > 0) { "Invalid water amount in backup" }
            val t = OffsetDateTime.parse(it.time)
            val status = HcStatus.entries.firstOrNull { s -> s.name.equals(it.healthConnect, ignoreCase = true) }
                ?: error("Unknown water sync status: ${it.healthConnect}")
            WaterEntry(it.id, t.toInstant().toEpochMilli(), t.offset.totalSeconds, it.ml, it.otherApp, status)
        },
    )

    private fun Person.toDto() = PersonDto(
        id, name, sex?.name?.lowercase(), birthDate?.toString(), heightCm, sendsToHealthConnect,
        activity?.name?.lowercase(), pace.name.lowercase(), waterGoalMl,
        goal?.let { GoalDto(it.startDate.toString(), it.startKg, it.goalKg, it.goalDate.toString()) },
    )

    private fun PersonDto.toPerson(): Person {
        require(heightCm == null || (heightCm.isFinite() && heightCm > 0)) { "Invalid height in backup" }
        require(waterGoalMl == null || waterGoalMl > 0) { "Invalid water goal in backup" }
        val parsedSex = sex?.let { s ->
            Sex.entries.firstOrNull { it.name.equals(s, ignoreCase = true) } ?: error("Unknown sex value: $s")
        }
        val parsedGoal = goal?.let {
            require(it.startKg.isFinite() && it.startKg > 0 && it.goalKg.isFinite() && it.goalKg > 0) { "Invalid goal weights in backup" }
            Goal(LocalDate.parse(it.startDate), it.startKg, it.goalKg, LocalDate.parse(it.goalDate))
        }
        return Person(
            id, name, parsedSex, birthDate?.let(LocalDate::parse), heightCm,
            healthConnect,
            parsedGoal,
            activity = activity?.let { a -> Activity.entries.firstOrNull { it.name.equals(a, ignoreCase = true) } },
            pace = pace?.let { p -> Pace.entries.firstOrNull { it.name.equals(p, ignoreCase = true) } } ?: Pace.STEADY,
            waterGoalMl = waterGoalMl,
        )
    }

    private fun Reading.toDto(): ReadingDto {
        val c = composition
        val time = OffsetDateTime.ofInstant(Instant.ofEpochMilli(timeMillis), ZoneOffset.ofTotalSeconds(zoneOffsetSeconds))
        return ReadingDto(
            id, time.toString(), personId, weightKg, impedance,
            c.bmi, c.bodyFatPct, c.leanMassKg, c.boneMassKg, c.bodyWaterPct, c.visceralFat, c.bmrKcal,
            c.musclePct, hcStatus.name.lowercase(),
        )
    }

    private fun ReadingDto.toReading(): Reading {
        require(weightKg.isFinite() && weightKg > 0) { "Invalid reading weight in backup" }
        val status = HcStatus.entries.firstOrNull { it.name.equals(healthConnect, ignoreCase = true) }
            ?: error("Unknown reading sync status: $healthConnect")
        val t = OffsetDateTime.parse(time)
        return Reading(
            id, t.toInstant().toEpochMilli(), t.offset.totalSeconds, person, weightKg, impedanceOhm,
            Composition(bmi, bodyFatPct, leanMassKg, boneMassKg, bodyWaterPct, visceralFat, bmrKcal, musclePct),
            status,
        )
    }
}

@Serializable
private data class BackupDto(
    val app: String,
    val version: Int = 1,
    @SerialName("backup_time") val backupTime: String? = null,
    val scale: ScaleDto? = null,
    val people: List<PersonDto> = emptyList(),
    val readings: List<ReadingDto> = emptyList(),
    val activity: List<ActivityDto> = emptyList(),
    val water: List<WaterDto> = emptyList(),
)

@Serializable
private data class WaterDto(
    val id: String,
    val time: String,
    val ml: Int,
    @SerialName("other_app") val otherApp: Boolean = false,
    @SerialName("health_connect") val healthConnect: String = "not_sent",
)

@Serializable
private data class ActivityDto(
    val date: String,
    val steps: Long = 0,
    @SerialName("exercise_min") val exerciseMin: Int = 0,
    @SerialName("active_kcal") val activeKcal: Double? = null,
    val workouts: List<String> = emptyList(),
)

@Serializable
private data class ScaleDto(val address: String?)

@Serializable
private data class PersonDto(
    val id: String,
    val name: String,
    val sex: String? = null,
    @SerialName("birth_date") val birthDate: String? = null,
    @SerialName("height_cm") val heightCm: Double? = null,
    @SerialName("health_connect") val healthConnect: Boolean = false,
    val activity: String? = null,
    val pace: String? = null,
    @SerialName("water_goal_ml") val waterGoalMl: Int? = null,
    val goal: GoalDto? = null,
)

@Serializable
private data class GoalDto(
    @SerialName("start_date") val startDate: String,
    @SerialName("start_kg") val startKg: Double,
    @SerialName("goal_kg") val goalKg: Double,
    @SerialName("goal_date") val goalDate: String,
)

@Serializable
private data class ReadingDto(
    val id: String,
    val time: String,
    val person: String? = null,
    @SerialName("weight_kg") val weightKg: Double,
    @SerialName("impedance_ohm") val impedanceOhm: Int? = null,
    val bmi: Double? = null,
    @SerialName("body_fat_pct") val bodyFatPct: Double? = null,
    @SerialName("lean_mass_kg") val leanMassKg: Double? = null,
    @SerialName("bone_mass_kg") val boneMassKg: Double? = null,
    @SerialName("body_water_pct") val bodyWaterPct: Double? = null,
    @SerialName("visceral_fat") val visceralFat: Double? = null,
    @SerialName("bmr_kcal") val bmrKcal: Double? = null,
    @SerialName("muscle_pct") val musclePct: Double? = null,
    @SerialName("health_connect") val healthConnect: String = "not_sent",
)

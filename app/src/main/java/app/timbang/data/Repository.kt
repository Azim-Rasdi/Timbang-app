package app.timbang.data

import androidx.room.withTransaction
import app.timbang.core.ActivityDay
import app.timbang.core.Backup
import app.timbang.core.BackupCodec
import app.timbang.core.BodyComposition
import app.timbang.core.Composition
import app.timbang.core.HcImport
import app.timbang.core.HcStatus
import app.timbang.core.ManualEntry
import app.timbang.core.Person
import app.timbang.core.Reading
import app.timbang.core.WaterEntry
import app.timbang.core.WeighIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.UUID

class Repository(
    private val db: TimbangDatabase,
    val settings: SettingsStore,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zoneProvider: () -> ZoneId = ZoneId::systemDefault,
) {
    constructor(
        db: TimbangDatabase,
        settings: SettingsStore,
        clock: () -> Long = System::currentTimeMillis,
        zone: ZoneId,
    ) : this(db, settings, clock, { zone })

    private val dao = db.dao()
    private fun currentZone(): ZoneId = zoneProvider()

    /** All readings, oldest first. */
    fun readings(): Flow<List<Reading>> = dao.readings().map { rows -> rows.map { it.toReading() } }

    fun people(): Flow<List<Person>> = dao.people().map { rows -> rows.map { it.toPerson() } }

    suspend fun saveWeighIn(w: WeighIn, person: Person?): Reading {
        val offset = currentZone().rules.getOffset(Instant.ofEpochMilli(w.receivedAtMillis)).totalSeconds
        val base = Reading(UUID.randomUUID().toString(), w.receivedAtMillis, offset, null, w.weightKg, w.impedance,
            BodyComposition.compute(w.weightKg, null, null, null, null), HcStatus.NOT_SENT)
        val r = forPerson(base, person)
        dao.upsertReading(ReadingEntity.from(r))
        return r
    }

    /** A weight typed in by hand: no impedance, so only the BMI is worked out. */
    suspend fun saveManual(person: Person?, timeMillis: Long, weightKg: Double): Reading {
        val offset = currentZone().rules.getOffset(Instant.ofEpochMilli(timeMillis)).totalSeconds
        val base = Reading(ManualEntry.newId(), timeMillis, offset, null, weightKg, null,
            BodyComposition.compute(weightKg, null, null, null, null), HcStatus.NOT_SENT)
        val r = forPerson(base, person)
        dao.upsertReading(ReadingEntity.from(r))
        return r
    }

    /** Moves a reading to another person (or nobody), recomputing what depends on who it is. */
    suspend fun assign(readingId: String, personId: String?) {
        val r = dao.reading(readingId)?.toReading() ?: return
        val person = personId?.let { dao.person(it)?.toPerson() }
        dao.upsertReading(ReadingEntity.from(forPerson(r, person)))
    }

    suspend fun delete(readingId: String) = dao.deleteReading(readingId)

    suspend fun setHcStatus(readingId: String, s: HcStatus) = dao.setHcStatus(readingId, s.name)

    /** Readings still to be written to Health Connect (new or failed before). */
    suspend fun pendingHc(): List<Reading> = dao.pendingHc().map { it.toReading() }

    /** Adds weigh-ins other apps wrote to Health Connect, for the owner; returns how many were new. */
    suspend fun importFromHealthConnect(weights: List<HcImport.Weight>, extras: HcImport.Extras): Int {
        val owner = dao.allPeople().map { it.toPerson() }.firstOrNull { it.sendsToHealthConnect }
        val new = HcImport.plan(weights, extras, dao.allReadings().map { it.toReading() }, owner)
        dao.insertReadingsIfAbsent(new.map(ReadingEntity::from))
        return new.size
    }

    /** The owner's daily movement, oldest first. */
    suspend fun activity(): List<ActivityDay> = dao.allActivity().map { it.toDay() }

    fun activityFlow(): Flow<List<ActivityDay>> = dao.activity().map { rows -> rows.map { it.toDay() } }

    /** Adds or replaces these days (a fresh count from Health Connect replaces the older one). */
    suspend fun saveActivity(days: List<ActivityDay>) = dao.upsertActivity(days.map(ActivityEntity::from))

    /** The owner's drinks, oldest first. */
    suspend fun water(): List<WaterEntry> = dao.allWater().map { it.toEntry() }

    fun waterFlow(): Flow<List<WaterEntry>> = dao.water().map { rows -> rows.map { it.toEntry() } }

    /** Logs a drink now; it waits for Health Connect ([pendingWater]). */
    suspend fun addWater(ml: Int): WaterEntry {
        val now = clock()
        val w = WaterEntry("water-" + UUID.randomUUID(), now, currentZone().rules.getOffset(Instant.ofEpochMilli(now)).totalSeconds, ml)
        dao.upsertWater(listOf(WaterEntity.from(w)))
        return w
    }

    suspend fun deleteWater(id: String) = dao.deleteWater(id)

    suspend fun pendingWater(): List<WaterEntry> = dao.pendingWater().map { it.toEntry() }

    suspend fun setWaterHcStatus(id: String, s: HcStatus) = dao.setWaterHcStatus(id, s.name)

    /** Replaces other apps' drinks logged from [fromMillis] on with [entries] (what Health Connect holds now). */
    suspend fun replaceOtherAppWater(fromMillis: Long, entries: List<WaterEntry>) =
        dao.replaceOtherAppWater(fromMillis, entries.map(WaterEntity::from))

    suspend fun upsertPerson(p: Person) = dao.upsertPerson(PersonEntity.from(p))

    suspend fun snapshot(): Backup {
        val now = OffsetDateTime.ofInstant(Instant.ofEpochMilli(clock()), currentZone())
        return Backup(
            backupTime = now.toString(),
            scaleAddress = settings.scaleAddress.first(),
            people = dao.allPeople().map { it.toPerson() },
            readings = dao.allReadings().map { it.toReading() },
            activity = activity(),
            water = water(),
        )
    }

    /**
     * Restores a backup into whatever is on the phone inside a single database transaction: its people are added
     * or updated (others stay), and only readings not already here are added. Body composition is recalculated,
     * so older files get today's formulas.
     */
    suspend fun restore(b: Backup) {
        db.withTransaction {
            val existingPeople = dao.allPeople().map { it.toPerson() }.associateBy { it.id }
            b.people.forEach { upsertPerson(it) }
            val people = existingPeople + b.people.associateBy { it.id }
            val readings = b.readings.map { r -> r.copy(composition = compositionFor(r, r.personId?.let(people::get))) }
            dao.insertReadingsIfAbsent(readings.map(ReadingEntity::from))
            if (b.water.isNotEmpty()) dao.insertWaterIfAbsent(b.water.map(WaterEntity::from))
            if (b.activity.isNotEmpty()) dao.upsertActivity(b.activity.map(ActivityEntity::from))
        }
        val validMac = b.scaleAddress?.uppercase()?.takeIf(BackupCodec::isValidMac)
        if (validMac != null) settings.setScaleAddress(validMac)
    }

    private fun compositionFor(r: Reading, person: Person?): Composition {
        val localDate = Instant.ofEpochMilli(r.timeMillis).atZone(currentZone()).toLocalDate()
        val computed = BodyComposition.compute(r.weightKg, r.impedance, person?.heightCm, person?.ageOn(localDate), person?.sex)
        // Imported readings carry the other app's body composition: only the BMI depends on who it is.
        return if (r.hcStatus == HcStatus.IMPORTED) r.composition.copy(bmi = computed.bmi) else computed
    }

    private fun forPerson(r: Reading, person: Person?): Reading {
        val composition = compositionFor(r, person)
        val status = when {
            r.hcStatus == HcStatus.IMPORTED -> HcStatus.IMPORTED // already in Health Connect
            person?.sendsToHealthConnect != true -> HcStatus.NOT_SENT
            r.hcStatus == HcStatus.WRITTEN && r.personId == person.id -> HcStatus.WRITTEN
            else -> HcStatus.PENDING
        }
        return r.copy(personId = person?.id, composition = composition, hcStatus = status)
    }
}

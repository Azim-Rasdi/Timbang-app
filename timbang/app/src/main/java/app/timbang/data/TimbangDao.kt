package app.timbang.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface TimbangDao {
    @Query("SELECT * FROM readings ORDER BY timeMillis")
    fun readings(): Flow<List<ReadingEntity>>

    @Query("SELECT * FROM readings ORDER BY timeMillis")
    suspend fun allReadings(): List<ReadingEntity>

    @Query("SELECT * FROM readings WHERE id = :id")
    suspend fun reading(id: String): ReadingEntity?

    @Query("SELECT * FROM readings WHERE hcStatus IN ('PENDING', 'FAILED') ORDER BY timeMillis")
    suspend fun pendingHc(): List<ReadingEntity>

    @Upsert
    suspend fun upsertReading(r: ReadingEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertReadingsIfAbsent(rs: List<ReadingEntity>)

    @Query("UPDATE readings SET hcStatus = :status WHERE id = :id")
    suspend fun setHcStatus(id: String, status: String)

    @Query("DELETE FROM readings WHERE id = :id")
    suspend fun deleteReading(id: String)

    @Query("SELECT * FROM people ORDER BY name")
    fun people(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM people ORDER BY name")
    suspend fun allPeople(): List<PersonEntity>

    @Query("SELECT * FROM people WHERE id = :id")
    suspend fun person(id: String): PersonEntity?

    @Upsert
    suspend fun upsertPersonRow(p: PersonEntity)

    @Query("UPDATE people SET sendsToHealthConnect = 0 WHERE id != :keepId")
    suspend fun clearHealthConnectExcept(keepId: String)

    @Query("DELETE FROM people")
    suspend fun deleteAllPeople()

    /** Only one person's readings go to Health Connect. */
    @Transaction
    suspend fun upsertPerson(p: PersonEntity) {
        if (p.sendsToHealthConnect) clearHealthConnectExcept(p.id)
        upsertPersonRow(p)
    }

    @Transaction
    suspend fun replacePeople(people: List<PersonEntity>) {
        deleteAllPeople()
        people.forEach { upsertPerson(it) }
    }

    @Query("SELECT * FROM activity_days ORDER BY date")
    suspend fun allActivity(): List<ActivityEntity>

    @Query("SELECT * FROM activity_days ORDER BY date")
    fun activity(): Flow<List<ActivityEntity>>

    @Upsert
    suspend fun upsertActivity(days: List<ActivityEntity>)

    @Query("SELECT * FROM water ORDER BY timeMillis")
    fun water(): Flow<List<WaterEntity>>

    @Query("SELECT * FROM water ORDER BY timeMillis")
    suspend fun allWater(): List<WaterEntity>

    @Query("SELECT * FROM water WHERE fromOtherApp = 0 AND hcStatus IN ('PENDING', 'FAILED') ORDER BY timeMillis")
    suspend fun pendingWater(): List<WaterEntity>

    @Upsert
    suspend fun upsertWater(w: List<WaterEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertWaterIfAbsent(w: List<WaterEntity>)

    @Query("UPDATE water SET hcStatus = :status WHERE id = :id")
    suspend fun setWaterHcStatus(id: String, status: String)

    @Query("DELETE FROM water WHERE id = :id")
    suspend fun deleteWater(id: String)

    @Query("DELETE FROM water WHERE fromOtherApp = 1 AND timeMillis >= :fromMillis")
    suspend fun deleteOtherAppWaterSince(fromMillis: Long)

    /** Other apps' drinks from [fromMillis] on are replaced by what Health Connect holds now. */
    @Transaction
    suspend fun replaceOtherAppWater(fromMillis: Long, w: List<WaterEntity>) {
        deleteOtherAppWaterSince(fromMillis)
        upsertWater(w)
    }
}

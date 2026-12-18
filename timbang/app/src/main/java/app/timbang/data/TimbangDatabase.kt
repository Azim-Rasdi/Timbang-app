package app.timbang.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Versions: 1 = app 0.1.0 (and 0.1.1, which added musclePct without bumping the version),
 * 2 = musclePct, 3 = no weight range (people are matched on their latest weigh-in),
 * 4 = activity level and pace, 5 = daily steps and workouts.
 */
@Database(entities = [ReadingEntity::class, PersonEntity::class, ActivityEntity::class], version = 5, exportSchema = true)
abstract class TimbangDatabase : RoomDatabase() {
    abstract fun dao(): TimbangDao

    companion object {
        const val NAME = "timbang.db"

        fun open(context: Context, name: String = NAME): TimbangDatabase =
            Room.databaseBuilder(context, TimbangDatabase::class.java, name)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()

        /** 0.1.0 has no musclePct column and stored lean as weight − fat; 0.1.1 already has both changes. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val hasMuscle = db.query("PRAGMA table_info(`readings`)").use { c ->
                    val col = c.getColumnIndexOrThrow("name")
                    generateSequence { if (c.moveToNext()) c.getString(col) else null }.any { it == "musclePct" }
                }
                if (hasMuscle) return
                db.execSQL("ALTER TABLE `readings` ADD COLUMN `musclePct` REAL")
                db.execSQL(
                    "UPDATE `readings` SET `leanMassKg` = `leanMassKg` - `boneMassKg` " +
                        "WHERE `leanMassKg` IS NOT NULL AND `boneMassKg` IS NOT NULL",
                )
            }
        }

        /** Activity level and pace for the calorie card. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `people` ADD COLUMN `activity` TEXT")
                db.execSQL("ALTER TABLE `people` ADD COLUMN `pace` TEXT")
            }
        }

        /** The owner's daily steps and workouts, read from Health Connect. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `activity_days` (`date` TEXT NOT NULL, `steps` INTEGER NOT NULL, " +
                        "`exerciseMin` INTEGER NOT NULL, `activeKcal` REAL, `workouts` TEXT NOT NULL, PRIMARY KEY(`date`))",
                )
            }
        }

        /** minKg and maxKg are dropped; SQLite needs the table rebuilt for that. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE `people_new` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `sex` TEXT, `birthDate` TEXT, " +
                        "`heightCm` REAL, `sendsToHealthConnect` INTEGER NOT NULL, " +
                        "`goalStartDate` TEXT, `goalStartKg` REAL, `goalKg` REAL, `goalDate` TEXT, PRIMARY KEY(`id`))",
                )
                db.execSQL(
                    "INSERT INTO `people_new` SELECT `id`, `name`, `sex`, `birthDate`, `heightCm`, `sendsToHealthConnect`, " +
                        "`goalStartDate`, `goalStartKg`, `goalKg`, `goalDate` FROM `people`",
                )
                db.execSQL("DROP TABLE `people`")
                db.execSQL("ALTER TABLE `people_new` RENAME TO `people`")
            }
        }
    }
}

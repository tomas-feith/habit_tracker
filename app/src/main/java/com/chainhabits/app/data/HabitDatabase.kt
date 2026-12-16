package com.chainhabits.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.time.LocalDate

class Converters {
    /** Stored as an epoch day so date ranges sort and compare correctly in SQL. */
    @TypeConverter
    fun toDate(value: Long?): LocalDate? = value?.let { LocalDate.ofEpochDay(it) }

    @TypeConverter
    fun fromDate(date: LocalDate?): Long? = date?.toEpochDay()
}

/**
 * Adds the `pauses` table.
 *
 * Purely additive - no existing row is touched - so an upgrade cannot lose history. The
 * column names are quoted because `end` is a SQL keyword.
 */
private val MIGRATION_1_2 =
    object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `pauses` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `habitId` INTEGER NOT NULL,
                    `start` INTEGER NOT NULL,
                    `end` INTEGER,
                    FOREIGN KEY(`habitId`) REFERENCES `habits`(`id`)
                        ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_pauses_habitId` ON `pauses` (`habitId`)")
        }
    }

/**
 * Adds the nullable `note` column to `habits`.
 *
 * A nullable ADD COLUMN needs no default and rewrites no row: every existing habit simply
 * has no note, which is exactly what it had before.
 */
private val MIGRATION_2_3 =
    object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `habits` ADD COLUMN `note` TEXT")
        }
    }

/**
 * Adds the nullable `reason` column to `pauses`.
 *
 * Additive and nullable, like [MIGRATION_2_3]: every pause already recorded simply has no
 * reason, which is exactly the state it was in before the column existed.
 */
private val MIGRATION_3_4 =
    object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `pauses` ADD COLUMN `reason` TEXT")
        }
    }

/**
 * Adds the `past_goals` table.
 *
 * Purely additive, like [MIGRATION_1_2]. Every existing habit starts with no past goals,
 * which judges its whole history against its current goal - exactly what it did before
 * the table existed, so the upgrade changes no outcome the user has already seen.
 */
private val MIGRATION_4_5 =
    object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `past_goals` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `habitId` INTEGER NOT NULL,
                    `lastDay` INTEGER NOT NULL,
                    `cadenceType` TEXT NOT NULL,
                    `cadenceDays` INTEGER NOT NULL,
                    `cadenceTarget` INTEGER NOT NULL,
                    FOREIGN KEY(`habitId`) REFERENCES `habits`(`id`)
                        ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_past_goals_habitId_lastDay` " +
                    "ON `past_goals` (`habitId`, `lastDay`)",
            )
        }
    }

/**
 * Adds the `clusters` table and the nullable `clusterId` column on `habits`.
 *
 * Additive, like the ones before it: every existing habit starts in no cluster, and the home
 * screen then looks exactly as it did. SQLite accepts a foreign key on an added column only
 * because its default is NULL.
 */
private val MIGRATION_5_6 =
    object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `clusters` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `name` TEXT NOT NULL,
                    `color` TEXT NOT NULL,
                    `icon` TEXT NOT NULL,
                    `sortOrder` INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL(
                "ALTER TABLE `habits` ADD COLUMN `clusterId` INTEGER " +
                    "REFERENCES `clusters`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_habits_clusterId` ON `habits` (`clusterId`)",
            )
        }
    }

@Database(
    entities = [
        ClusterEntity::class,
        HabitEntity::class,
        EntryEntity::class,
        PauseEntity::class,
        PastGoalEntity::class,
    ],
    version = HabitDatabase.VERSION,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class HabitDatabase : RoomDatabase() {
    abstract fun habitDao(): HabitDao

    companion object {
        const val VERSION = 6

        const val NAME = "habits.db"

        /**
         * Schema migrations, oldest first.
         *
         * Android's backup restores this same database rather than rebuilding it from a
         * server, so a bad migration corrupts the backup too. Destructive fallback is
         * therefore deliberately never enabled: a missing migration must fail loudly in
         * testing rather than quietly wipe months of data on a real device.
         *
         * To add one:
         *  1. Change the entities and bump [VERSION].
         *  2. Add a `Migration(n, n + 1)` here with the SQL.
         *  3. `MigrationTest` will fail until the schema JSONs and the SQL agree.
         *
         * The exported schema JSONs under `app/schemas` are committed for exactly this
         * reason: they are what the migration test diffs against.
         */
        val MIGRATIONS: List<Migration> =
            listOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)

        @Volatile
        private var instance: HabitDatabase? = null

        fun get(context: Context): HabitDatabase =
            instance ?: synchronized(this) {
                instance ?: build(context).also { instance = it }
            }

        private fun build(context: Context): HabitDatabase =
            Room
                .databaseBuilder(
                    context.applicationContext,
                    HabitDatabase::class.java,
                    NAME,
                ).apply { MIGRATIONS.forEach { addMigrations(it) } }
                .build()
    }
}

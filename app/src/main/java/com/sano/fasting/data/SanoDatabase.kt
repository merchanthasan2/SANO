package com.sano.fasting.data

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.sano.fasting.security.SecureStore
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [
        FastEntity::class, MealEntity::class, WeightEntity::class, MeasurementEntity::class, WaterEntity::class,
        VitalEntity::class, LabResultEntity::class, MedicationEntity::class, MedLogEntity::class,
        ReportEntity::class, ReportFileEntity::class, ReminderEntity::class, CycleEntryEntity::class,
        EmergencyCardEntity::class, HealthProfileEntity::class, WorkoutEntity::class,
        SleepEntity::class, DailyStepsEntity::class, ChartNoteEntity::class,
    ],
    version = 9,
    exportSchema = false,
)
abstract class SanoDatabase : RoomDatabase() {
    abstract fun fastDao(): FastDao
    abstract fun mealDao(): MealDao
    abstract fun weightDao(): WeightDao
    abstract fun measurementDao(): MeasurementDao
    abstract fun waterDao(): WaterDao
    abstract fun healthDao(): HealthDao

    companion object {
        private const val NAME = "sano.db"

        /** Version 2 adds health tracking: vitals, lab results, medications, dose logs and medical reports. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `vitals` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `time` INTEGER NOT NULL, `type` TEXT NOT NULL, `value` REAL NOT NULL, `value2` REAL, `value3` REAL, `context` TEXT, `note` TEXT)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_vitals_time` ON `vitals` (`time`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_vitals_type` ON `vitals` (`type`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `lab_results` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `time` INTEGER NOT NULL, `marker` TEXT NOT NULL, `name` TEXT NOT NULL, `value` REAL NOT NULL, `unit` TEXT NOT NULL, `refLow` REAL, `refHigh` REAL, `reportId` INTEGER, `note` TEXT)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_lab_results_time` ON `lab_results` (`time`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_lab_results_marker` ON `lab_results` (`marker`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_lab_results_reportId` ON `lab_results` (`reportId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `medications` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `dose` TEXT NOT NULL, `purpose` TEXT NOT NULL, `times` TEXT NOT NULL, `instructions` TEXT NOT NULL, `remind` INTEGER NOT NULL, `active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `med_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `medId` INTEGER NOT NULL, `day` INTEGER NOT NULL, `slot` INTEGER NOT NULL, `time` INTEGER NOT NULL, `taken` INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_med_logs_medId` ON `med_logs` (`medId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_med_logs_day` ON `med_logs` (`day`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `reports` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `time` INTEGER NOT NULL, `title` TEXT NOT NULL, `category` TEXT NOT NULL, `provider` TEXT, `note` TEXT)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reports_time` ON `reports` (`time`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `report_files` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `reportId` INTEGER NOT NULL, `fileId` TEXT NOT NULL, `name` TEXT NOT NULL, `mime` TEXT NOT NULL, `size` INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_report_files_reportId` ON `report_files` (`reportId`)")
            }
        }

        /** Version 3 adds medication schedules (daily/weekly/monthly/yearly) and flexible health reminders. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `medications` ADD COLUMN `frequency` TEXT NOT NULL DEFAULT 'daily'")
                db.execSQL("ALTER TABLE `medications` ADD COLUMN `daysOfWeek` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `medications` ADD COLUMN `dayOfMonth` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `medications` ADD COLUMN `monthOfYear` INTEGER NOT NULL DEFAULT 1")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `reminders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`title` TEXT NOT NULL, `kind` TEXT NOT NULL, `frequency` TEXT NOT NULL, " +
                        "`minuteOfDay` INTEGER NOT NULL, `daysOfWeek` TEXT NOT NULL, `dayOfMonth` INTEGER NOT NULL, " +
                        "`monthOfYear` INTEGER NOT NULL, `enabled` INTEGER NOT NULL, `notes` TEXT NOT NULL, " +
                        "`lastCompletedAt` INTEGER, `lastNotifiedAt` INTEGER)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reminders_enabled` ON `reminders` (`enabled`)")
            }
        }

        /** Version 4 adds period & cycle tracking. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `cycle_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`epochDay` INTEGER NOT NULL, `flow` TEXT, `symptoms` TEXT NOT NULL, `mood` TEXT, " +
                        "`ovulationTest` TEXT, `basalTempC` REAL, `note` TEXT)"
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_cycle_entries_epochDay` ON `cycle_entries` (`epochDay`)")
            }
        }

        /** Version 5 records where synced entries came from and when entries were last edited. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_4_5_SQL.forEach(db::execSQL)
            }
        }

        internal val MIGRATION_4_5_SQL: List<String> = buildList {
            listOf("meals", "weights", "measurements", "water", "vitals").forEach { table ->
                add("ALTER TABLE `$table` ADD COLUMN `syncSource` TEXT")
                add("ALTER TABLE `$table` ADD COLUMN `modifiedAt` INTEGER NOT NULL DEFAULT 0")
            }
            // Earlier versions only marked synced vitals in the note.
            add("UPDATE `vitals` SET `syncSource` = 'health_connect' WHERE `note` LIKE 'Synced · %'")
            add("UPDATE `vitals` SET `syncSource` = 'health_connect', `context` = 'resting_min' WHERE `type` = 'heart_rate' AND `note` LIKE 'Resting min (%'")
            add("UPDATE `vitals` SET `syncSource` = 'health_connect', `context` = 'latest' WHERE `type` = 'heart_rate' AND `note` LIKE 'Latest · %'")
            add("UPDATE `vitals` SET `context` = 'live' WHERE `type` = 'heart_rate' AND `note` LIKE 'BLE · %'")
        }

        /** Version 6 gives entries a permanent Health Connect identity that survives a reinstall. */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                listOf("meals", "weights", "measurements", "water", "vitals").forEach { table ->
                    db.execSQL("ALTER TABLE `$table` ADD COLUMN `recordKey` TEXT")
                }
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val texts = listOf("name", "bloodGroup", "allergies", "conditions", "notes", "contactName", "contactPhone", "contact2Name", "contact2Phone")
                db.execSQL("CREATE TABLE IF NOT EXISTS `emergency_card` (`id` INTEGER NOT NULL, " + texts.joinToString("") { "`$it` TEXT NOT NULL, " } + "PRIMARY KEY(`id`))")
            }
        }

        /** Version 8 adds medicine stock, the health profile and exercise. */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `medications` ADD COLUMN `stock` REAL")
                db.execSQL("ALTER TABLE `medications` ADD COLUMN `perDose` REAL NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `medications` ADD COLUMN `packSize` REAL")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `health_profile` (`id` INTEGER NOT NULL, `forWhom` TEXT NOT NULL, `birthYear` INTEGER, `sex` TEXT NOT NULL, " +
                        "`lifeStages` TEXT NOT NULL, `conditions` TEXT NOT NULL, `workoutsPerWeek` INTEGER, `bpPerWeek` INTEGER, `sugarPerWeek` INTEGER, " +
                        "`doctorVisits` TEXT NOT NULL, `completedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
                db.execSQL("CREATE TABLE IF NOT EXISTS `workouts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `time` INTEGER NOT NULL, `kind` TEXT NOT NULL, `minutes` INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_workouts_time` ON `workouts` (`time`)")
            }
        }

        /** Version 9 adds sleep, daily step totals and notes pinned to charts. */
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sleep` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `start` INTEGER NOT NULL, `end` INTEGER NOT NULL, " +
                        "`deepMin` INTEGER, `remMin` INTEGER, `lightMin` INTEGER, `awakeMin` INTEGER, `quality` INTEGER, `note` TEXT, `source` TEXT, `recordKey` TEXT)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sleep_start` ON `sleep` (`start`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `daily_steps` (`epochDay` INTEGER NOT NULL, `steps` INTEGER NOT NULL, PRIMARY KEY(`epochDay`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `chart_notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `time` INTEGER NOT NULL, `text` TEXT NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_chart_notes_time` ON `chart_notes` (`time`)")
            }
        }

        val MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9)

        /** Opens the SQLCipher-encrypted database. The passphrase is random and wrapped by the Android Keystore. */
        fun create(context: Context, secureStore: SecureStore): SanoDatabase {
            System.loadLibrary("sqlcipher")
            val passphrase = secureStore.databasePassphrase { lost ->
                // The key that protects the database is gone (e.g. app data partially cleared); the old file is unreadable.
                Log.w("Sano", "Database key unavailable ($lost); starting with a fresh database")
                context.deleteDatabase(NAME)
            }
            val factory = SupportOpenHelperFactory(passphrase)
            return Room.databaseBuilder(context, SanoDatabase::class.java, NAME)
                .openHelperFactory(factory)
                .addMigrations(*MIGRATIONS)
                .build()
        }
    }
}

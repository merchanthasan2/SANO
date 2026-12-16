package com.sano.fasting.data

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.sano.fasting.security.SecureStore
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [FastEntity::class, MealEntity::class, WeightEntity::class, MeasurementEntity::class, WaterEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class SanoDatabase : RoomDatabase() {
    abstract fun fastDao(): FastDao
    abstract fun mealDao(): MealDao
    abstract fun weightDao(): WeightDao
    abstract fun measurementDao(): MeasurementDao
    abstract fun waterDao(): WaterDao

    companion object {
        private const val NAME = "sano.db"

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
                .build()
        }
    }
}

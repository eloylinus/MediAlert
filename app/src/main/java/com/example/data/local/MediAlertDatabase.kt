package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MedicationAlarmEntity::class,
        AlarmScheduleEntity::class,
        AlarmHistoryEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class MediAlertDatabase : RoomDatabase() {
    abstract fun medicationAlarmDao(): MedicationAlarmDao
    abstract fun alarmHistoryDao(): AlarmHistoryDao

    companion object {
        private const val DATABASE_NAME = "medialert_local.db"

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE medication_alarms ADD COLUMN notes TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE medication_alarms ADD COLUMN daysOfWeekMask INTEGER NOT NULL DEFAULT 127"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `alarm_history` (
                        `historyId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `alarmId` INTEGER NOT NULL,
                        `medicationName` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `scheduledTime` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `eventTimestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var instance: MediAlertDatabase? = null

        fun getInstance(context: Context): MediAlertDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MediAlertDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}

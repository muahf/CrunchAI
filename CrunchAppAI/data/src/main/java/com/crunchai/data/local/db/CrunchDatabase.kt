package com.crunchai.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SoundEventEntity::class,
        PetEntity::class,
        MealEntity::class,
        AnomalyEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class CrunchDatabase : RoomDatabase() {
    abstract fun soundEventDao(): SoundEventDao

    abstract fun petDao(): PetDao

    suspend fun clearAccountData() {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            petDao().clearAll()
            diaryCacheDao().clearMeals()
            diaryCacheDao().clearAnomalies()
            soundEventDao().clearAll()
        }
    }

    abstract fun diaryCacheDao(): DiaryCacheDao

    companion object {
        val MIGRATION_1_2 =
            object : Migration(1, 2) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE pets ADD COLUMN notes TEXT")
                }
            }

        val MIGRATION_2_3 =
            object : Migration(2, 3) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE pets ADD COLUMN photoUrl TEXT")
                }
            }

        val MIGRATION_3_4 =
            object : Migration(3, 4) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE sound_events ADD COLUMN audioUrl TEXT")
                    db.execSQL("ALTER TABLE sound_events ADD COLUMN summary TEXT")
                }
            }
    }
}

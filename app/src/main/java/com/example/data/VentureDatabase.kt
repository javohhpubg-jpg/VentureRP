package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CharacterEntity::class,
        UserPersonaEntity::class,
        ChatSessionEntity::class,
        ChatMessageEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class VentureDatabase : RoomDatabase() {
    abstract fun characterDao(): CharacterDao
    abstract fun userPersonaDao(): UserPersonaDao
    abstract fun chatDao(): ChatDao

    companion object {
        @Volatile
        private var INSTANCE: VentureDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_personas ADD COLUMN tagsCsv TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): VentureDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VentureDatabase::class.java,
                    "venture_rp_local.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

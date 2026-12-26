package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        DubbingProjectEntity::class,
        CharacterSpeakerEntity::class,
        DialogueSegmentEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE dubbing_projects ADD COLUMN trimStartMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE dubbing_projects ADD COLUMN trimEndMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE dubbing_projects ADD COLUMN subtitleEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE dubbing_projects ADD COLUMN subtitleSizeSp REAL NOT NULL DEFAULT 15.0")
                db.execSQL("ALTER TABLE dubbing_projects ADD COLUMN subtitlePosition TEXT NOT NULL DEFAULT 'BOTTOM'")
                db.execSQL("ALTER TABLE dubbing_projects ADD COLUMN exportResolution INTEGER NOT NULL DEFAULT 720")
                db.execSQL("ALTER TABLE dubbing_projects ADD COLUMN audioQuality TEXT NOT NULL DEFAULT 'HIGH'")
                db.execSQL("ALTER TABLE dubbing_projects ADD COLUMN jobWorkId TEXT")
                db.execSQL("ALTER TABLE dubbing_projects ADD COLUMN jobProgressPct INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE dubbing_projects ADD COLUMN jobStage TEXT NOT NULL DEFAULT 'IDLE'")
                db.execSQL("ALTER TABLE dubbing_projects ADD COLUMN jobError TEXT")

                db.execSQL("ALTER TABLE dialogue_segments ADD COLUMN speedOverride REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE dialogue_segments ADD COLUMN toneLabel TEXT NOT NULL DEFAULT 'ปกติ'")
                db.execSQL("ALTER TABLE dialogue_segments ADD COLUMN volumeGain REAL NOT NULL DEFAULT 1.0")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "thaidub_ai.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}

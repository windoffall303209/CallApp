package com.example.touchapplauncher.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [AppEntity::class, VoiceSampleEntity::class],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appDao(): AppDao
    abstract fun voiceSampleDao(): VoiceSampleDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_3 = object : Migration(1, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                rebuildAppsTable(db)
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS voice_samples")
                rebuildAppsTable(db)
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                createVoiceSamplesTable(db)
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "app_launcher.db"
                )
                    .addMigrations(MIGRATION_1_3, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        private fun rebuildAppsTable(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE apps_clean (
                    PackageName TEXT NOT NULL PRIMARY KEY,
                    AppName TEXT NOT NULL,
                    LastUseTime INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO apps_clean (PackageName, AppName, LastUseTime)
                SELECT PackageName, AppName, LastUseTime FROM apps
                """.trimIndent()
            )
            db.execSQL("DROP TABLE apps")
            db.execSQL("ALTER TABLE apps_clean RENAME TO apps")
        }

        private fun createVoiceSamplesTable(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS voice_samples (
                    Id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    TargetPackageName TEXT NOT NULL,
                    TargetName TEXT NOT NULL,
                    DurationMs INTEGER NOT NULL,
                    MfccBlob BLOB NOT NULL,
                    LastUsedTime INTEGER NOT NULL,
                    CreatedAt INTEGER NOT NULL,
                    FOREIGN KEY(TargetPackageName) REFERENCES apps(PackageName) ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_voice_samples_TargetPackageName ON voice_samples(TargetPackageName)")
        }
    }
}

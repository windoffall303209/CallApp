package com.example.touchapplauncher.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {

    @Query("""
        SELECT * FROM apps
        ORDER BY
            CASE WHEN LastUseTime = 0 THEN 1 ELSE 0 END ASC,
            LastUseTime DESC,
            AppName COLLATE NOCASE ASC
    """)
    fun observeApps(): Flow<List<AppEntity>>

    @Query("SELECT * FROM apps")
    suspend fun getAllOnce(): List<AppEntity>

    @Upsert
    suspend fun upsertAll(apps: List<AppEntity>)

    @Query("DELETE FROM apps WHERE PackageName NOT IN (:packages)")
    suspend fun deleteMissing(packages: List<String>)

    @Query("DELETE FROM apps")
    suspend fun deleteAll()

    @Query("UPDATE apps SET LastUseTime = :time WHERE PackageName = :packageName")
    suspend fun updateLastUseTime(packageName: String, time: Long)
}

package com.example.touchapplauncher.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface VoiceSampleDao {

    @Query("SELECT * FROM voice_samples ORDER BY LastUsedTime DESC")
    suspend fun getAllOnce(): List<VoiceSampleEntity>

    @Query("SELECT COUNT(*) FROM voice_samples WHERE TargetPackageName = :packageName")
    suspend fun countForTarget(packageName: String): Int

    @Insert
    suspend fun insert(sample: VoiceSampleEntity): Long

    @Query("UPDATE voice_samples SET LastUsedTime = :time WHERE Id = :id")
    suspend fun updateLastUsedTime(id: Long, time: Long)

    @Query("""
        DELETE FROM voice_samples
        WHERE Id IN (
            SELECT Id FROM voice_samples
            WHERE TargetPackageName = :packageName
            ORDER BY LastUsedTime ASC, CreatedAt ASC
            LIMIT :count
        )
    """)
    suspend fun deleteOldestForTarget(packageName: String, count: Int)

    @Query("DELETE FROM voice_samples WHERE TargetPackageName NOT IN (:packages)")
    suspend fun deleteMissingTargets(packages: List<String>)
}

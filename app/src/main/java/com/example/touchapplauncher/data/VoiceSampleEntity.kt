package com.example.touchapplauncher.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "voice_samples",
    foreignKeys = [
        ForeignKey(
            entity = AppEntity::class,
            parentColumns = ["PackageName"],
            childColumns = ["TargetPackageName"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("TargetPackageName")]
)
data class VoiceSampleEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "Id")
    val id: Long = 0L,

    @ColumnInfo(name = "TargetPackageName")
    val targetPackageName: String,

    @ColumnInfo(name = "TargetName")
    val targetName: String,

    @ColumnInfo(name = "DurationMs")
    val durationMs: Long,

    @ColumnInfo(name = "MfccBlob")
    val mfccBlob: ByteArray,

    @ColumnInfo(name = "LastUsedTime")
    val lastUsedTime: Long,

    @ColumnInfo(name = "CreatedAt")
    val createdAt: Long
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as VoiceSampleEntity

        if (id != other.id) return false
        if (targetPackageName != other.targetPackageName) return false
        if (targetName != other.targetName) return false
        if (durationMs != other.durationMs) return false
        if (!mfccBlob.contentEquals(other.mfccBlob)) return false
        if (lastUsedTime != other.lastUsedTime) return false
        if (createdAt != other.createdAt) return false

        return true
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + targetPackageName.hashCode()
        result = 31 * result + targetName.hashCode()
        result = 31 * result + durationMs.hashCode()
        result = 31 * result + mfccBlob.contentHashCode()
        result = 31 * result + lastUsedTime.hashCode()
        result = 31 * result + createdAt.hashCode()
        return result
    }
}

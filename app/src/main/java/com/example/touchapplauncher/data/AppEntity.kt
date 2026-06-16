package com.example.touchapplauncher.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "apps")
data class AppEntity(
    @PrimaryKey
    @ColumnInfo(name = "PackageName")
    val packageName: String,

    @ColumnInfo(name = "AppName")
    val appName: String,

    @ColumnInfo(name = "LastUseTime")
    val lastUseTime: Long = 0L
)

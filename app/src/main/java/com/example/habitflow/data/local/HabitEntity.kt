package com.example.habitflow.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "habits",
    indices = [
        Index(value = ["cloudId"], unique = true)
    ]
)
data class HabitEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(defaultValue = "''")
    val cloudId: String = UUID.randomUUID().toString(),

    val name: String,
    val description: String = "",
    val emoji: String = "🎯",
    val repeatType: String = "DAILY",

    @ColumnInfo(defaultValue = "''")
    val scheduledDays: String = "",

    val reminderTime: String? = null,
    val isActive: Boolean = true,
    val isCompleted: Boolean = false,

    @ColumnInfo(defaultValue = "0")
    val needsSync: Boolean = true,

    @ColumnInfo(defaultValue = "0")
    val isDeleted: Boolean = false
)
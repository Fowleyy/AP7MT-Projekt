package com.example.habitflow.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface HabitDao {

    @Query("SELECT * FROM habits WHERE isDeleted = 0 ORDER BY id DESC")
    fun getAllHabits(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits")
    suspend fun getAllHabitsIncludingDeleted(): List<HabitEntity>

    @Query("SELECT * FROM habits WHERE id = :id AND isDeleted = 0")
    suspend fun getHabitById(id: Long): HabitEntity?

    @Query("SELECT * FROM habits WHERE id = :id LIMIT 1")
    suspend fun getHabitIncludingDeleted(id: Long): HabitEntity?

    @Query("SELECT * FROM habits WHERE cloudId = :cloudId LIMIT 1")
    suspend fun getHabitByCloudId(cloudId: String): HabitEntity?

    @Insert
    suspend fun insertHabit(habit: HabitEntity): Long

    @Update
    suspend fun updateHabit(habit: HabitEntity)

    @Query("SELECT * FROM habits WHERE needsSync = 1 ORDER BY id ASC")
    suspend fun getHabitsNeedingSync(): List<HabitEntity>

    @Query("UPDATE habits SET needsSync = 0 WHERE id = :id")
    suspend fun markHabitSynced(id: Long)

    /** Vyčistí dirty flag jen tehdy, pokud se návyk během HTTP požadavku nezměnil. */
    @Query(
        "UPDATE habits SET needsSync = 0 WHERE id = :id AND needsSync = 1 " +
            "AND cloudId = :cloudId AND name = :name AND description = :description " +
            "AND emoji = :emoji AND repeatType = :repeatType " +
            "AND scheduledDays = :scheduledDays AND reminderTime IS :reminderTime " +
            "AND isActive = :isActive AND isCompleted = :isCompleted AND isDeleted = :isDeleted"
    )
    suspend fun markHabitSyncedIfUnchanged(
        id: Long,
        cloudId: String,
        name: String,
        description: String,
        emoji: String,
        repeatType: String,
        scheduledDays: String,
        reminderTime: String?,
        isActive: Boolean,
        isCompleted: Boolean,
        isDeleted: Boolean
    ): Int

    @Query("UPDATE habits SET isDeleted = 1, needsSync = 1 WHERE id = :id")
    suspend fun markHabitDeleted(id: Long)

    @Query("DELETE FROM habits WHERE id = :id")
    suspend fun deleteHabitPermanently(id: Long)

    @Query("DELETE FROM habits WHERE id = :id AND cloudId = :cloudId AND isDeleted = 1")
    suspend fun deleteHabitPermanentlyIfStillDeleted(id: Long, cloudId: String): Int

    @Query(
        "SELECT * FROM habits " +
            "WHERE isDeleted = 0 AND reminderTime IS NOT NULL"
    )
    suspend fun getAllHabitsForReminders(): List<HabitEntity>
}

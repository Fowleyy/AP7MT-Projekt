package com.example.habitflow.data.repository

import com.example.habitflow.data.local.HabitCompletionDao
import com.example.habitflow.data.local.HabitCompletionEntity
import com.example.habitflow.data.local.HabitDao
import com.example.habitflow.data.local.HabitEntity
import kotlinx.coroutines.flow.Flow

class HabitRepository(
    private val habitDao: HabitDao,
    private val completionDao: HabitCompletionDao
) {
    fun getAllHabits(): Flow<List<HabitEntity>> = habitDao.getAllHabits()
    suspend fun getAllHabitsIncludingDeleted(): List<HabitEntity> = habitDao.getAllHabitsIncludingDeleted()
    suspend fun getHabitById(id: Long): HabitEntity? = habitDao.getHabitById(id)
    suspend fun getHabitIncludingDeleted(id: Long): HabitEntity? = habitDao.getHabitIncludingDeleted(id)
    suspend fun getHabitByCloudId(cloudId: String): HabitEntity? = habitDao.getHabitByCloudId(cloudId)
    suspend fun insertHabit(habit: HabitEntity): Long = habitDao.insertHabit(habit)
    suspend fun updateHabit(habit: HabitEntity) = habitDao.updateHabit(habit)
    suspend fun getHabitsNeedingSync(): List<HabitEntity> = habitDao.getHabitsNeedingSync()
    suspend fun markHabitSynced(id: Long) = habitDao.markHabitSynced(id)

    suspend fun markHabitSyncedIfUnchanged(habit: HabitEntity): Int =
        habitDao.markHabitSyncedIfUnchanged(
            id = habit.id,
            cloudId = habit.cloudId,
            name = habit.name,
            description = habit.description,
            emoji = habit.emoji,
            repeatType = habit.repeatType,
            scheduledDays = habit.scheduledDays,
            reminderTime = habit.reminderTime,
            isActive = habit.isActive,
            isCompleted = habit.isCompleted,
            isDeleted = habit.isDeleted
        )

    suspend fun markHabitDeleted(id: Long) = habitDao.markHabitDeleted(id)
    suspend fun deleteHabitPermanently(id: Long) = habitDao.deleteHabitPermanently(id)
    suspend fun deleteHabitPermanentlyIfStillDeleted(id: Long, cloudId: String): Int =
        habitDao.deleteHabitPermanentlyIfStillDeleted(id, cloudId)

    fun getAllCompletions(): Flow<List<HabitCompletionEntity>> = completionDao.getAllCompletions()
    fun getCompletionsForHabit(habitId: Long): Flow<List<HabitCompletionEntity>> =
        completionDao.getCompletionsForHabit(habitId)
    suspend fun getCompletion(habitId: Long, date: String): HabitCompletionEntity? =
        completionDao.getCompletion(habitId, date)
    suspend fun getCompletionsForHabitIncludingDeleted(habitId: Long): List<HabitCompletionEntity> =
        completionDao.getCompletionsForHabitIncludingDeletedList(habitId)
    suspend fun isCompletionActive(habitId: Long, date: String): Boolean =
        completionDao.isCompletionActive(habitId, date)
    suspend fun getCompletionIncludingDeleted(habitId: Long, date: String): HabitCompletionEntity? =
        completionDao.getCompletionIncludingDeleted(habitId, date)
    suspend fun insertCompletion(completion: HabitCompletionEntity) = completionDao.insertCompletion(completion)
    suspend fun restoreCompletion(habitId: Long, date: String) = completionDao.restoreCompletion(habitId, date)
    suspend fun restoreCompletionFromCloud(habitId: Long, date: String) =
        completionDao.restoreCompletionFromCloud(habitId, date)
    suspend fun deleteCompletion(habitId: Long, date: String) = completionDao.deleteCompletion(habitId, date)
    suspend fun getCompletionsNeedingSync(): List<HabitCompletionEntity> = completionDao.getCompletionsNeedingSync()
    suspend fun markCompletionSynced(habitId: Long, date: String) =
        completionDao.markCompletionSynced(habitId, date)
    suspend fun markCompletionSyncedIfUnchanged(
        habitId: Long,
        date: String,
        expectedDeleted: Boolean
    ): Int = completionDao.markCompletionSyncedIfUnchanged(habitId, date, expectedDeleted)
    suspend fun markCompletionDeleted(habitId: Long, date: String) =
        completionDao.markCompletionDeleted(habitId, date)
    suspend fun deleteCompletionPermanently(habitId: Long, date: String) =
        completionDao.deleteCompletionPermanently(habitId, date)
    suspend fun deleteCompletionPermanentlyIfStillDeleted(habitId: Long, date: String): Int =
        completionDao.deleteCompletionPermanentlyIfStillDeleted(habitId, date)
}

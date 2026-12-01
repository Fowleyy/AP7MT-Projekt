package com.example.habitflow.data.repository

import com.example.habitflow.data.local.HabitDao
import com.example.habitflow.data.local.HabitEntity
import com.example.habitflow.data.local.HabitCompletionDao
import com.example.habitflow.data.local.HabitCompletionEntity
import kotlinx.coroutines.flow.Flow

class HabitRepository(
    private val habitDao: HabitDao,
    private val completionDao: HabitCompletionDao
) {

    fun getAllHabits(): Flow<List<HabitEntity>> =
        habitDao.getAllHabits()

    suspend fun getHabitById(id: Long): HabitEntity? =
        habitDao.getHabitById(id)

    suspend fun getHabitByCloudId(cloudId: String): HabitEntity? =
        habitDao.getHabitByCloudId(cloudId)

    suspend fun insertHabit(habit: HabitEntity): Long =
        habitDao.insertHabit(habit)

    suspend fun updateHabit(habit: HabitEntity) =
        habitDao.updateHabit(habit)

    suspend fun getHabitsNeedingSync(): List<HabitEntity> =
        habitDao.getHabitsNeedingSync()

    suspend fun markHabitSynced(id: Long) =
        habitDao.markHabitSynced(id)

    suspend fun markHabitDeleted(id: Long) =
        habitDao.markHabitDeleted(id)

    suspend fun deleteHabitPermanently(id: Long) =
        habitDao.deleteHabitPermanently(id)

    fun getAllCompletions(): Flow<List<HabitCompletionEntity>> =
        completionDao.getAllCompletions()

    fun getCompletionsForHabit(habitId: Long): Flow<List<HabitCompletionEntity>> =
        completionDao.getCompletionsForHabit(habitId)

    suspend fun getCompletion(
        habitId: Long,
        date: String
    ): HabitCompletionEntity? =
        completionDao.getCompletion(habitId, date)

    suspend fun isCompletionActive(
        habitId: Long,
        date: String
    ): Boolean =
        completionDao.isCompletionActive(habitId, date)

    suspend fun getCompletionIncludingDeleted(
        habitId: Long,
        date: String
    ): HabitCompletionEntity? =
        completionDao.getCompletionIncludingDeleted(habitId, date)

    suspend fun insertCompletion(completion: HabitCompletionEntity) =
        completionDao.insertCompletion(completion)

    suspend fun restoreCompletion(
        habitId: Long,
        date: String
    ) =
        completionDao.restoreCompletion(habitId, date)

    suspend fun deleteCompletion(habitId: Long, date: String) =
        completionDao.deleteCompletion(habitId, date)

    suspend fun getCompletionsNeedingSync(): List<HabitCompletionEntity> =
        completionDao.getCompletionsNeedingSync()

    suspend fun markCompletionSynced(
        habitId: Long,
        date: String
    ) =
        completionDao.markCompletionSynced(habitId, date)

    suspend fun markCompletionDeleted(
        habitId: Long,
        date: String
    ) =
        completionDao.markCompletionDeleted(habitId, date)

    suspend fun deleteCompletionPermanently(
        habitId: Long,
        date: String
    ) =
        completionDao.deleteCompletionPermanently(habitId, date)
}
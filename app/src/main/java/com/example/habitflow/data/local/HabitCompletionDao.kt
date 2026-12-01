package com.example.habitflow.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HabitCompletionDao {

    @Query(
        "SELECT * FROM habit_completions " +
                "WHERE isDeleted = 0 ORDER BY date ASC"
    )
    fun getAllCompletions(): Flow<List<HabitCompletionEntity>>

    @Query(
        "SELECT * FROM habit_completions " +
                "WHERE habitId = :habitId AND isDeleted = 0"
    )
    fun getCompletionsForHabit(
        habitId: Long
    ): Flow<List<HabitCompletionEntity>>

    @Query(
        "SELECT * FROM habit_completions " +
                "WHERE habitId = :habitId AND date = :date " +
                "AND isDeleted = 0 LIMIT 1"
    )
    suspend fun getCompletion(
        habitId: Long,
        date: String
    ): HabitCompletionEntity?

    @Query(
        "SELECT * FROM habit_completions " +
                "WHERE habitId = :habitId AND date = :date LIMIT 1"
    )
    suspend fun getCompletionIncludingDeleted(
        habitId: Long,
        date: String
    ): HabitCompletionEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCompletion(
        completion: HabitCompletionEntity
    )

    @Query(
        "UPDATE habit_completions " +
                "SET isDeleted = 0, needsSync = 1 " +
                "WHERE habitId = :habitId AND date = :date"
    )
    suspend fun restoreCompletion(
        habitId: Long,
        date: String
    )

    @Query(
        "SELECT * FROM habit_completions WHERE needsSync = 1"
    )
    suspend fun getCompletionsNeedingSync(): List<HabitCompletionEntity>

    @Query(
        "UPDATE habit_completions " +
                "SET needsSync = 0 WHERE habitId = :habitId AND date = :date"
    )
    suspend fun markCompletionSynced(
        habitId: Long,
        date: String
    )

    @Query(
        "UPDATE habit_completions " +
                "SET isDeleted = 1, needsSync = 1 " +
                "WHERE habitId = :habitId AND date = :date"
    )
    suspend fun markCompletionDeleted(
        habitId: Long,
        date: String
    )

    @Query(
        "DELETE FROM habit_completions " +
                "WHERE habitId = :habitId AND date = :date"
    )
    suspend fun deleteCompletionPermanently(
        habitId: Long,
        date: String
    )

    @Query(
        "DELETE FROM habit_completions " +
                "WHERE habitId = :habitId AND date = :date"
    )
    suspend fun deleteCompletion(
        habitId: Long,
        date: String
    )

    @Query(
        "SELECT EXISTS(" +
                "SELECT 1 FROM habit_completions " +
                "WHERE habitId = :habitId " +
                "AND date = :date " +
                "AND isDeleted = 0" +
                ")"
    )
    suspend fun isCompletionActive(
        habitId: Long,
        date: String
    ): Boolean
}
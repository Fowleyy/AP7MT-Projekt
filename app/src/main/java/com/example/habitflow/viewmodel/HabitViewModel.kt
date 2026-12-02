package com.example.habitflow.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.habitflow.data.local.HabitEntity
import com.example.habitflow.data.local.HabitCompletionEntity
import com.example.habitflow.data.repository.HabitRepository
import com.example.habitflow.data.repository.FirestoreApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.time.LocalDate
import kotlin.coroutines.resume
import android.content.Context
import com.example.habitflow.notifications.ReminderScheduler
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.flow.combine
import com.example.habitflow.utils.HabitStreak
import com.example.habitflow.utils.HabitStreakCalculator

class HabitViewModel(
    private val repository: HabitRepository,
    private val context: Context
) : ViewModel() {

    private val firestoreApi = FirestoreApi()

    val habits: StateFlow<List<HabitEntity>> =
        repository.getAllHabits().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val completions: StateFlow<List<HabitCompletionEntity>> =
        repository.getAllCompletions().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val habitStreaks: StateFlow<Map<Long, HabitStreak>> =
        combine(habits, completions) { habitList, completionList ->

            habitList.associate { habit ->
                val completionDates = completionList
                    .filter { it.habitId == habit.id }
                    .map { it.date }

                habit.id to HabitStreakCalculator.calculate(
                    repeatType = habit.repeatType,
                    completionDates = completionDates
                )
            }

        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyMap()
        )

    fun addHabit(
        name: String,
        description: String = "",
        emoji: String = "🎯",
        repeatType: String = "DAILY",
        reminderTime: String? = null,
        scheduledDays: String = ""
    ){
        viewModelScope.launch {
            val newHabit = HabitEntity(
                name = name,
                description = description,
                emoji = emoji,
                repeatType = repeatType,
                reminderTime = reminderTime,
                scheduledDays = scheduledDays,
                needsSync = true
            )

            val habitId = repository.insertHabit(newHabit)
            val savedHabit = newHabit.copy(id = habitId)

            if (savedHabit.reminderTime != null && savedHabit.isActive) {
                ReminderScheduler.scheduleReminder(context, savedHabit)
            }

            Log.d(
                "HabitViewModel",
                "Nový návyk čeká na synchronizaci: ${newHabit.name}"
            )
        }
    }

    fun updateHabit(habit: HabitEntity) {
        viewModelScope.launch {
            val updatedHabit = habit.copy(needsSync = true)
            repository.updateHabit(updatedHabit)

            if (updatedHabit.reminderTime != null && updatedHabit.isActive) {
                ReminderScheduler.scheduleReminder(context, updatedHabit)
            } else {
                ReminderScheduler.cancelReminder(context, updatedHabit.id)
            }

            Log.d(
                "HabitViewModel",
                "Návyk čeká na synchronizaci: ${updatedHabit.name}"
            )
        }
    }

    fun deleteHabit(habit: HabitEntity) {
        viewModelScope.launch {
            ReminderScheduler.cancelReminder(context, habit.id)
            repository.markHabitDeleted(habit.id)

            Log.d(
                "HabitViewModel",
                "Návyk označen ke smazání: ${habit.name}"
            )
        }
    }

    fun toggleHabitCompletion(habit: HabitEntity) {
        viewModelScope.launch {
            val today = LocalDate.now().toString()

            val updatedHabit = habit.copy(
                isCompleted = !habit.isCompleted,
                needsSync = true
            )

            if (habit.isCompleted) {
                repository.markCompletionDeleted(habit.id, today)

                if (habit.reminderTime != null && habit.isActive) {
                    ReminderScheduler.scheduleReminder(
                        context = context,
                        habit = updatedHabit,
                        skipToday = false
                    )
                }

                Log.d(
                    "HabitViewModel",
                    "Dokončení označeno ke smazání: ${habit.name}, $today"
                )
            } else {
                val existingCompletion =
                    repository.getCompletionIncludingDeleted(habit.id, today)

                if (existingCompletion != null) {
                    repository.restoreCompletion(habit.id, today)

                    Log.d(
                        "HabitViewModel",
                        "Dokončení obnoveno: ${habit.name}, $today"
                    )
                } else {
                    repository.insertCompletion(
                        HabitCompletionEntity(
                            habitId = habit.id,
                            date = today,
                            needsSync = true,
                            isDeleted = false
                        )
                    )

                    Log.d(
                        "HabitViewModel",
                        "Nové dokončení čeká na synchronizaci: ${habit.name}, $today"
                    )
                }

                if (habit.reminderTime != null && habit.isActive) {
                    ReminderScheduler.scheduleReminder(
                        context = context,
                        habit = updatedHabit,
                        skipToday = true
                    )
                }
            }

            repository.updateHabit(updatedHabit)
        }
    }

    fun syncHabitsFromFirestore() {
        firestoreApi.getHabits { result ->

            result.onSuccess { cloudHabits ->

                viewModelScope.launch {
                    var importedCount = 0
                    var updatedCount = 0
                    var skippedCount = 0

                    for (cloudHabit in cloudHabits) {

                        val localHabit = repository.getHabitByCloudId(
                            cloudHabit.cloudId
                        )

                        val localId = if (localHabit == null) {
                            importedCount++

                            repository.insertHabit(
                                cloudHabit.copy(needsSync = false)
                            )
                        } else {
                            if (localHabit.needsSync || localHabit.isDeleted) {
                                skippedCount++
                            } else {
                                updatedCount++

                                repository.updateHabit(
                                    cloudHabit.copy(
                                        id = localHabit.id,
                                        needsSync = false
                                    )
                                )
                            }

                            localHabit.id
                        }

                        firestoreApi.getCompletions(cloudHabit.cloudId) { completionResult ->

                            completionResult.onSuccess { cloudDates ->

                                viewModelScope.launch {
                                    var importedCompletions = 0

                                    for (date in cloudDates) {
                                        val existingCompletion =
                                            repository.getCompletion(localId, date)

                                        if (existingCompletion == null) {
                                            repository.insertCompletion(
                                                HabitCompletionEntity(
                                                    habitId = localId,
                                                    date = date,
                                                    needsSync = false,
                                                    isDeleted = false
                                                )
                                            )

                                            importedCompletions++
                                        }
                                    }

                                    Log.d(
                                        "HabitViewModel",
                                        "Historie návyku ${cloudHabit.name}: " +
                                                "načteno ${cloudDates.size}, " +
                                                "nově přidáno $importedCompletions"
                                    )
                                }

                            }.onFailure { error ->
                                Log.e(
                                    "HabitViewModel",
                                    "Načtení historie návyku ${cloudHabit.name} selhalo",
                                    error
                                )
                            }
                        }
                    }

                    Log.d(
                        "HabitViewModel",
                        "Synchronizace návyků dokončena. " +
                                "Nové: $importedCount, " +
                                "aktualizované: $updatedCount, " +
                                "přeskočené lokální změny: $skippedCount"
                    )
                }

            }.onFailure { error ->
                Log.e(
                    "HabitViewModel",
                    "Načtení návyků z Firestore selhalo",
                    error
                )
            }
        }
    }

    fun syncPendingHabits() {
        viewModelScope.launch {
            val pendingHabits = repository.getHabitsNeedingSync()

            for (habit in pendingHabits) {

                if (habit.isDeleted) {
                    firestoreApi.deleteHabit(habit.cloudId) { result ->

                        result.onSuccess {
                            viewModelScope.launch {
                                repository.deleteHabitPermanently(habit.id)

                                Log.d(
                                    "HabitViewModel",
                                    "Návyk smazán z cloudu: ${habit.name}"
                                )
                            }
                        }.onFailure { error ->
                            Log.e(
                                "HabitViewModel",
                                "Smazání návyku z cloudu selhalo: ${habit.name}",
                                error
                            )
                        }
                    }
                } else {
                    firestoreApi.saveHabit(habit) { result ->

                        result.onSuccess {
                            viewModelScope.launch {
                                repository.markHabitSynced(habit.id)

                                Log.d(
                                    "HabitViewModel",
                                    "Návyk synchronizován: ${habit.name}"
                                )
                            }
                        }.onFailure { error ->
                            Log.e(
                                "HabitViewModel",
                                "Odeslání návyku do cloudu selhalo: ${habit.name}",
                                error
                            )
                        }
                    }
                }
            }
        }
    }

    fun syncPendingCompletions() {
        viewModelScope.launch {
            val pendingCompletions =
                repository.getCompletionsNeedingSync()

            for (completion in pendingCompletions) {

                val habit = repository.getHabitById(completion.habitId)

                if (habit == null) {
                    Log.w(
                        "HabitViewModel",
                        "Dokončení nelze synchronizovat: " +
                                "návyk ${completion.habitId} nebyl nalezen"
                    )
                    continue
                }

                if (completion.isDeleted) {

                    firestoreApi.deleteCompletion(
                        habit.cloudId,
                        completion.date
                    ) { result ->

                        result.onSuccess {
                            viewModelScope.launch {
                                repository.deleteCompletionPermanently(
                                    completion.habitId,
                                    completion.date
                                )

                                Log.d(
                                    "HabitViewModel",
                                    "Dokončení smazáno z Firestore: " +
                                            "${habit.name}, ${completion.date}"
                                )
                            }
                        }.onFailure { error ->
                            Log.e(
                                "HabitViewModel",
                                "Smazání dokončení z Firestore selhalo",
                                error
                            )
                        }
                    }

                } else {

                    firestoreApi.saveCompletion(
                        habit.cloudId,
                        completion.date
                    ) { result ->

                        result.onSuccess {
                            viewModelScope.launch {
                                repository.markCompletionSynced(
                                    completion.habitId,
                                    completion.date
                                )

                                Log.d(
                                    "HabitViewModel",
                                    "Dokončení synchronizováno: " +
                                            "${habit.name}, ${completion.date}"
                                )
                            }
                        }.onFailure { error ->
                            Log.e(
                                "HabitViewModel",
                                "Odeslání dokončení do cloudu selhalo",
                                error
                            )
                        }
                    }
                }
            }
        }
    }

    fun synchronizeAll(onResult: (Result<String>) -> Unit) {
        viewModelScope.launch {
            try {
                val result = synchronizeAllInternal()
                onResult(Result.success(result))
            } catch (error: Exception) {
                Log.e(
                    "HabitViewModel",
                    "Synchronizace selhala",
                    error
                )
                onResult(Result.failure(error))
            }
        }
    }

    private suspend fun synchronizeAllInternal(): String {
        var syncedCompletions = 0
        var syncedHabits = 0
        var importedHabits = 0
        var importedCompletions = 0

        val pendingCompletions =
            repository.getCompletionsNeedingSync()

        for (completion in pendingCompletions) {
            val habit = repository.getHabitById(completion.habitId)
                ?: throw Exception(
                    "Návyk ${completion.habitId} nebyl nalezen."
                )

            if (completion.isDeleted) {
                awaitFirestoreResult<String> { callback ->
                    firestoreApi.deleteCompletion(
                        habit.cloudId,
                        completion.date,
                        callback
                    )
                }

                repository.deleteCompletionPermanently(
                    completion.habitId,
                    completion.date
                )
            } else {
                awaitFirestoreResult<String> { callback ->
                    firestoreApi.saveCompletion(
                        habit.cloudId,
                        completion.date,
                        callback
                    )
                }

                repository.markCompletionSynced(
                    completion.habitId,
                    completion.date
                )
            }

            syncedCompletions++
        }

        val pendingHabits = repository.getHabitsNeedingSync()

        for (habit in pendingHabits) {
            if (habit.isDeleted) {
                awaitFirestoreResult<String> { callback ->
                    firestoreApi.deleteHabit(
                        habit.cloudId,
                        callback
                    )
                }

                repository.deleteHabitPermanently(habit.id)
            } else {
                awaitFirestoreResult<String> { callback ->
                    firestoreApi.saveHabit(
                        habit,
                        callback
                    )
                }

                repository.markHabitSynced(habit.id)
            }

            syncedHabits++
        }

        val cloudHabits =
            awaitFirestoreResult<List<HabitEntity>> { callback ->
                firestoreApi.getHabits(callback)
            }

        for (cloudHabit in cloudHabits) {
            val localHabit = repository.getHabitByCloudId(
                cloudHabit.cloudId
            )

            val localId = if (localHabit == null) {
                importedHabits++

                repository.insertHabit(
                    cloudHabit.copy(needsSync = false)
                )
            } else {
                if (!localHabit.needsSync && !localHabit.isDeleted) {
                    repository.updateHabit(
                        cloudHabit.copy(
                            id = localHabit.id,
                            needsSync = false
                        )
                    )
                }

                localHabit.id
            }

            val cloudDates =
                awaitFirestoreResult<List<String>> { callback ->
                    firestoreApi.getCompletions(
                        cloudHabit.cloudId,
                        callback
                    )
                }

            for (date in cloudDates) {
                val existing = repository.getCompletion(localId, date)

                if (existing == null) {
                    repository.insertCompletion(
                        HabitCompletionEntity(
                            habitId = localId,
                            date = date,
                            needsSync = false,
                            isDeleted = false
                        )
                    )

                    importedCompletions++
                }
            }
        }

        return "Synchronizace proběhla úspěšně!\n" +
                "Odeslané návyky: $syncedHabits\n" +
                "Odeslaná dokončení: $syncedCompletions\n" +
                "Stažené návyky: $importedHabits\n" +
                "Stažená dokončení: $importedCompletions"
    }

    private suspend fun <T> awaitFirestoreResult(
        request: ((Result<T>) -> Unit) -> Unit
    ): T {
        return suspendCancellableCoroutine { continuation ->
            request { result ->
                result.fold(
                    onSuccess = { value ->
                        if (continuation.isActive) {
                            continuation.resume(value)
                        }
                    },
                    onFailure = { error ->
                        if (continuation.isActive) {
                            continuation.resumeWithException(error)
                        }
                    }
                )
            }
        }
    }
}
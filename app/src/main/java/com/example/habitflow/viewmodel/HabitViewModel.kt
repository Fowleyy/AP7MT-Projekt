package com.example.habitflow.viewmodel

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.habitflow.data.local.HabitCompletionEntity
import com.example.habitflow.data.local.HabitEntity
import com.example.habitflow.data.repository.FirestoreApi
import com.example.habitflow.data.repository.HabitRepository
import com.example.habitflow.notifications.ReminderScheduler
import com.example.habitflow.utils.HabitStreak
import com.example.habitflow.utils.HabitStreakCalculator
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.suspendCancellableCoroutine
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "HabitViewModel"

enum class SyncStatus {
    IDLE, SYNCING, SUCCESS, ERROR, OFFLINE
}

data class SyncUiState(
    val status: SyncStatus = SyncStatus.IDLE,
    val pendingChanges: Int = 0,
    val lastSyncedAt: Long? = null,
    val lastAttemptAt: Long? = null,
    val message: String = "Synchronizace zatím neproběhla.",
    val details: String? = null,
    val completedItems: Int = 0,
    val totalItems: Int = 0
) {
    val progress: Float
        get() = if (totalItems <= 0) 0f else
            (completedItems.toFloat() / totalItems.toFloat()).coerceIn(0f, 1f)
}

class HabitViewModel(
    private val repository: HabitRepository,
    context: Context
) : ViewModel() {

    private val appContext = context.applicationContext
    private val firestoreApi = FirestoreApi()
    private val syncMutex = Mutex()
    private var automaticSyncDebounceJob: Job? = null

    private val preferences = appContext.getSharedPreferences(
        "habitflow_sync",
        Context.MODE_PRIVATE
    )

    private fun lastSyncPreferenceKey(): String? =
        FirebaseAuth.getInstance().currentUser?.uid?.let { "last_synced_at_$it" }

    private val _syncState = MutableStateFlow(
        SyncUiState(
            lastSyncedAt = lastSyncPreferenceKey()?.let { key ->
                preferences.getLong(key, 0L).takeIf { it > 0L }
            }
        )
    )
    val syncState = _syncState.asStateFlow()

    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val currentDate = MutableStateFlow(LocalDate.now())

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            if (networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
                scheduleAutomaticSync()
            }
        }

        override fun onLost(network: Network) {
            if (!hasInternetConnection() && _syncState.value.status != SyncStatus.SYNCING) {
                _syncState.value = _syncState.value.copy(
                    status = SyncStatus.OFFLINE,
                    message = "Připojení k internetu není dostupné.",
                    details = "Změny zůstávají uložené v telefonu a odešlou se po obnovení připojení."
                )
            }
        }
    }

    init {
        try {
            connectivityManager.registerDefaultNetworkCallback(networkCallback)
        } catch (error: Exception) {
            Log.w(TAG, "Nelze sledovat stav sítě.", error)
        }

        viewModelScope.launch {
            refreshPendingCount()
            if (!hasInternetConnection() && FirebaseAuth.getInstance().currentUser != null) {
                _syncState.value = _syncState.value.copy(
                    status = SyncStatus.OFFLINE,
                    message = "Čekám na připojení k internetu.",
                    details = "Lokální data jsou v bezpečí."
                )
            }
        }

        viewModelScope.launch {
            while (true) {
                delay(30_000)
                refreshCurrentDate()
            }
        }
    }

    val habits: StateFlow<List<HabitEntity>> = repository.getAllHabits().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val completions: StateFlow<List<HabitCompletionEntity>> =
        repository.getAllCompletions().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    /** Návyk se zobrazuje jen ve dnech, kdy má být podle plánu aktivní. */
    val todayHabits: StateFlow<List<HabitEntity>> =
        combine(habits, completions, currentDate) { habitList, completionList, today ->
            val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val weekEnd = weekStart.plusDays(6)

            habitList
                .filter { habit -> isScheduledToday(habit, today) }
                .map { habit ->
                    val dates = completionList.asSequence()
                        .filter { it.habitId == habit.id && !it.isDeleted }
                        .mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }
                        .toList()

                    val completedForPeriod = when (habit.repeatType) {
                        "WEEKLY" -> dates.any { !it.isBefore(weekStart) && !it.isAfter(weekEnd) }
                        "ONCE" -> dates.isNotEmpty()
                        else -> today in dates
                    }
                    habit.copy(isCompleted = completedForPeriod)
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val habitStreaks: StateFlow<Map<Long, HabitStreak>> =
        combine(habits, completions, currentDate) { habitList, completionList, today ->
            habitList.associate { habit ->
                val dates = completionList
                    .filter { it.habitId == habit.id && !it.isDeleted }
                    .map { it.date }
                habit.id to HabitStreakCalculator.calculate(
                    repeatType = habit.repeatType,
                    completionDates = dates,
                    today = today
                )
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyMap()
        )

    private fun isScheduledToday(habit: HabitEntity, date: LocalDate): Boolean {
        if (habit.repeatType != "CUSTOM") return true
        val scheduledDays = habit.scheduledDays
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .toSet()
        return date.dayOfWeek.value in scheduledDays
    }

    private fun refreshCurrentDate() {
        val today = LocalDate.now()
        if (currentDate.value != today) currentDate.value = today
    }

    /**
     * Volá se při návratu aplikace do popředí (Activity ON_RESUME).
     * Přepočítání currentDate automaticky aktualizuje dnešní návyky,
     * checkboxy, denní progres i streaky bez restartování aplikace.
     */
    fun onAppResumed() {
        refreshCurrentDate()
    }

    private fun hasInternetConnection(): Boolean {
        return try {
            val network = connectivityManager.activeNetwork ?: return false
            val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun refreshPendingCount(): Int {
        val count = repository.getHabitsNeedingSync().size +
            repository.getCompletionsNeedingSync().size
        _syncState.value = _syncState.value.copy(pendingChanges = count)
        return count
    }

    private fun scheduleAutomaticSync() {
        automaticSyncDebounceJob?.cancel()
        automaticSyncDebounceJob = viewModelScope.launch {
            delay(1_000)
            if (FirebaseAuth.getInstance().currentUser != null && hasInternetConnection()) {
                synchronizeAll()
            }
        }
    }

    fun addHabit(
        name: String,
        description: String = "",
        emoji: String = "🎯",
        repeatType: String = "DAILY",
        reminderTime: String? = null,
        scheduledDays: String = ""
    ) {
        viewModelScope.launch {
            val newHabit = HabitEntity(
                name = name.trim(),
                description = description.trim(),
                emoji = emoji,
                repeatType = repeatType,
                reminderTime = reminderTime,
                scheduledDays = scheduledDays,
                needsSync = true
            )
            val id = repository.insertHabit(newHabit)
            val savedHabit = newHabit.copy(id = id)

            if (savedHabit.reminderTime != null && savedHabit.isActive) {
                ReminderScheduler.scheduleReminder(appContext, savedHabit)
            }
            refreshPendingCount()
            scheduleAutomaticSync()
        }
    }

    fun updateHabit(habit: HabitEntity) {
        viewModelScope.launch {
            val updated = habit.copy(
                name = habit.name.trim(),
                description = habit.description.trim(),
                needsSync = true
            )
            repository.updateHabit(updated)

            if (updated.reminderTime != null && updated.isActive) {
                ReminderScheduler.scheduleReminder(appContext, updated)
            } else {
                ReminderScheduler.cancelReminder(appContext, updated.id)
            }
            refreshPendingCount()
            scheduleAutomaticSync()
        }
    }

    fun deleteHabit(habit: HabitEntity) {
        viewModelScope.launch {
            ReminderScheduler.cancelReminder(appContext, habit.id)
            repository.markHabitDeleted(habit.id)
            refreshPendingCount()
            scheduleAutomaticSync()
        }
    }

    fun toggleHabitCompletion(habit: HabitEntity) {
        viewModelScope.launch {
            refreshCurrentDate()
            val currentHabit = repository.getHabitById(habit.id) ?: return@launch
            if (!currentHabit.isActive || !isScheduledToday(currentHabit, currentDate.value)) {
                return@launch
            }

            val today = currentDate.value
            val todayString = today.toString()
            val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val weekEnd = weekStart.plusDays(6)

            val allCompletions = repository.getCompletionsForHabitIncludingDeleted(currentHabit.id)
            val activeCompletions = allCompletions.filter { !it.isDeleted }

            val completionToUndo = when (currentHabit.repeatType) {
                "WEEKLY" -> activeCompletions
                    .filter { completion ->
                        val date = runCatching { LocalDate.parse(completion.date) }.getOrNull()
                        date != null && !date.isBefore(weekStart) && !date.isAfter(weekEnd)
                    }
                    .maxByOrNull { it.date }
                "ONCE" -> activeCompletions.maxByOrNull { it.date }
                else -> activeCompletions.firstOrNull { it.date == todayString }
            }

            if (completionToUndo != null) {
                repository.markCompletionDeleted(currentHabit.id, completionToUndo.date)
                if (currentHabit.reminderTime != null && currentHabit.isActive) {
                    ReminderScheduler.scheduleReminder(appContext, currentHabit, skipToday = false)
                }
            } else {
                val existingToday = repository.getCompletionIncludingDeleted(currentHabit.id, todayString)
                if (existingToday != null) {
                    repository.restoreCompletion(currentHabit.id, todayString)
                } else {
                    repository.insertCompletion(
                        HabitCompletionEntity(
                            habitId = currentHabit.id,
                            date = todayString,
                            needsSync = true,
                            isDeleted = false
                        )
                    )
                }
                if (currentHabit.reminderTime != null && currentHabit.isActive) {
                    ReminderScheduler.scheduleReminder(appContext, currentHabit, skipToday = true)
                }
            }

            refreshPendingCount()
            scheduleAutomaticSync()
        }
    }

    /** Ruční i automatické spuštění používají stejný serializovaný synchronizační běh. */
    fun synchronizeAll(onResult: ((Result<String>) -> Unit)? = null) {
        viewModelScope.launch {
            syncMutex.withLock {
                val user = FirebaseAuth.getInstance().currentUser
                if (user == null) {
                    val error = IllegalStateException("Nejdříve se přihlas ke svému účtu.")
                    _syncState.value = _syncState.value.copy(
                        status = SyncStatus.ERROR,
                        message = "Nejsi přihlášený.",
                        details = error.message
                    )
                    onResult?.invoke(Result.failure(error))
                    return@withLock
                }

                val attemptAt = System.currentTimeMillis()
                val accountLastSync = preferences.getLong("last_synced_at_${user.uid}", 0L)
                    .takeIf { it > 0L }
                _syncState.value = _syncState.value.copy(lastSyncedAt = accountLastSync)

                if (!hasInternetConnection()) {
                    refreshPendingCount()
                    val error = IllegalStateException("Internetové připojení není dostupné.")
                    _syncState.value = _syncState.value.copy(
                        status = SyncStatus.OFFLINE,
                        lastAttemptAt = attemptAt,
                        message = "Offline – změny čekají v telefonu.",
                        details = "Aplikace synchronizaci zopakuje po obnovení připojení."
                    )
                    onResult?.invoke(Result.failure(error))
                    return@withLock
                }

                _syncState.value = _syncState.value.copy(
                    status = SyncStatus.SYNCING,
                    lastAttemptAt = attemptAt,
                    message = "Připravuji synchronizaci…",
                    details = null,
                    completedItems = 0,
                    totalItems = 0
                )

                try {
                    val summary = synchronizeAllInternal()
                    val pending = refreshPendingCount()
                    val now = System.currentTimeMillis()
                    lastSyncPreferenceKey()?.let { key ->
                        preferences.edit().putLong(key, now).apply()
                    }

                    _syncState.value = _syncState.value.copy(
                        status = SyncStatus.SUCCESS,
                        pendingChanges = pending,
                        lastSyncedAt = now,
                        message = if (pending == 0) {
                            "Všechna data jsou synchronizována."
                        } else {
                            "Synchronizace proběhla, nové změny ještě čekají."
                        },
                        details = summary
                    )
                    onResult?.invoke(Result.success(summary))

                    if (pending > 0) scheduleAutomaticSync()
                } catch (error: Exception) {
                    if (error is CancellationException) throw error
                    val pending = runCatching { refreshPendingCount() }.getOrDefault(
                        _syncState.value.pendingChanges
                    )
                    val offline = !hasInternetConnection()
                    _syncState.value = _syncState.value.copy(
                        status = if (offline) SyncStatus.OFFLINE else SyncStatus.ERROR,
                        pendingChanges = pending,
                        message = if (offline) {
                            "Připojení se během synchronizace přerušilo."
                        } else {
                            "Synchronizace se nezdařila."
                        },
                        details = error.localizedMessage ?: "Došlo k neočekávané chybě."
                    )
                    Log.e(TAG, "Synchronizace selhala.", error)
                    onResult?.invoke(Result.failure(error))
                }
            }
        }
    }

    private suspend fun synchronizeAllInternal(): String {
        var uploadedHabits = 0
        var uploadedCompletions = 0
        var downloadedHabits = 0
        var downloadedCompletions = 0

        val initialPending = repository.getHabitsNeedingSync().size +
            repository.getCompletionsNeedingSync().size
        _syncState.value = _syncState.value.copy(
            totalItems = initialPending,
            completedItems = 0,
            message = "Odesílám místní změny…"
        )
        var processed = 0

        val pendingHabits = repository.getHabitsNeedingSync()
        for (habit in pendingHabits) {
            if (habit.isDeleted) {
                val completions = repository.getCompletionsForHabitIncludingDeleted(habit.id)
                for (completion in completions) {
                    awaitFirestoreResult<String> { callback ->
                        firestoreApi.deleteCompletion(habit.cloudId, completion.date, callback)
                    }
                    if (completion.needsSync) {
                        processed++
                        updateSyncProgress(processed, initialPending, "Mažu odstraněný návyk…")
                    }
                }
                awaitFirestoreResult<String> { callback ->
                    firestoreApi.deleteHabit(habit.cloudId, callback)
                }
                repository.deleteHabitPermanentlyIfStillDeleted(habit.id, habit.cloudId)
            } else {
                awaitFirestoreResult<String> { callback -> firestoreApi.saveHabit(habit, callback) }
                repository.markHabitSyncedIfUnchanged(habit)
            }
            uploadedHabits++
            processed++
            updateSyncProgress(processed, initialPending, "Synchronizuji návyky…")
        }

        val pendingCompletions = repository.getCompletionsNeedingSync()
        for (completion in pendingCompletions) {
            val habit = repository.getHabitIncludingDeleted(completion.habitId)
                ?: throw IllegalStateException("Návyk pro dokončení ${completion.date} nebyl nalezen.")

            if (habit.isDeleted) continue

            if (completion.isDeleted) {
                awaitFirestoreResult<String> { callback ->
                    firestoreApi.deleteCompletion(habit.cloudId, completion.date, callback)
                }
                repository.deleteCompletionPermanentlyIfStillDeleted(
                    completion.habitId,
                    completion.date
                )
            } else {
                awaitFirestoreResult<String> { callback ->
                    firestoreApi.saveCompletion(habit.cloudId, completion.date, callback)
                }
                repository.markCompletionSyncedIfUnchanged(
                    completion.habitId,
                    completion.date,
                    expectedDeleted = false
                )
            }
            uploadedCompletions++
            processed++
            updateSyncProgress(processed, initialPending, "Synchronizuji dokončení…")
        }

        _syncState.value = _syncState.value.copy(message = "Stahuji změny z cloudu…")
        val cloudHabits = awaitFirestoreResult<List<HabitEntity>> { callback ->
            firestoreApi.getHabits(callback)
        }

        for (cloudHabit in cloudHabits) {
            val localHabit = repository.getHabitByCloudId(cloudHabit.cloudId)
            val localId = if (localHabit == null) {
                downloadedHabits++
                repository.insertHabit(cloudHabit.copy(needsSync = false, isDeleted = false))
            } else {
                if (!localHabit.needsSync && !localHabit.isDeleted) {
                    repository.updateHabit(
                        cloudHabit.copy(
                            id = localHabit.id,
                            needsSync = false,
                            isDeleted = false
                        )
                    )
                }
                localHabit.id
            }

            val cloudDates = awaitFirestoreResult<List<String>> { callback ->
                firestoreApi.getCompletions(cloudHabit.cloudId, callback)
            }
            for (date in cloudDates) {
                val localCompletion = repository.getCompletionIncludingDeleted(localId, date)
                if (localCompletion == null) {
                    repository.insertCompletion(
                        HabitCompletionEntity(
                            habitId = localId,
                            date = date,
                            needsSync = false,
                            isDeleted = false
                        )
                    )
                    downloadedCompletions++
                } else if (localCompletion.isDeleted && !localCompletion.needsSync) {
                    repository.restoreCompletionFromCloud(localId, date)
                }
            }
        }

        return "Odeslané návyky: $uploadedHabits\n" +
            "Odeslaná dokončení: $uploadedCompletions\n" +
            "Stažené návyky: $downloadedHabits\n" +
            "Stažená dokončení: $downloadedCompletions"
    }

    private fun updateSyncProgress(processed: Int, total: Int, message: String) {
        _syncState.value = _syncState.value.copy(
            completedItems = processed,
            totalItems = total,
            message = message
        )
    }

    private suspend fun <T> awaitFirestoreResult(
        request: ((Result<T>) -> Unit) -> Unit
    ): T = suspendCancellableCoroutine { continuation ->
        request { result ->
            result.fold(
                onSuccess = { value ->
                    if (continuation.isActive) continuation.resume(value)
                },
                onFailure = { error ->
                    if (continuation.isActive) continuation.resumeWithException(error)
                }
            )
        }
    }

    override fun onCleared() {
        automaticSyncDebounceJob?.cancel()
        try {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {
        }
        super.onCleared()
    }
}

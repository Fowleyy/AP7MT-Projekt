package com.example.habitflow.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.habitflow.data.local.HabitDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(
        context: Context,
        intent: Intent
    ) {
        val habitId = intent.getLongExtra("habit_id", -1L)

        if (habitId == -1L) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val database = HabitDatabase.getDatabase(appContext)
                val habit = database.habitDao().getHabitById(habitId)

                if (habit == null || !habit.isActive || habit.isDeleted) {
                    ReminderScheduler.cancelReminder(appContext, habitId)
                    return@launch
                }

                val today = LocalDate.now().toString()

                val isCompleted = database.habitCompletionDao()
                    .isCompletionActive(habitId, today)

                if (!isCompleted) {
                    NotificationHelper.showReminder(
                        context = appContext,
                        habitId = habit.id,
                        habitName = habit.name,
                        emoji = habit.emoji
                    )
                }

                ReminderScheduler.scheduleReminder(
                    context = appContext,
                    habit = habit
                )

            } catch (error: Exception) {
                Log.e(
                    "ReminderReceiver",
                    "Zpracování připomínky selhalo",
                    error
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
package com.example.habitflow.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.habitflow.data.local.HabitDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderBootReceiver : BroadcastReceiver() {

    override fun onReceive(
        context: Context,
        intent: Intent
    ) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val database = HabitDatabase.getDatabase(appContext)
                val habits = database.habitDao().getAllHabitsForReminders()

                habits.forEach { habit ->
                    if (habit.reminderTime != null && habit.isActive) {
                        ReminderScheduler.scheduleReminder(
                            appContext,
                            habit
                        )
                    }
                }
            } catch (error: Exception) {
                Log.e(
                    "ReminderBootReceiver",
                    "Obnovení připomínek selhalo",
                    error
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
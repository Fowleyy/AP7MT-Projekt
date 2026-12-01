package com.example.habitflow

import android.Manifest
import android.app.AlarmManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.habitflow.data.local.HabitDatabase
import com.example.habitflow.data.repository.HabitRepository
import com.example.habitflow.navigation.AppNavigation
import com.example.habitflow.notifications.NotificationHelper
import com.example.habitflow.ui.screens.AuthScreen
import com.example.habitflow.viewmodel.AuthViewModel
import com.example.habitflow.viewmodel.HabitViewModel
import com.example.habitflow.viewmodel.HabitViewModelFactory

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        NotificationHelper.createNotificationChannel(applicationContext)

        val database = HabitDatabase.getDatabase(applicationContext)

        val repository = HabitRepository(
            habitDao = database.habitDao(),
            completionDao = database.habitCompletionDao()
        )

        val habitFactory = HabitViewModelFactory(
            repository = repository,
            context = applicationContext
        )

        setContent {
            val context = LocalContext.current

            val authViewModel: AuthViewModel = viewModel()
            val habitViewModel: HabitViewModel =
                viewModel(factory = habitFactory)

            val currentUser by authViewModel.currentUser.collectAsState()

            val exactAlarmLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) {}

            val requestExactAlarm = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val alarmManager =
                        context.getSystemService(ALARM_SERVICE) as AlarmManager

                    if (!alarmManager.canScheduleExactAlarms()) {
                        val intent = Intent(
                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:${context.packageName}")
                        )
                        exactAlarmLauncher.launch(intent)
                    }
                }
            }

            val notificationPermissionLauncher =
                rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) {
                    requestExactAlarm()
                }

            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val permissionGranted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED

                    if (!permissionGranted) {
                        notificationPermissionLauncher.launch(
                            Manifest.permission.POST_NOTIFICATIONS
                        )
                    } else {
                        requestExactAlarm()
                    }
                } else {
                    requestExactAlarm()
                }
            }

            LaunchedEffect(currentUser?.uid) {
                if (currentUser != null) {
                    habitViewModel.syncHabitsFromFirestore()
                    habitViewModel.syncPendingHabits()
                    habitViewModel.syncPendingCompletions()
                }
            }

            MaterialTheme {
                Surface {
                    if (currentUser == null) {
                        AuthScreen(
                            viewModel = authViewModel,
                            onAuthenticated = {}
                        )
                    } else {
                        AppNavigation(
                            habitViewModel = habitViewModel,
                            authViewModel = authViewModel
                        )
                    }
                }
            }
        }
    }
}
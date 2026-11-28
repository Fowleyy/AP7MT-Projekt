package com.example.habitflow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.habitflow.data.local.HabitDatabase
import com.example.habitflow.data.repository.HabitRepository
import com.example.habitflow.navigation.AppNavigation
import com.example.habitflow.ui.screens.AuthScreen
import com.example.habitflow.viewmodel.AuthViewModel
import com.example.habitflow.viewmodel.HabitViewModel
import com.example.habitflow.viewmodel.HabitViewModelFactory

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val database = HabitDatabase.getDatabase(applicationContext)

        val repository = HabitRepository(
            habitDao = database.habitDao(),
            completionDao = database.habitCompletionDao()
        )

        val habitFactory = HabitViewModelFactory(repository)

        setContent {
            val authViewModel: AuthViewModel = viewModel()
            val habitViewModel: HabitViewModel =
                viewModel(factory = habitFactory)

            val currentUser by authViewModel.currentUser.collectAsState()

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
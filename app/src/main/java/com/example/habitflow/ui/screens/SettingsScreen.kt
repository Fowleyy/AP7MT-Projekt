package com.example.habitflow.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.habitflow.data.repository.FirestoreApi
import com.example.habitflow.viewmodel.AuthViewModel
import com.example.habitflow.viewmodel.HabitViewModel

private val DarkGreen = Color(0xFF244A3A)
private val Gray = Color(0xFF929B94)

@Composable
fun SettingsScreen(
    authViewModel: AuthViewModel,
    habitViewModel: HabitViewModel
) {
    val currentUser by authViewModel.currentUser.collectAsState()

    val firestoreApi = remember { FirestoreApi() }

    var testResult by remember { mutableStateOf("") }
    var isTesting by remember { mutableStateOf(false) }

    var syncResult by remember { mutableStateOf("") }
    var isSyncing by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Nastavení",
            style = MaterialTheme.typography.headlineMedium,
            color = DarkGreen
        )

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = "Přihlášený účet",
            style = MaterialTheme.typography.titleMedium,
            color = DarkGreen
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = currentUser?.email ?: "Neznámý uživatel",
            color = Gray
        )

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = {
                isTesting = true
                testResult = ""

                firestoreApi.createTestDocument { result ->
                    isTesting = false

                    testResult = result.fold(
                        onSuccess = { it },
                        onFailure = {
                            "Chyba: ${it.message}"
                        }
                    )
                }
            },
            enabled = !isTesting,
            colors = ButtonDefaults.buttonColors(
                containerColor = DarkGreen
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (isTesting) "Testuji..." else "Otestovat Firestore"
            )
        }

        if (testResult.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = testResult,
                color = DarkGreen
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                isSyncing = true
                syncResult = "Synchronizace probíhá..."

                habitViewModel.synchronizeAll { result ->
                    isSyncing = false

                    syncResult = result.fold(
                        onSuccess = { it },
                        onFailure = {
                            "Synchronizace se nezdařila: ${it.message}"
                        }
                    )
                }
            },
            enabled = !isSyncing,
            colors = ButtonDefaults.buttonColors(
                containerColor = DarkGreen
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (isSyncing) {
                    "Synchronizuji..."
                } else {
                    "Synchronizovat data"
                }
            )
        }

        if (syncResult.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = syncResult,
                color = if (syncResult.startsWith("Synchronizace proběhla")) {
                    DarkGreen
                } else {
                    Gray
                }
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = {
                authViewModel.logout()
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = DarkGreen
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Odhlásit se")
        }
    }
}
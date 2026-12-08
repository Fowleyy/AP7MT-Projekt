package com.example.habitflow.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.habitflow.viewmodel.AuthViewModel
import com.example.habitflow.viewmodel.HabitViewModel
import com.example.habitflow.viewmodel.SyncStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val DarkGreen = Color(0xFF244A3A)
private val Gray = Color(0xFF929B94)
private val LightGreen = Color(0xFFE2EDE4)

@Composable
fun SettingsScreen(
    authViewModel: AuthViewModel,
    habitViewModel: HabitViewModel
) {
    val currentUser by authViewModel.currentUser.collectAsState()
    val syncState by habitViewModel.syncState.collectAsState()

    fun formatTime(value: Long?): String = value?.let {
        SimpleDateFormat("d. M. yyyy 'v' HH:mm", Locale("cs", "CZ")).format(Date(it))
    } ?: "Zatím neproběhla"

    val statusColor = when (syncState.status) {
        SyncStatus.SUCCESS -> DarkGreen
        SyncStatus.SYNCING -> Color(0xFFB7791F)
        SyncStatus.ERROR -> Color(0xFFB3261E)
        SyncStatus.OFFLINE -> Color(0xFF8A6D3B)
        SyncStatus.IDLE -> Gray
    }

    val statusTitle = when (syncState.status) {
        SyncStatus.SUCCESS -> if (syncState.pendingChanges == 0) {
            "Všechna data jsou aktuální"
        } else {
            "Čekají nové změny"
        }
        SyncStatus.SYNCING -> "Synchronizace probíhá"
        SyncStatus.ERROR -> "Synchronizace se nezdařila"
        SyncStatus.OFFLINE -> "Bez internetového připojení"
        SyncStatus.IDLE -> if (syncState.pendingChanges > 0) {
            "Čeká na synchronizaci"
        } else {
            "Synchronizace připravena"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = "Nastavení",
            style = MaterialTheme.typography.headlineMedium,
            color = DarkGreen
        )
        Spacer(Modifier.height(24.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(Modifier.padding(18.dp)) {
                Text("Synchronizace", style = MaterialTheme.typography.titleLarge, color = DarkGreen)
                Spacer(Modifier.height(14.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = statusColor.copy(alpha = 0.12f)
                    ) {
                        Box(Modifier.padding(5.dp)) {
                            Surface(
                                modifier = Modifier.width(8.dp).height(8.dp),
                                shape = RoundedCornerShape(50),
                                color = statusColor
                            ) {}
                        }
                    }
                    Text(statusTitle, color = statusColor, style = MaterialTheme.typography.titleMedium)
                }

                Spacer(Modifier.height(8.dp))
                Text(syncState.message, color = Gray, style = MaterialTheme.typography.bodyMedium)

                if (syncState.status == SyncStatus.SYNCING) {
                    Spacer(Modifier.height(14.dp))
                    if (syncState.totalItems > 0) {
                        LinearProgressIndicator(
                            progress = { syncState.progress },
                            modifier = Modifier.fillMaxWidth(),
                            color = DarkGreen,
                            trackColor = LightGreen
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(
                            "${syncState.completedItems} / ${syncState.totalItems} změn",
                            color = Gray,
                            style = MaterialTheme.typography.labelSmall
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = DarkGreen,
                            trackColor = LightGreen
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))
                HorizontalDivider(color = LightGreen)
                Spacer(Modifier.height(14.dp))

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Čekající změny", color = Gray)
                    Text(syncState.pendingChanges.toString(), color = DarkGreen, style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Poslední pokus", color = Gray)
                    Spacer(Modifier.width(12.dp))
                    Text(formatTime(syncState.lastAttemptAt), color = DarkGreen, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Poslední úspěch", color = Gray)
                    Spacer(Modifier.width(12.dp))
                    Text(formatTime(syncState.lastSyncedAt), color = DarkGreen, style = MaterialTheme.typography.bodyMedium)
                }

                if (!syncState.details.isNullOrBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(syncState.details!!, color = Gray, style = MaterialTheme.typography.bodySmall)
                }

                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = { habitViewModel.synchronizeAll() },
                    enabled = syncState.status != SyncStatus.SYNCING,
                    colors = ButtonDefaults.buttonColors(containerColor = DarkGreen),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (syncState.status == SyncStatus.SYNCING) "Synchronizuji…" else "Synchronizovat nyní")
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Text("Přihlášený účet", style = MaterialTheme.typography.titleMedium, color = DarkGreen)
                Spacer(Modifier.height(8.dp))
                Text(currentUser?.email ?: "Neznámý uživatel", color = Gray)
            }
        }

        Spacer(Modifier.height(24.dp))
        OutlinedButton(
            onClick = { authViewModel.logout() },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = DarkGreen)
        ) {
            Text("Odhlásit se")
        }
    }
}

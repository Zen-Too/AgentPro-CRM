package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Reminder
import com.example.data.model.ReminderStatus
import com.example.data.model.ReminderType
import com.example.data.model.UiState
import com.example.data.util.Formatters
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateBanner
import com.example.ui.components.InfoBanner
import com.example.ui.components.ReminderStatusBadge
import com.example.ui.theme.MonoDataStyle

private enum class ReminderTab(val label: String) {
    TODAY("Due Today"),
    UPCOMING("Upcoming"),
    OVERDUE("Overdue"),
    COMPLETED("Completed"),
}

@Composable
fun RemindersScreen(
    remindersState: UiState<List<Reminder>>,
    hasNotificationPermission: Boolean,
    onCreateReminder: (Reminder) -> Unit,
    onUpdateStatus: (Reminder, ReminderStatus, postponedUntil: String, note: String) -> Unit,
    onOpenNotificationSettings: () -> Unit,
) {
    var selectedTab by remember { mutableStateOf(ReminderTab.TODAY) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var postponeTarget by remember { mutableStateOf<Reminder?>(null) }
    var notifGrantedLocal by remember(hasNotificationPermission) { mutableStateOf(hasNotificationPermission) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifGrantedLocal = granted
    }

    val today = remember { Formatters.todayIso() }
    val reminders = (remindersState as? UiState.Success)?.data.orEmpty()

    val counts = remember(reminders, today) {
        mapOf(
            ReminderTab.TODAY to reminders.count {
                it.statusEnum in listOf(ReminderStatus.PENDING, ReminderStatus.POSTPONED) &&
                    it.postponedUntil.ifBlank { it.dueDate } == today
            },
            ReminderTab.UPCOMING to reminders.count {
                it.statusEnum in listOf(ReminderStatus.PENDING, ReminderStatus.POSTPONED) &&
                    it.postponedUntil.ifBlank { it.dueDate } > today
            },
            ReminderTab.OVERDUE to reminders.count {
                it.statusEnum in listOf(ReminderStatus.PENDING, ReminderStatus.POSTPONED) &&
                    Formatters.isValidIsoDate(it.postponedUntil.ifBlank { it.dueDate }) &&
                    it.postponedUntil.ifBlank { it.dueDate } < today
            },
            ReminderTab.COMPLETED to reminders.count {
                it.statusEnum in listOf(ReminderStatus.COMPLETED, ReminderStatus.DISMISSED)
            },
        )
    }

    val filtered = remember(reminders, selectedTab, today) {
        reminders.filter { r ->
            val eff = r.postponedUntil.ifBlank { r.dueDate }
            val active = r.statusEnum in listOf(ReminderStatus.PENDING, ReminderStatus.POSTPONED)
            when (selectedTab) {
                ReminderTab.TODAY -> active && eff == today
                ReminderTab.UPCOMING -> active && eff > today
                ReminderTab.OVERDUE -> active && Formatters.isValidIsoDate(eff) && eff < today
                ReminderTab.COMPLETED -> !active
            }
        }
    }

    if (showCreateDialog) {
        CreateReminderDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { title, dueDate, note ->
                showCreateDialog = false
                onCreateReminder(
                    Reminder(
                        title = title,
                        reminderType = ReminderType.CUSTOMER_TASK.name,
                        dueDate = dueDate,
                        leadDaysBefore = 0L,
                        status = ReminderStatus.PENDING.name,
                        followUpNote = note,
                    )
                )
            },
        )
    }

    postponeTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { postponeTarget = null },
            title = { Text("Postpone follow-up") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(target.title, style = MaterialTheme.typography.titleSmall)
                    Text("Choose a new reminder date:", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            onUpdateStatus(target, ReminderStatus.POSTPONED, Formatters.offsetDaysIso(today, 1), target.followUpNote)
                            postponeTarget = null
                        }) { Text("+1 Day") }
                        OutlinedButton(onClick = {
                            onUpdateStatus(target, ReminderStatus.POSTPONED, Formatters.offsetDaysIso(today, 3), target.followUpNote)
                            postponeTarget = null
                        }) { Text("+3 Days") }
                        OutlinedButton(onClick = {
                            onUpdateStatus(target, ReminderStatus.POSTPONED, Formatters.offsetDaysIso(today, 7), target.followUpNote)
                            postponeTarget = null
                        }) { Text("+7 Days") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { postponeTarget = null }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_reminder_fab"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add reminder task")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Reminders", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Premium due tracker & follow-up tasks",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onOpenNotificationSettings) {
                    Text("Preferences")
                }
            }
            Spacer(Modifier.height(10.dp))

            InfoBanner(
                text = "Completing a reminder logs your follow-up only. It never marks a premium as paid — verify payments separately.",
            )
            Spacer(Modifier.height(10.dp))

            if (!notifGrantedLocal && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ElevatedLedgerCard {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.NotificationsOff, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable local alerts", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Notifications alert you at 9:00 AM on scheduled due dates. No SMS or call-log permission used.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier.testTag("enable_notifications_button"),
                        ) {
                            Text("Allow")
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ReminderTab.entries) { tab ->
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        label = { Text("${tab.label} (${counts[tab] ?: 0})") },
                        modifier = Modifier.testTag("reminder_tab_${tab.name.lowercase()}"),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            when (remindersState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> ErrorStateBanner(remindersState.message)
                is UiState.Success -> {
                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Outlined.NotificationsActive,
                            title = "No ${selectedTab.label.lowercase()} reminders",
                            description = "Add a custom task using + or generate reminders automatically from any policy detail screen.",
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 96.dp),
                        ) {
                            items(filtered, key = { it.id }) { reminder ->
                                val eff = reminder.postponedUntil.ifBlank { reminder.dueDate }
                                val isOverdue = Formatters.isValidIsoDate(eff) && eff < today &&
                                    reminder.statusEnum in listOf(ReminderStatus.PENDING, ReminderStatus.POSTPONED)
                                ElevatedLedgerCard {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            ReminderStatusBadge(reminder.statusEnum, isOverdue = isOverdue)
                                            Text(
                                                Formatters.displayDate(eff),
                                                style = MonoDataStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(reminder.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                                        if (reminder.customerNameSnapshot.isNotBlank() || reminder.policyNumberSnapshot.isNotBlank()) {
                                            Text(
                                                listOfNotNull(
                                                    reminder.customerNameSnapshot.takeIf { it.isNotBlank() },
                                                    reminder.policyNumberSnapshot.takeIf { it.isNotBlank() }?.let { "Policy #$it" },
                                                ).joinToString(" • "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        if (reminder.followUpNote.isNotBlank()) {
                                            Text(reminder.followUpNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (reminder.statusEnum in listOf(ReminderStatus.PENDING, ReminderStatus.POSTPONED)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Button(
                                                    onClick = { onUpdateStatus(reminder, ReminderStatus.COMPLETED, "", reminder.followUpNote) },
                                                    modifier = Modifier.weight(1f),
                                                ) {
                                                    Icon(Icons.Outlined.CheckCircle, contentDescription = null)
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Complete")
                                                }
                                                OutlinedButton(
                                                    onClick = { postponeTarget = reminder },
                                                    modifier = Modifier.weight(1f),
                                                ) {
                                                    Icon(Icons.Outlined.Schedule, contentDescription = null)
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Postpone")
                                                }
                                            }
                                            TextButton(
                                                onClick = { onUpdateStatus(reminder, ReminderStatus.DISMISSED, "", reminder.followUpNote) },
                                                modifier = Modifier.align(Alignment.End),
                                            ) {
                                                Text("Dismiss")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateReminderDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, dueDate: String, note: String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf(Formatters.todayIso()) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Follow-up Task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                error?.let { ErrorStateBanner(it) }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; error = null },
                    label = { Text("Task title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it; error = null },
                    label = { Text("Due date (YYYY-MM-DD) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Notes") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                when {
                    title.isBlank() -> error = "Enter a title."
                    !Formatters.isValidIsoDate(dueDate.trim()) -> error = "Use YYYY-MM-DD format."
                    else -> onSave(title.trim(), dueDate.trim(), note.trim())
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

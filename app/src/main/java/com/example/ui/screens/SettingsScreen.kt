package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AgentProfile
import com.example.data.model.AuditEvent
import com.example.data.model.UiState
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.InfoBanner
import com.example.ui.components.SectionHeader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    profileState: UiState<AgentProfile?>,
    auditState: UiState<List<AuditEvent>>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSaveProfile: (AgentProfile) -> Unit,
    onBuildExportJson: () -> String,
    onDeleteAllData: () -> Unit,
    onSignOut: () -> Unit,
    onOpenPlayReadiness: () -> Unit = {},
) {
    val context = LocalContext.current
    val profile = (profileState as? UiState.Success)?.data
    val audits = (auditState as? UiState.Success)?.data.orEmpty()

    var displayName by remember(profile) { mutableStateOf(profile?.displayName ?: "") }
    var mobile by remember(profile) { mutableStateOf(profile?.mobile ?: "") }
    var agentCode by remember(profile) { mutableStateOf(profile?.agentCode ?: "") }
    var branchName by remember(profile) { mutableStateOf(profile?.branchName ?: "") }
    var selectedLeadDays by remember(profile) { mutableStateOf((profile?.leadDays ?: listOf(15, 7, 3, 0)).toSet()) }
    var overdueEnabled by remember(profile) { mutableStateOf(profile?.overdueFollowUpEnabled ?: true) }
    var notificationsEnabled by remember(profile) { mutableStateOf(profile?.notificationsEnabled ?: true) }

    var showAuditDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    if (showAuditDialog) {
        AlertDialog(
            onDismissRequest = { showAuditDialog = false },
            title = { Text("Agent Audit Log (${audits.size})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (audits.isEmpty()) {
                        Text("No audit events recorded yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        audits.take(15).forEach { e ->
                            Column {
                                Text(e.summary, style = MaterialTheme.typography.bodySmall)
                                Text(e.eventType.replace("_", " "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAuditDialog = false }) { Text("Close") }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete all account data?") },
            text = {
                Text("This permanently removes all your clients, policies, document metadata, reminders, audit logs, and private local vault scans from this account and signs you out.")
            },
            confirmButton = {
                Button(
                    onClick = { showDeleteDialog = false; onDeleteAllData() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Delete Everything") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Settings & Privacy") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 36.dp),
        ) {
            item { SectionHeader(title = "Agent Profile", subtitle = profile?.email ?: "Signed-in account") }
            item {
                ElevatedLedgerCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text("Advisor Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = mobile,
                            onValueChange = { mobile = it },
                            label = { Text("Mobile") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = agentCode,
                                onValueChange = { agentCode = it },
                                label = { Text("Advisor Code") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = branchName,
                                onValueChange = { branchName = it },
                                label = { Text("Branch") },
                                singleLine = true,
                                modifier = Modifier.weight(1.2f),
                            )
                        }
                    }
                }
            }

            item { SectionHeader(title = "Reminder Schedule", subtitle = "Lead days before each policy next due date") }
            item {
                ElevatedLedgerCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf(15, 7, 3, 1, 0)) { day ->
                                FilterChip(
                                    selected = day in selectedLeadDays,
                                    onClick = {
                                        selectedLeadDays = if (day in selectedLeadDays) {
                                            (selectedLeadDays - day).ifEmpty { setOf(0) }
                                        } else selectedLeadDays + day
                                    },
                                    label = { Text(if (day == 0) "On due date" else "$day days") },
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Overdue follow-up alert (+3d)", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = overdueEnabled, onCheckedChange = { overdueEnabled = it })
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Local device notifications", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = notificationsEnabled, onCheckedChange = { notificationsEnabled = it })
                        }
                        Button(
                            onClick = {
                                val base = profile ?: AgentProfile()
                                onSaveProfile(
                                    base.copy(
                                        displayName = displayName.trim().ifBlank { "Insurance Advisor" },
                                        mobile = mobile.trim(),
                                        agentCode = agentCode.trim(),
                                        branchName = branchName.trim(),
                                        leadDaysCsv = selectedLeadDays.sortedDescending().joinToString(","),
                                        overdueFollowUpEnabled = overdueEnabled,
                                        notificationsEnabled = notificationsEnabled,
                                    )
                                )
                            },
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth().testTag("save_profile_button"),
                        ) {
                            if (isBusy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            else Text("Save Profile & Preferences")
                        }
                    }
                }
            }

            item { SectionHeader(title = "Privacy & Google Play Safety") }
            item {
                ElevatedLedgerCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.PrivacyTip, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Data Processing Summary", style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            "• Per-agent isolation: Firestore security rules lock every record (clients, leads, policies, tasks, templates, logs, payments, families, servicing, commissions, AI audit logs) to your authenticated UID.\n" +
                                "• On-device OCR: Document text recognition runs locally via Google ML Kit; scanned images never leave your phone.\n" +
                                "• Optional AI assistant & doc intelligence: Uses Firebase AI Logic (Gemini) protected by Firebase App Check. Only minimized text snapshots are sent when you tap an AI button; medical details are redacted and records are never used for model training.\n" +
                                "• Compliant messaging: Zero SMS, contacts, or call-log permissions. No unofficial WhatsApp automation. Promotional & service templates enforce opt-in/opt-out checks and honest status tracking.\n" +
                                "• Original documents: Stored inside app-private internal storage only (never public gallery).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        InfoBanner(text = stringResource(R.string.disclaimer_independence))
                    }
                }
            }

            item { SectionHeader(title = "Data Controls & Support") }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onOpenPlayReadiness,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_play_readiness_button"),
                    ) {
                        Icon(Icons.Outlined.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Play Store Readiness & Listing Pack")
                    }
                    OutlinedButton(
                        onClick = { showAuditDialog = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("View Audit Log (${audits.size})")
                    }
                    OutlinedButton(
                        onClick = {
                            val json = onBuildExportJson()
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/json"
                                putExtra(Intent.EXTRA_SUBJECT, "AgentPro CRM Data Export")
                                putExtra(Intent.EXTRA_TEXT, json)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Export Agent Data (JSON)"))
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("export_data_button"),
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export All Data (Phase 1–3 JSON)")
                    }
                    ElevatedLedgerCard {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.SupportAgent, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Support Contact", style = MaterialTheme.typography.titleSmall)
                                Text(stringResource(R.string.support_email), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { showDeleteDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("delete_all_data_button"),
                    ) {
                        Icon(Icons.Outlined.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Delete All Account Data")
                    }
                    Button(
                        onClick = onSignOut,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.sign_out))
                    }
                }
            }
        }
    }
}

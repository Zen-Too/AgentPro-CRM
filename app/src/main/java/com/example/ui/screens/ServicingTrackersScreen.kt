package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Policy
import com.example.data.model.ServicingCase
import com.example.data.model.ServicingCaseType
import com.example.data.model.ServicingStatus
import com.example.data.model.UiState
import com.example.data.util.Formatters
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateBanner
import com.example.ui.components.InfoBanner
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoDataStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServicingTrackersScreen(
    casesState: UiState<List<ServicingCase>>,
    policies: List<Policy>,
    onSaveCase: (ServicingCase) -> Unit,
    onBack: () -> Unit,
) {
    var selectedType by remember { mutableStateOf<ServicingCaseType?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var revealedIds by remember { mutableStateOf(setOf<String>()) }

    if (showDialog) {
        CreateServicingCaseDialog(
            policies = policies,
            onDismiss = { showDialog = false },
            onSave = { item ->
                showDialog = false
                onSaveCase(item)
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Policy Servicing Trackers") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_servicing_case_fab"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add servicing case")
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp)) {
            InfoBanner(
                text = "Agent-entered tracking checklists for revivals, maturities, claims, medical exams, and loans. Verify all official statuses, loan eligibility, and amounts through authorized insurer sources.",
                isWarning = true,
            )
            Spacer(Modifier.height(10.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedType == null,
                        onClick = { selectedType = null },
                        label = { Text("All") },
                    )
                }
                items(ServicingCaseType.entries) { type ->
                    FilterChip(
                        selected = selectedType == type,
                        onClick = { selectedType = if (selectedType == type) null else type },
                        label = { Text(type.label.substringBefore(" ")) },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            when (casesState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                is UiState.Error -> ErrorStateBanner(casesState.message)
                is UiState.Success -> {
                    val filtered = casesState.data.filter { selectedType == null || it.caseTypeEnum == selectedType }
                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Outlined.FolderCopy,
                            title = "No servicing cases yet",
                            description = "Track pending documents, medical appointments, revivals, maturity claims, and loan enquiries.",
                            action = { Button(onClick = { showDialog = true }) { Text("Add Case") } }
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 96.dp),
                        ) {
                            items(filtered, key = { it.id }) { item ->
                                val isMasked = item.restrictedSensitive && item.id !in revealedIds
                                ElevatedLedgerCard {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(item.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                                            if (item.restrictedSensitive) {
                                                IconButton(onClick = {
                                                    revealedIds = if (isMasked) revealedIds + item.id else revealedIds - item.id
                                                }) {
                                                    Icon(
                                                        if (isMasked) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                                        contentDescription = if (isMasked) "Reveal sensitive details" else "Hide sensitive details",
                                                    )
                                                }
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            StatusPill(
                                                label = item.caseTypeEnum.label,
                                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            )
                                            StatusPill(
                                                label = item.statusEnum.label,
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(
                                            text = listOfNotNull(
                                                item.customerNameSnapshot.ifBlank { null },
                                                item.policyNumberSnapshot.takeIf { it.isNotBlank() }?.let { "#$it" },
                                                item.targetDate.takeIf { it.isNotBlank() }?.let { "Target ${Formatters.displayDate(it)}" },
                                            ).joinToString(" • ").ifBlank { "General servicing follow-up" },
                                            style = MonoDataStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        if (isMasked) {
                                            Text(
                                                "Sensitive medical/servicing details hidden. Tap the eye icon to reveal.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        } else {
                                            if (item.documentsReceived.isNotEmpty()) {
                                                Text("Received: ${item.documentsReceived.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
                                            }
                                            if (item.pendingItems.isNotEmpty()) {
                                                Text("Pending: ${item.pendingItems.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                            }
                                            if (item.agentNotes.isNotBlank()) {
                                                Text(item.agentNotes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(ServicingStatus.entries) { st ->
                                                FilterChip(
                                                    selected = item.statusEnum == st,
                                                    onClick = { onSaveCase(item.copy(status = st.name)) },
                                                    label = { Text(st.label) },
                                                )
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
private fun CreateServicingCaseDialog(
    policies: List<Policy>,
    onDismiss: () -> Unit,
    onSave: (ServicingCase) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var caseType by remember { mutableStateOf(ServicingCaseType.REVIVAL) }
    var selectedPolicy by remember { mutableStateOf(policies.firstOrNull()) }
    var targetDate by remember { mutableStateOf(Formatters.todayIso()) }
    var received by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf("") }
    var restricted by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Servicing Tracker") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                error?.let { ErrorStateBanner(it) }
                Text("Tracker Type", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ServicingCaseType.entries) { t ->
                        FilterChip(
                            selected = caseType == t,
                            onClick = {
                                caseType = t
                                if (t == ServicingCaseType.MEDICAL) restricted = true
                            },
                            label = { Text(t.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; error = null },
                    label = { Text("Case Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (policies.isNotEmpty()) {
                    Text("Link Policy (optional)", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(policies.take(15)) { p ->
                            FilterChip(
                                selected = selectedPolicy?.id == p.id,
                                onClick = { selectedPolicy = if (selectedPolicy?.id == p.id) null else p },
                                label = { Text("#${p.policyNumber}") },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = targetDate,
                    onValueChange = { targetDate = it },
                    label = { Text("Target Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = received,
                    onValueChange = { received = it },
                    label = { Text("Documents Received (comma-separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = pending,
                    onValueChange = { pending = it },
                    label = { Text("Pending Requirements (comma-separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Mask sensitive details by default", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = restricted, onCheckedChange = { restricted = it })
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Agent Follow-up Notes") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        title.isBlank() -> error = "Title is required."
                        targetDate.isNotBlank() && !Formatters.isValidIsoDate(targetDate.trim()) -> error = "Use YYYY-MM-DD format."
                        else -> onSave(
                            ServicingCase(
                                customerId = selectedPolicy?.customerId.orEmpty(),
                                policyId = selectedPolicy?.id.orEmpty(),
                                customerNameSnapshot = selectedPolicy?.customerNameSnapshot.orEmpty(),
                                policyNumberSnapshot = selectedPolicy?.policyNumber.orEmpty(),
                                caseType = caseType.name,
                                status = ServicingStatus.OPEN.name,
                                title = title.trim(),
                                targetDate = targetDate.trim(),
                                documentsReceivedCsv = received.trim(),
                                pendingItemsCsv = pending.trim(),
                                restrictedSensitive = restricted,
                                agentNotes = notes.trim(),
                            )
                        )
                    }
                }
            ) { Text("Save Case") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

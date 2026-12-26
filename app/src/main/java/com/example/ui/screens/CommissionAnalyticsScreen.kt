package com.example.ui.screens

import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AgentTask
import com.example.data.model.CommissionConfig
import com.example.data.model.CommissionEntry
import com.example.data.model.CommissionEntryType
import com.example.data.model.Lead
import com.example.data.model.LeadStage
import com.example.data.model.Policy
import com.example.data.model.Reminder
import com.example.data.model.ReminderStatus
import com.example.data.model.TaskStatus
import com.example.data.util.Formatters
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.ErrorStateBanner
import com.example.ui.components.InfoBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainerDark
import com.example.ui.theme.AmberContainerLight
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BurnishedGoldDark
import com.example.ui.theme.EmeraldContainerDark
import com.example.ui.theme.EmeraldContainerLight
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.MonoDataStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommissionAnalyticsScreen(
    policies: List<Policy>,
    leads: List<Lead>,
    tasks: List<AgentTask>,
    reminders: List<Reminder>,
    configs: List<CommissionConfig>,
    entries: List<CommissionEntry>,
    onSaveConfig: (CommissionConfig) -> Unit,
    onSaveEntry: (CommissionEntry) -> Unit,
    onBack: () -> Unit,
) {
    val dark = isSystemInDarkTheme()
    var editingConfig by remember { mutableStateOf<CommissionConfig?>(null) }
    var showConfigDialog by remember { mutableStateOf(false) }
    var showEntryDialog by remember { mutableStateOf(false) }

    val totalAnnualizedPremiumEst = remember(policies) {
        policies.sumOf { p ->
            when (p.frequencyEnum.monthsInterval) {
                1 -> p.premiumAmount * 12
                3 -> p.premiumAmount * 4
                6 -> p.premiumAmount * 2
                12 -> p.premiumAmount
                else -> p.premiumAmount
            }
        }
    }
    val defaultRenewalRate = configs.firstOrNull()?.renewalRatePct ?: 5.0
    val defaultFirstYearRate = configs.firstOrNull()?.firstYearRatePct ?: 25.0
    val estimatedRenewalCommission = remember(totalAnnualizedPremiumEst, defaultRenewalRate) {
        ((totalAnnualizedPremiumEst * defaultRenewalRate) / 100.0).toLong()
    }
    val actualCreditedTotal = remember(entries) { entries.sumOf { it.amountCredited } }

    val taskCompletionPct = remember(tasks) {
        if (tasks.isEmpty()) 0 else (tasks.count { it.statusEnum == TaskStatus.COMPLETED } * 100) / tasks.size
    }
    val leadConversionPct = remember(leads) {
        if (leads.isEmpty()) 0 else (leads.count { it.stageEnum == LeadStage.CONVERTED } * 100) / leads.size
    }
    val reminderHandledPct = remember(reminders) {
        if (reminders.isEmpty()) 0 else (reminders.count { it.statusEnum in listOf(ReminderStatus.COMPLETED, ReminderStatus.DISMISSED) } * 100) / reminders.size
    }

    if (showConfigDialog) {
        CommissionConfigDialog(
            existing = editingConfig,
            onDismiss = { showConfigDialog = false; editingConfig = null },
            onSave = { cfg ->
                showConfigDialog = false
                editingConfig = null
                onSaveConfig(cfg)
            }
        )
    }

    if (showEntryDialog) {
        CommissionEntryDialog(
            policies = policies,
            onDismiss = { showEntryDialog = false },
            onSave = { entry ->
                showEntryDialog = false
                onSaveEntry(entry)
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Commission & Analytics") },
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
            contentPadding = PaddingValues(top = 8.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                InfoBanner(
                    text = "DISCLOSURE: Estimated commission figures use agent-configurable rates and are strictly separated from Actual Commission Credited. This is NOT an official LIC commission statement.",
                    isWarning = true,
                )
            }

            item { SectionHeader(title = "Estimated vs Actual Commission", subtitle = "Never combined into one number") }
            item {
                ElevatedLedgerCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Estimated Annual Renewal Potential", style = MaterialTheme.typography.titleSmall)
                                Text("At ${defaultRenewalRate}% rate on ${Formatters.formatInrOrDash(totalAnnualizedPremiumEst)} annualized premium", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(4.dp))
                                StatusPill(
                                    label = "Illustrative Estimate (FY rate ref: $defaultFirstYearRate%)",
                                    containerColor = if (dark) AmberContainerDark else AmberContainerLight,
                                    contentColor = if (dark) BurnishedGoldDark else AmberWarning,
                                )
                            }
                            Text(
                                Formatters.formatInrOrDash(estimatedRenewalCommission),
                                style = MonoDataStyle.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize, fontWeight = FontWeight.Bold),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Actual Commission Credited", style = MaterialTheme.typography.titleSmall)
                                Text("${entries.size} statement-backed entry/entries", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(4.dp))
                                StatusPill(
                                    label = "Actual Credited Ledger",
                                    containerColor = if (dark) EmeraldContainerDark else EmeraldContainerLight,
                                    contentColor = if (dark) Color(0xFF8CE6DB) else EmeraldVerified,
                                )
                            }
                            Text(
                                Formatters.formatInrOrDash(actualCreditedTotal),
                                style = MonoDataStyle.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize, fontWeight = FontWeight.Bold),
                            )
                        }
                        Button(
                            onClick = { showEntryDialog = true },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("log_commission_entry_button"),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Log Actual Credited Commission")
                        }
                    }
                }
            }

            item { SectionHeader(title = "Performance Analytics") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AnalyticsTile("Task Done", "$taskCompletionPct%", "${tasks.count { it.statusEnum == TaskStatus.COMPLETED }}/${tasks.size}", Modifier.weight(1f))
                    AnalyticsTile("Lead Conv.", "$leadConversionPct%", "${leads.count { it.stageEnum == LeadStage.CONVERTED }}/${leads.size}", Modifier.weight(1f))
                    AnalyticsTile("Renewals", "$reminderHandledPct%", "${reminders.count { it.statusEnum in listOf(ReminderStatus.COMPLETED, ReminderStatus.DISMISSED) }}/${reminders.size}", Modifier.weight(1f))
                }
            }

            item {
                SectionHeader(
                    title = "Configurable Rate Tables (${configs.size})",
                    action = {
                        OutlinedButton(onClick = { editingConfig = null; showConfigDialog = true }) {
                            Text("Add Table")
                        }
                    }
                )
            }
            items(configs, key = { it.id }) { cfg ->
                ElevatedLedgerCard(onClick = { editingConfig = cfg; showConfigDialog = true }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cfg.planCategory, style = MaterialTheme.typography.titleSmall)
                            Text("FY: ${cfg.firstYearRatePct}% • Renewal: ${cfg.renewalRatePct}%", style = MonoDataStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize), color = MaterialTheme.colorScheme.primary)
                            if (cfg.sourceNote.isNotBlank()) {
                                Text(cfg.sourceNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        IconButton(onClick = { editingConfig = cfg; showConfigDialog = true }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit rate table")
                        }
                    }
                }
            }

            if (entries.isNotEmpty()) {
                item { SectionHeader(title = "Actual Credited History (${entries.size})") }
                items(entries, key = { it.id }) { entry ->
                    ElevatedLedgerCard {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(Formatters.formatInr(entry.amountCredited), style = MonoDataStyle.copy(fontWeight = FontWeight.Bold))
                                Text(
                                    "${Formatters.displayDate(entry.creditedDate)} • ${entry.entryTypeEnum.label}${if (entry.statementRef.isNotBlank()) " • Ref ${entry.statementRef}" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StatusPill(
                                label = "Credited",
                                containerColor = if (dark) EmeraldContainerDark else EmeraldContainerLight,
                                contentColor = if (dark) Color(0xFF8CE6DB) else EmeraldVerified,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsTile(label: String, pct: String, sub: String, modifier: Modifier = Modifier) {
    ElevatedLedgerCard(modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(pct, style = MonoDataStyle.copy(fontSize = MaterialTheme.typography.titleLarge.fontSize, fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CommissionConfigDialog(
    existing: CommissionConfig?,
    onDismiss: () -> Unit,
    onSave: (CommissionConfig) -> Unit,
) {
    var category by remember(existing) { mutableStateOf(existing?.planCategory ?: "") }
    var fyRate by remember(existing) { mutableStateOf(existing?.firstYearRatePct?.toString() ?: "25.0") }
    var renRate by remember(existing) { mutableStateOf(existing?.renewalRatePct?.toString() ?: "5.0") }
    var source by remember(existing) { mutableStateOf(existing?.sourceNote ?: "Agent-verified rate table") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Rate Table" else "Edit Rate Table") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                error?.let { ErrorStateBanner(it) }
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Plan Category *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = fyRate, onValueChange = { fyRate = it }, label = { Text("First Year %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = renRate, onValueChange = { renRate = it }, label = { Text("Renewal %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = source, onValueChange = { source = it }, label = { Text("Source / Table Reference") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = {
                val fy = fyRate.toDoubleOrNull()
                val ren = renRate.toDoubleOrNull()
                when {
                    category.isBlank() -> error = "Category is required."
                    fy == null || fy !in 0.0..60.0 -> error = "First-year % must be 0–60."
                    ren == null || ren !in 0.0..30.0 -> error = "Renewal % must be 0–30."
                    else -> onSave(
                        CommissionConfig(
                            id = existing?.id ?: "",
                            userId = existing?.userId ?: "",
                            planCategory = category.trim(),
                            firstYearRatePct = fy,
                            renewalRatePct = ren,
                            sourceNote = source.trim(),
                            effectiveFromIso = existing?.effectiveFromIso?.ifBlank { Formatters.todayIso() } ?: Formatters.todayIso(),
                        )
                    )
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun CommissionEntryDialog(
    policies: List<Policy>,
    onDismiss: () -> Unit,
    onSave: (CommissionEntry) -> Unit,
) {
    var amount by remember { mutableStateOf("") }
    var creditedDate by remember { mutableStateOf(Formatters.todayIso()) }
    var entryType by remember { mutableStateOf(CommissionEntryType.RENEWAL) }
    var selectedPolicy by remember { mutableStateOf<Policy?>(null) }
    var ref by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Actual Commission Credited") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                InfoBanner(text = "Enter ONLY actually credited amounts from your verified statement.")
                error?.let { ErrorStateBanner(it) }
                OutlinedTextField(value = amount, onValueChange = { amount = it.filter(Char::isDigit) }, label = { Text("Amount Credited (₹) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = creditedDate, onValueChange = { creditedDate = it }, label = { Text("Credited Date (YYYY-MM-DD) *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CommissionEntryType.entries) { t ->
                        FilterChip(selected = entryType == t, onClick = { entryType = t }, label = { Text(t.label) })
                    }
                }
                if (policies.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(policies.take(12)) { p ->
                            FilterChip(selected = selectedPolicy?.id == p.id, onClick = { selectedPolicy = if (selectedPolicy?.id == p.id) null else p }, label = { Text("#${p.policyNumber}") })
                        }
                    }
                }
                OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text("Statement Reference") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = amount.toLongOrNull() ?: 0L
                when {
                    amt <= 0L -> error = "Enter a valid credited amount."
                    !Formatters.isValidIsoDate(creditedDate.trim()) -> error = "Use YYYY-MM-DD format."
                    else -> onSave(
                        CommissionEntry(
                            policyId = selectedPolicy?.id.orEmpty(),
                            policyNumberSnapshot = selectedPolicy?.policyNumber.orEmpty(),
                            customerNameSnapshot = selectedPolicy?.customerNameSnapshot.orEmpty(),
                            amountCredited = amt,
                            creditedDate = creditedDate.trim(),
                            entryType = entryType.name,
                            statementRef = ref.trim(),
                            notes = notes.trim(),
                        )
                    )
                }
            }) { Text("Save Credit") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

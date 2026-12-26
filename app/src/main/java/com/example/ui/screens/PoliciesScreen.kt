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
import androidx.compose.material.icons.outlined.AddTask
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AgentTask
import com.example.data.model.Customer
import com.example.data.model.PaymentMode
import com.example.data.model.Policy
import com.example.data.model.PolicyStatus
import com.example.data.model.PremiumFrequency
import com.example.data.model.PremiumPayment
import com.example.data.model.Reminder
import com.example.data.model.ScannedDocument
import com.example.data.model.UiState
import com.example.data.util.Formatters
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateBanner
import com.example.ui.components.InfoBanner
import com.example.ui.components.PolicyStatusBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoDataStyle

@Composable
fun PoliciesListScreen(
    policiesState: UiState<List<Policy>>,
    onPolicyClick: (String) -> Unit,
    onAddPolicy: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf<PolicyStatus?>(null) }

    val policies = (policiesState as? UiState.Success)?.data.orEmpty()
    val filtered = remember(policies, query, selectedStatus) {
        val q = query.trim().lowercase()
        policies.filter { p ->
            (selectedStatus == null || p.statusEnum == selectedStatus) && (
                q.isEmpty() ||
                    p.policyNumber.lowercase().contains(q) ||
                    p.planName.lowercase().contains(q) ||
                    p.customerNameSnapshot.lowercase().contains(q)
                )
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddPolicy,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_policy_fab"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add policy")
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
            Text("Policies", style = MaterialTheme.typography.headlineMedium)
            Text(
                "${policies.size} tracked • ${policies.count { it.statusEnum == PolicyStatus.UNVERIFIED }} unverified",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search policy #, plan or client") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().testTag("policy_search_input"),
            )
            Spacer(Modifier.height(10.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedStatus == null,
                        onClick = { selectedStatus = null },
                        label = { Text("All") },
                    )
                }
                items(PolicyStatus.entries) { status ->
                    FilterChip(
                        selected = selectedStatus == status,
                        onClick = { selectedStatus = if (selectedStatus == status) null else status },
                        label = { Text(status.label) },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            when (policiesState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> ErrorStateBanner(policiesState.message)
                is UiState.Success -> {
                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Outlined.Policy,
                            title = "No policies yet",
                            description = "Add policies manually or extract them with on-device OCR review in the Scan tab.",
                            action = {
                                Button(onClick = onAddPolicy) { Text("Add policy") }
                            }
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 96.dp),
                        ) {
                            items(filtered, key = { it.id }) { policy ->
                                ElevatedLedgerCard(
                                    onClick = { onPolicyClick(policy.id) },
                                    modifier = Modifier.testTag("policy_card_${policy.id}"),
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = policy.planName,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            PolicyStatusBadge(policy.statusEnum)
                                        }
                                        Text(
                                            text = "${policy.customerNameSnapshot} • #${policy.policyNumber}",
                                            style = MonoDataStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "Premium: ${Formatters.formatInr(policy.premiumAmount)} (${policy.frequencyEnum.label})",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = "Due: ${Formatters.displayDate(policy.nextDueDate)}",
                                                style = MonoDataStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        if (policy.unverifiedFields.isNotEmpty()) {
                                            StatusPill(
                                                label = "Unverified: ${policy.unverifiedFields.take(3).joinToString(", ")}",
                                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PolicyDetailScreen(
    policy: Policy?,
    documents: List<ScannedDocument>,
    reminders: List<Reminder>,
    payments: List<PremiumPayment> = emptyList(),
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onGenerateReminders: () -> Unit,
    onOpenCustomer: (String) -> Unit,
    onRecordPayment: (PremiumPayment) -> Unit = {},
    onCreateTask: (AgentTask) -> Unit = {},
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showPaymentDialog by remember { mutableStateOf(false) }
    var showTaskDialog by remember { mutableStateOf(false) }

    if (showTaskDialog && policy != null) {
        CreateTaskDialog(
            initialCustomerId = policy.customerId,
            initialCustomerName = policy.customerNameSnapshot,
            initialPolicyId = policy.id,
            initialPolicyNumber = policy.policyNumber,
            onDismiss = { showTaskDialog = false },
            onSave = { task ->
                showTaskDialog = false
                onCreateTask(task)
            },
        )
    }

    if (showPaymentDialog && policy != null) {
        RecordPaymentDialog(
            policy = policy,
            onDismiss = { showPaymentDialog = false },
            onSave = { payment ->
                showPaymentDialog = false
                onRecordPayment(payment)
            },
        )
    }

    if (showDeleteConfirm && policy != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete policy record?") },
            text = { Text("Policy #${policy.policyNumber} will be removed from your account. This action is logged in the audit trail.") },
            confirmButton = {
                TextButton(onClick = { showDeleteConfirm = false; onDelete() }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(policy?.planName ?: "Policy Detail", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (policy != null) {
                        IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_policy_button")) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit policy")
                        }
                        IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.testTag("delete_policy_button")) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete policy")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        }
    ) { innerPadding ->
        if (policy == null) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Text("Policy not found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item {
                ElevatedLedgerCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("#${policy.policyNumber}", style = MonoDataStyle.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize))
                            PolicyStatusBadge(policy.statusEnum)
                        }
                        TextButton(onClick = { onOpenCustomer(policy.customerId) }, contentPadding = PaddingValues(0.dp)) {
                            Text("Client: ${policy.customerNameSnapshot} →", style = MaterialTheme.typography.titleSmall)
                        }
                        if (policy.statusEnum == PolicyStatus.UNVERIFIED || policy.unverifiedFields.isNotEmpty()) {
                            InfoBanner(
                                text = "Some fields are marked unverified/unavailable (${policy.unverifiedFields.ifEmpty { listOf("status") }.joinToString(", ")}). Never assume active status or paid premiums without official verification.",
                                isWarning = true,
                            )
                        }
                        PolicyFieldRow("Plan / Table No.", policy.planNumber.ifBlank { "Unavailable" })
                        PolicyFieldRow("Sum Assured", Formatters.formatInr(policy.sumAssured))
                        PolicyFieldRow("Installment Premium", Formatters.formatInr(policy.premiumAmount))
                        PolicyFieldRow("Frequency", policy.frequencyEnum.label)
                        PolicyFieldRow("Commencement Date", Formatters.displayDate(policy.commencementDate))
                        PolicyFieldRow("Next Due Date", Formatters.displayDate(policy.nextDueDate))
                        PolicyFieldRow("Maturity Date", Formatters.displayDate(policy.maturityDate))
                        PolicyFieldRow(
                            "Term / PPT",
                            "${if (policy.policyTermYears > 0) "${policy.policyTermYears} yrs" else "—"} / ${if (policy.premiumPayingTermYears > 0) "${policy.premiumPayingTermYears} yrs" else "—"}",
                        )
                        PolicyFieldRow(
                            "Nominee",
                            if (policy.nomineeName.isBlank()) "Not recorded"
                            else "${policy.nomineeName}${if (policy.nomineeRelation.isNotBlank()) " (${policy.nomineeRelation})" else ""}",
                        )
                        if (policy.notes.isNotBlank()) {
                            Text(policy.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showPaymentDialog = true },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("log_payment_button"),
                        ) {
                            Icon(Icons.Outlined.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Log Paid")
                        }
                        OutlinedButton(
                            onClick = { showTaskDialog = true },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("policy_add_task_button"),
                        ) {
                            Icon(Icons.Outlined.AddTask, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Task")
                        }
                    }
                    OutlinedButton(
                        onClick = onGenerateReminders,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("generate_reminders_button"),
                    ) {
                        Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Schedule Due-Date Reminders")
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Confirmed Paid Receipts (${payments.size})",
                    subtitle = "Separate from scheduled due estimates",
                )
            }
            if (payments.isEmpty()) {
                item {
                    ElevatedLedgerCard {
                        Text(
                            "No confirmed premium receipts logged yet. Completing a reminder never records a payment.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            } else {
                items(payments, key = { it.id }) { pay ->
                    ElevatedLedgerCard {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(Formatters.formatInr(pay.amountPaid), style = MonoDataStyle.copy(fontWeight = FontWeight.Bold))
                                Text(
                                    "${Formatters.displayDate(pay.paidDate)} • ${pay.paymentModeEnum.label}${if (pay.receiptNumber.isNotBlank()) " • Ref ${pay.receiptNumber}" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StatusPill(
                                label = "Paid",
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }
                }
            }

            item { SectionHeader(title = "Linked Reminders (${reminders.size})") }
            if (reminders.isEmpty()) {
                item {
                    ElevatedLedgerCard {
                        Text(
                            "No reminders scheduled for this policy yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            } else {
                items(reminders, key = { it.id }) { r ->
                    ElevatedLedgerCard {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(r.title, style = MaterialTheme.typography.titleSmall)
                                Text("Trigger: ${Formatters.displayDate(r.postponedUntil.ifBlank { r.dueDate })}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusPill(
                                label = r.statusEnum.label,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item { SectionHeader(title = "Linked Documents (${documents.size})") }
            items(documents, key = { it.id }) { d ->
                ElevatedLedgerCard {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(d.fileName, style = MaterialTheme.typography.titleSmall)
                        Text("${d.docTypeEnum.label} • ${d.ocrStatusEnum.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PolicyFormScreen(
    existing: Policy?,
    customers: List<Customer>,
    preselectedCustomerId: String?,
    isBusy: Boolean,
    findDuplicatePolicy: (policyNumber: String, excludeId: String) -> Policy?,
    onBack: () -> Unit,
    onCreateCustomerFirst: () -> Unit,
    onSave: (Policy, Boolean) -> Unit,
) {
    val activeCustomers = remember(customers) { customers.filter { !it.archived } }
    var selectedCustomer by remember(existing, preselectedCustomerId, activeCustomers) {
        val targetId = existing?.customerId ?: preselectedCustomerId
        mutableStateOf(activeCustomers.firstOrNull { it.id == targetId } ?: activeCustomers.firstOrNull())
    }
    var customerMenuExpanded by remember { mutableStateOf(false) }

    var policyNumber by remember(existing) { mutableStateOf(existing?.policyNumber ?: "") }
    var planName by remember(existing) { mutableStateOf(existing?.planName ?: "") }
    var planNumber by remember(existing) { mutableStateOf(existing?.planNumber ?: "") }
    var sumAssured by remember(existing) { mutableStateOf(existing?.sumAssured?.takeIf { it > 0L }?.toString().orEmpty()) }
    var premiumAmount by remember(existing) { mutableStateOf(existing?.premiumAmount?.takeIf { it > 0L }?.toString().orEmpty()) }
    var frequency by remember(existing) { mutableStateOf(existing?.frequencyEnum ?: PremiumFrequency.YEARLY) }
    var commencementDate by remember(existing) { mutableStateOf(existing?.commencementDate ?: "") }
    var nextDueDate by remember(existing) { mutableStateOf(existing?.nextDueDate ?: "") }
    var policyTerm by remember(existing) { mutableStateOf(existing?.policyTermYears?.takeIf { it > 0L }?.toString().orEmpty()) }
    var ppt by remember(existing) { mutableStateOf(existing?.premiumPayingTermYears?.takeIf { it > 0L }?.toString().orEmpty()) }
    var maturityDate by remember(existing) { mutableStateOf(existing?.maturityDate ?: "") }
    var status by remember(existing) { mutableStateOf(existing?.statusEnum ?: PolicyStatus.UNVERIFIED) }
    var nomineeName by remember(existing) { mutableStateOf(existing?.nomineeName ?: "") }
    var nomineeRelation by remember(existing) { mutableStateOf(existing?.nomineeRelation ?: "") }
    var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }
    var autoCreateReminders by remember { mutableStateOf(existing == null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val dupPolicy = remember(policyNumber, existing?.id) {
        findDuplicatePolicy(policyNumber, existing?.id ?: "")
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "Add Policy" else "Edit Policy") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        }
    ) { innerPadding ->
        if (activeCustomers.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(innerPadding).padding(16.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    icon = Icons.Outlined.Policy,
                    title = "Create a client first",
                    description = "Every policy must be linked to an existing client profile to keep records accurate.",
                    action = {
                        Button(onClick = onCreateCustomerFirst) { Text("Add Client") }
                    }
                )
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            validationError?.let { ErrorStateBanner(it) }
            if (dupPolicy != null) {
                InfoBanner(
                    text = "Policy #${dupPolicy.policyNumber} already exists under ${dupPolicy.customerNameSnapshot}. Confirm this is not a duplicate entry.",
                    isWarning = true,
                )
            }

            ExposedDropdownMenuBox(
                expanded = customerMenuExpanded,
                onExpandedChange = { customerMenuExpanded = !customerMenuExpanded },
            ) {
                OutlinedTextField(
                    value = selectedCustomer?.fullName ?: "Select client",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Client *") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = customerMenuExpanded) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                )
                ExposedDropdownMenu(
                    expanded = customerMenuExpanded,
                    onDismissRequest = { customerMenuExpanded = false },
                ) {
                    activeCustomers.forEach { c ->
                        DropdownMenuItem(
                            text = { Text(c.fullName) },
                            onClick = { selectedCustomer = c; customerMenuExpanded = false },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = policyNumber,
                onValueChange = { policyNumber = it; validationError = null },
                label = { Text("Policy Number *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("policy_number_input"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = planName,
                    onValueChange = { planName = it; validationError = null },
                    label = { Text("Plan Name *") },
                    singleLine = true,
                    modifier = Modifier.weight(1.7f).testTag("policy_plan_name_input"),
                )
                OutlinedTextField(
                    value = planNumber,
                    onValueChange = { planNumber = it },
                    label = { Text("Plan #") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(0.9f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = sumAssured,
                    onValueChange = { sumAssured = it.filter(Char::isDigit) },
                    label = { Text("Sum Assured (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = premiumAmount,
                    onValueChange = { premiumAmount = it.filter(Char::isDigit) },
                    label = { Text("Premium (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("policy_premium_input"),
                )
            }

            Text("Payment Frequency", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PremiumFrequency.entries) { f ->
                    FilterChip(selected = frequency == f, onClick = { frequency = f }, label = { Text(f.label) })
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = commencementDate,
                    onValueChange = { commencementDate = it; validationError = null },
                    label = { Text("Start (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = nextDueDate,
                    onValueChange = { nextDueDate = it; validationError = null },
                    label = { Text("Next Due (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("policy_next_due_input"),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = policyTerm,
                    onValueChange = { policyTerm = it.filter(Char::isDigit) },
                    label = { Text("Policy Term (yrs)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = ppt,
                    onValueChange = { ppt = it.filter(Char::isDigit) },
                    label = { Text("PPT (yrs)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedTextField(
                value = maturityDate,
                onValueChange = { maturityDate = it; validationError = null },
                label = { Text("Maturity Date (YYYY-MM-DD)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Policy Status (Mark Unverified if unsure)", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PolicyStatus.entries) { s ->
                    FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s.label) })
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = nomineeName,
                    onValueChange = { nomineeName = it },
                    label = { Text("Nominee Name") },
                    singleLine = true,
                    modifier = Modifier.weight(1.3f),
                )
                OutlinedTextField(
                    value = nomineeRelation,
                    onValueChange = { nomineeRelation = it },
                    label = { Text("Relation") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Policy Notes") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )

            ElevatedLedgerCard {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Create due-date reminders", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Generates lead-day & overdue follow-up alerts from Next Due Date.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = autoCreateReminders, onCheckedChange = { autoCreateReminders = it })
                }
            }

            Button(
                onClick = {
                    val cust = selectedCustomer
                    when {
                        cust == null -> validationError = "Please select a client."
                        policyNumber.isBlank() -> validationError = "Policy number is required."
                        planName.isBlank() -> validationError = "Plan name is required."
                        commencementDate.isNotBlank() && !Formatters.isValidIsoDate(commencementDate.trim()) ->
                            validationError = "Invalid commencement date. Use YYYY-MM-DD."
                        nextDueDate.isNotBlank() && !Formatters.isValidIsoDate(nextDueDate.trim()) ->
                            validationError = "Invalid next due date. Use YYYY-MM-DD."
                        maturityDate.isNotBlank() && !Formatters.isValidIsoDate(maturityDate.trim()) ->
                            validationError = "Invalid maturity date. Use YYYY-MM-DD."
                        else -> {
                            val unverified = buildList {
                                if (sumAssured.isBlank()) add("sumAssured")
                                if (premiumAmount.isBlank()) add("premiumAmount")
                                if (frequency == PremiumFrequency.UNKNOWN) add("frequency")
                                if (nextDueDate.isBlank()) add("nextDueDate")
                                if (status == PolicyStatus.UNVERIFIED) add("status")
                            }.joinToString(",")
                            onSave(
                                Policy(
                                    id = existing?.id ?: "",
                                    userId = existing?.userId ?: "",
                                    customerId = cust.id,
                                    customerNameSnapshot = cust.fullName,
                                    policyNumber = policyNumber.trim(),
                                    planName = planName.trim(),
                                    planNumber = planNumber.trim(),
                                    sumAssured = sumAssured.toLongOrNull() ?: 0L,
                                    premiumAmount = premiumAmount.toLongOrNull() ?: 0L,
                                    frequency = frequency.name,
                                    commencementDate = commencementDate.trim(),
                                    nextDueDate = nextDueDate.trim(),
                                    policyTermYears = policyTerm.toLongOrNull() ?: 0L,
                                    premiumPayingTermYears = ppt.toLongOrNull() ?: 0L,
                                    maturityDate = maturityDate.trim(),
                                    status = status.name,
                                    nomineeName = nomineeName.trim(),
                                    nomineeRelation = nomineeRelation.trim(),
                                    unverifiedFieldsCsv = unverified,
                                    notes = notes.trim(),
                                ),
                                autoCreateReminders,
                            )
                        }
                    }
                },
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_policy_button"),
            ) {
                if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Text(if (existing == null) "Save Policy" else "Update Policy")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PolicyFieldRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            style = MonoDataStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun RecordPaymentDialog(
    policy: Policy,
    onDismiss: () -> Unit,
    onSave: (PremiumPayment) -> Unit,
) {
    var amount by remember { mutableStateOf(if (policy.premiumAmount > 0L) policy.premiumAmount.toString() else "") }
    var paidDate by remember { mutableStateOf(Formatters.todayIso()) }
    var receiptRef by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(PaymentMode.UPI) }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Confirmed Payment") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InfoBanner(text = "Log ONLY verified payments backed by a receipt. This stays strictly separate from unpaid/due estimates.")
                error?.let { ErrorStateBanner(it) }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it.filter(Char::isDigit); error = null },
                    label = { Text("Amount Paid (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = paidDate,
                    onValueChange = { paidDate = it; error = null },
                    label = { Text("Paid Date (YYYY-MM-DD) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = receiptRef,
                    onValueChange = { receiptRef = it },
                    label = { Text("Receipt / Transaction Ref") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Payment Mode", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PaymentMode.entries) { m ->
                        FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m.label) })
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amount.toLongOrNull() ?: 0L
                    when {
                        amt <= 0L -> error = "Enter a valid paid amount."
                        !Formatters.isValidIsoDate(paidDate.trim()) -> error = "Use YYYY-MM-DD format."
                        else -> onSave(
                            PremiumPayment(
                                customerId = policy.customerId,
                                policyId = policy.id,
                                customerNameSnapshot = policy.customerNameSnapshot,
                                policyNumberSnapshot = policy.policyNumber,
                                amountPaid = amt,
                                paidDate = paidDate.trim(),
                                receiptNumber = receiptRef.trim(),
                                paymentMode = mode.name,
                                notes = notes.trim(),
                            )
                        )
                    }
                }
            ) { Text("Record Payment") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

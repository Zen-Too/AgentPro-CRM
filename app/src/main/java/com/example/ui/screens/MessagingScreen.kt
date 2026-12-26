package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.ScheduleSend
import androidx.compose.material.icons.outlined.VerifiedUser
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
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.isSystemInDarkTheme
import com.example.data.model.Customer
import com.example.data.model.MessageCategory
import com.example.data.model.MessageChannel
import com.example.data.model.MessageLog
import com.example.data.model.MessageLogStatus
import com.example.data.model.MessageTemplate
import com.example.data.model.Policy
import com.example.data.model.UiState
import com.example.data.util.Formatters
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateBanner
import com.example.ui.components.InfoBanner
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainerDark
import com.example.ui.theme.AmberContainerLight
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BurnishedGoldDark
import com.example.ui.theme.EmeraldContainerDark
import com.example.ui.theme.EmeraldContainerLight
import com.example.ui.theme.EmeraldVerified

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagingHubScreen(
    customers: List<Customer>,
    policies: List<Policy>,
    templatesState: UiState<List<MessageTemplate>>,
    logsState: UiState<List<MessageLog>>,
    initialCustomerId: String? = null,
    initialPolicyId: String? = null,
    initialCategory: MessageCategory? = null,
    isBusy: Boolean,
    checkConsent: (Customer, MessageChannel, Boolean) -> Pair<Boolean, String>,
    onSaveTemplate: (MessageTemplate) -> Unit,
    onRecordDispatch: (
        customer: Customer,
        policyNumber: String,
        channel: MessageChannel,
        templateTitle: String,
        renderedBody: String,
        promotional: Boolean,
        handedOffToApp: Boolean,
    ) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var tabIndex by remember { mutableIntStateOf(0) }
    val templates = (templatesState as? UiState.Success)?.data.orEmpty()
    val logs = (logsState as? UiState.Success)?.data.orEmpty()
    val activeCustomers = remember(customers) { customers.filter { !it.archived } }

    var editingTemplate by remember { mutableStateOf<MessageTemplate?>(null) }
    var showTemplateDialog by remember { mutableStateOf(false) }

    if (showTemplateDialog) {
        TemplateEditorDialog(
            existing = editingTemplate,
            onDismiss = { showTemplateDialog = false; editingTemplate = null },
            onSave = { tpl ->
                showTemplateDialog = false
                editingTemplate = null
                onSaveTemplate(tpl)
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Compliant Messaging") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = {
            if (tabIndex == 1) {
                FloatingActionButton(
                    onClick = { editingTemplate = null; showTemplateDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_template_fab"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "New template")
                }
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            PrimaryTabRow(selectedTabIndex = tabIndex) {
                listOf("Compose", "Templates", "History").forEachIndexed { idx, label ->
                    Tab(
                        selected = tabIndex == idx,
                        onClick = { tabIndex = idx },
                        text = { Text(label) },
                        modifier = Modifier.testTag("messaging_tab_${label.lowercase()}"),
                    )
                }
            }

            when (tabIndex) {
                0 -> ComposeMessageTab(
                    activeCustomers = activeCustomers,
                    policies = policies,
                    templates = templates,
                    initialCustomerId = initialCustomerId,
                    initialPolicyId = initialPolicyId,
                    initialCategory = initialCategory,
                    isBusy = isBusy,
                    checkConsent = checkConsent,
                    onManualHandoff = { customer, policyNo, channel, title, body, promo ->
                        val cleanDigits = customer.mobile.filter(Char::isDigit).let {
                            if (it.length == 10) "91$it" else it
                        }
                        val encoded = Uri.encode(body)
                        val intent = if (channel == MessageChannel.SMS) {
                            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$cleanDigits")).apply {
                                putExtra("sms_body", body)
                            }
                        } else {
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$cleanDigits?text=$encoded"))
                        }
                        runCatching { context.startActivity(intent) }
                            .onFailure {
                                val fallback = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, body)
                                }
                                context.startActivity(Intent.createChooser(fallback, "Send via app"))
                            }
                        onRecordDispatch(customer, policyNo, channel, title, body, promo, true)
                    },
                    onQueueForApi = { customer, policyNo, channel, title, body, promo ->
                        onRecordDispatch(customer, policyNo, channel, title, body, promo, false)
                    },
                )
                1 -> TemplatesTab(
                    templatesState = templatesState,
                    onEdit = { editingTemplate = it; showTemplateDialog = true },
                )
                2 -> MessageHistoryTab(logsState = logsState)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComposeMessageTab(
    activeCustomers: List<Customer>,
    policies: List<Policy>,
    templates: List<MessageTemplate>,
    initialCustomerId: String?,
    initialPolicyId: String?,
    initialCategory: MessageCategory?,
    isBusy: Boolean,
    checkConsent: (Customer, MessageChannel, Boolean) -> Pair<Boolean, String>,
    onManualHandoff: (Customer, String, MessageChannel, String, String, Boolean) -> Unit,
    onQueueForApi: (Customer, String, MessageChannel, String, String, Boolean) -> Unit,
) {
    var selectedCustomer by remember(activeCustomers, initialCustomerId) {
        mutableStateOf(activeCustomers.firstOrNull { it.id == initialCustomerId } ?: activeCustomers.firstOrNull())
    }
    val customerPolicies = remember(policies, selectedCustomer) {
        policies.filter { it.customerId == selectedCustomer?.id }
    }
    var selectedPolicy by remember(customerPolicies, initialPolicyId) {
        mutableStateOf(customerPolicies.firstOrNull { it.id == initialPolicyId } ?: customerPolicies.firstOrNull())
    }
    var selectedTemplate by remember(templates, initialCategory) {
        val preferred = initialCategory?.let { cat -> templates.firstOrNull { it.categoryEnum == cat && it.approved } }
        mutableStateOf(preferred ?: templates.firstOrNull { it.approved } ?: templates.firstOrNull())
    }
    var channel by remember(selectedTemplate) {
        val ch = selectedTemplate?.channelEnum ?: MessageChannel.WHATSAPP
        mutableStateOf(if (ch == MessageChannel.BOTH) MessageChannel.WHATSAPP else ch)
    }
    var previewBody by remember(selectedCustomer, selectedPolicy, selectedTemplate) {
        mutableStateOf(
            renderTemplate(
                raw = selectedTemplate?.body.orEmpty(),
                customer = selectedCustomer,
                policy = selectedPolicy,
            )
        )
    }
    var customerExpanded by remember { mutableStateOf(false) }
    var templateExpanded by remember { mutableStateOf(false) }

    val consentCheck = selectedCustomer?.let {
        checkConsent(it, channel, selectedTemplate?.promotional ?: false)
    } ?: (false to "Select a client first.")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        InfoBanner(
            text = "Zero-permission compliant workflow: Messages never auto-send without official WhatsApp Business / Indian DLT SMS provider API keys. Preview and verify consent first, then hand off manually or queue safely.",
        )

        if (activeCustomers.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Outlined.VerifiedUser,
                title = "Add a client first",
                description = "Create a client profile and record their WhatsApp/SMS consent before sending reminders.",
            )
            return
        }

        ExposedDropdownMenuBox(expanded = customerExpanded, onExpandedChange = { customerExpanded = !customerExpanded }) {
            OutlinedTextField(
                value = selectedCustomer?.fullName ?: "Select client",
                onValueChange = {},
                readOnly = true,
                label = { Text("Recipient Client") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = customerExpanded) },
                modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
            )
            ExposedDropdownMenu(expanded = customerExpanded, onDismissRequest = { customerExpanded = false }) {
                activeCustomers.forEach { c ->
                    DropdownMenuItem(
                        text = { Text("${c.fullName} (${c.mobile.ifBlank { "no mobile" }})") },
                        onClick = { selectedCustomer = c; customerExpanded = false },
                    )
                }
            }
        }

        if (customerPolicies.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(customerPolicies) { p ->
                    FilterChip(
                        selected = selectedPolicy?.id == p.id,
                        onClick = { selectedPolicy = p },
                        label = { Text("#${p.policyNumber}") },
                    )
                }
            }
        }

        ExposedDropdownMenuBox(expanded = templateExpanded, onExpandedChange = { templateExpanded = !templateExpanded }) {
            OutlinedTextField(
                value = selectedTemplate?.title ?: "Select approved template",
                onValueChange = {},
                readOnly = true,
                label = { Text("Message Template") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = templateExpanded) },
                modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
            )
            ExposedDropdownMenu(expanded = templateExpanded, onDismissRequest = { templateExpanded = false }) {
                templates.forEach { tpl ->
                    DropdownMenuItem(
                        text = { Text("${tpl.title}${if (!tpl.approved) " (Draft)" else ""}") },
                        onClick = { selectedTemplate = tpl; templateExpanded = false },
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(MessageChannel.WHATSAPP, MessageChannel.SMS).forEach { ch ->
                FilterChip(
                    selected = channel == ch,
                    onClick = { channel = ch },
                    label = { Text(ch.label) },
                    modifier = Modifier.testTag("channel_${ch.name.lowercase()}"),
                )
            }
        }

        // Live Consent Gate Status
        if (consentCheck.first) {
            InfoBanner(text = "Consent check passed for ${channel.label}.", icon = Icons.Outlined.VerifiedUser)
        } else {
            ErrorStateBanner(consentCheck.second)
        }

        if (selectedTemplate?.approved == false) {
            InfoBanner(
                text = "This template is not marked Approved yet. Review carefully or mark it approved in Templates.",
                isWarning = true,
            )
        }

        OutlinedTextField(
            value = previewBody,
            onValueChange = { previewBody = it },
            label = { Text("Message Preview & Approval") },
            minLines = 5,
            maxLines = 8,
            modifier = Modifier.fillMaxWidth().testTag("message_preview_input"),
        )

        val canSend = selectedCustomer != null &&
            previewBody.isNotBlank() &&
            consentCheck.first &&
            !isBusy &&
            (selectedTemplate?.approved ?: true)

        Button(
            onClick = {
                selectedCustomer?.let { c ->
                    onManualHandoff(
                        c,
                        selectedPolicy?.policyNumber.orEmpty(),
                        channel,
                        selectedTemplate?.title ?: "Custom Message",
                        previewBody.trim(),
                        selectedTemplate?.promotional ?: false,
                    )
                }
            },
            enabled = canSend && (selectedCustomer?.mobile?.isNotBlank() == true),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("handoff_message_button"),
        ) {
            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Open ${channel.label} for Manual Send")
        }

        OutlinedButton(
            onClick = {
                selectedCustomer?.let { c ->
                    onQueueForApi(
                        c,
                        selectedPolicy?.policyNumber.orEmpty(),
                        channel,
                        selectedTemplate?.title ?: "Custom Message",
                        previewBody.trim(),
                        selectedTemplate?.promotional ?: false,
                    )
                }
            },
            enabled = canSend,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("queue_message_button"),
        ) {
            Icon(Icons.Outlined.ScheduleSend, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Queue Safely (API Not Configured)")
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun TemplatesTab(
    templatesState: UiState<List<MessageTemplate>>,
    onEdit: (MessageTemplate) -> Unit,
) {
    when (templatesState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorStateBanner(templatesState.message) }
        is UiState.Success -> {
            val templates = templatesState.data
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(templates, key = { it.id }) { tpl ->
                    ElevatedLedgerCard(onClick = { onEdit(tpl) }) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(tpl.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                                IconButton(onClick = { onEdit(tpl) }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit template")
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(
                                    label = tpl.categoryEnum.label,
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                StatusPill(
                                    label = if (tpl.approved) "Approved" else "Draft",
                                    containerColor = if (tpl.approved) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = if (tpl.approved) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                if (tpl.promotional) {
                                    StatusPill(
                                        label = "Promotional",
                                        containerColor = MaterialTheme.colorScheme.errorContainer,
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                }
                            }
                            Text(tpl.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (tpl.dltTemplateId.isNotBlank()) {
                                Text("DLT ID: ${tpl.dltTemplateId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageHistoryTab(logsState: UiState<List<MessageLog>>) {
    when (logsState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorStateBanner(logsState.message) }
        is UiState.Success -> {
            val logs = logsState.data
            if (logs.isEmpty()) {
                Box(Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Outlined.History,
                        title = "No messages logged yet",
                        description = "Every manual hand-off and safely queued API message is recorded here with its honest delivery status.",
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(logs, key = { it.id }) { log ->
                        ElevatedLedgerCard {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(log.customerNameSnapshot, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    MessageLogStatusBadge(log.statusEnum)
                                }
                                Text(
                                    text = "${log.channelEnum.label} • ${log.templateTitle}${if (log.policyNumberSnapshot.isNotBlank()) " • #${log.policyNumberSnapshot}" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = log.bodyPreview,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (log.statusNote.isNotBlank()) {
                                    Text(log.statusNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
private fun TemplateEditorDialog(
    existing: MessageTemplate?,
    onDismiss: () -> Unit,
    onSave: (MessageTemplate) -> Unit,
) {
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var body by remember(existing) { mutableStateOf(existing?.body ?: "") }
    var category by remember(existing) { mutableStateOf(existing?.categoryEnum ?: MessageCategory.CUSTOM) }
    var channel by remember(existing) { mutableStateOf(existing?.channelEnum ?: MessageChannel.WHATSAPP) }
    var dltId by remember(existing) { mutableStateOf(existing?.dltTemplateId ?: "") }
    var promotional by remember(existing) { mutableStateOf(existing?.promotional ?: false) }
    var approved by remember(existing) { mutableStateOf(existing?.approved ?: true) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New Template" else "Edit Template") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                error?.let { ErrorStateBanner(it) }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; error = null },
                    label = { Text("Template Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Category", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MessageCategory.entries) { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.label) })
                    }
                }
                Text("Channel", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MessageChannel.entries.forEach { ch ->
                        FilterChip(selected = channel == ch, onClick = { channel = ch }, label = { Text(ch.label) })
                    }
                }
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it; error = null },
                    label = { Text("Body (use {{name}}, {{policyNo}}, {{amount}}, {{dueDate}})") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = dltId,
                    onValueChange = { dltId = it },
                    label = { Text("India DLT Template ID (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Promotional (stricter consent)", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = promotional, onCheckedChange = { promotional = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Marked approved for use", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = approved, onCheckedChange = { approved = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        title.isBlank() -> error = "Title is required."
                        body.isBlank() -> error = "Body text is required."
                        else -> onSave(
                            MessageTemplate(
                                id = existing?.id ?: "",
                                userId = existing?.userId ?: "",
                                title = title.trim(),
                                category = category.name,
                                channel = channel.name,
                                body = body.trim(),
                                dltTemplateId = dltId.trim(),
                                promotional = promotional,
                                approved = approved,
                            )
                        )
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun MessageLogStatusBadge(status: MessageLogStatus) {
    val dark = isSystemInDarkTheme()
    val (bg, fg) = when (status) {
        MessageLogStatus.SENT, MessageLogStatus.DELIVERED ->
            if (dark) EmeraldContainerDark to Color(0xFF8CE6DB) else EmeraldContainerLight to EmeraldVerified
        MessageLogStatus.HANDED_OFF ->
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        MessageLogStatus.QUEUED ->
            if (dark) AmberContainerDark to BurnishedGoldDark else AmberContainerLight to AmberWarning
        MessageLogStatus.FAILED ->
            MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        else ->
            MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    StatusPill(label = status.label, containerColor = bg, contentColor = fg)
}

private fun renderTemplate(raw: String, customer: Customer?, policy: Policy?): String {
    if (raw.isBlank()) return ""
    return raw
        .replace("{{name}}", customer?.fullName ?: "Client")
        .replace("{{policyNo}}", policy?.policyNumber ?: "your policy")
        .replace("{{planName}}", policy?.planName ?: "Insurance Plan")
        .replace("{{amount}}", policy?.premiumAmount?.takeIf { it > 0L }?.let(Formatters::formatInr) ?: "applicable amount")
        .replace("{{dueDate}}", policy?.nextDueDate?.takeIf { it.isNotBlank() }?.let(Formatters::displayDate) ?: "upcoming date")
        .replace("{{maturityDate}}", policy?.maturityDate?.takeIf { it.isNotBlank() }?.let(Formatters::displayDate) ?: "maturity date")
}

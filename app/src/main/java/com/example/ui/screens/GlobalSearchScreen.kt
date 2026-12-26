package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Message
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AgentTask
import com.example.data.model.Customer
import com.example.data.model.EngagementEvent
import com.example.data.model.Lead
import com.example.data.model.MessageCategory
import com.example.data.model.Policy
import com.example.data.util.Formatters
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InfoBanner
import com.example.ui.components.PolicyStatusBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoDataStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalSearchScreen(
    customers: List<Customer>,
    leads: List<Lead>,
    policies: List<Policy>,
    tasks: List<AgentTask>,
    onBack: () -> Unit,
    onOpenCustomer: (String) -> Unit,
    onOpenLead: (String) -> Unit,
    onOpenPolicy: (String) -> Unit,
    onOpenTasks: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()

    val matchedCustomers = remember(customers, q) {
        if (q.isEmpty()) emptyList()
        else customers.filter {
            it.fullName.lowercase().contains(q) || it.mobile.lowercase().contains(q) || it.email.lowercase().contains(q)
        }
    }
    val matchedLeads = remember(leads, q) {
        if (q.isEmpty()) emptyList()
        else leads.filter {
            it.fullName.lowercase().contains(q) || it.mobile.lowercase().contains(q) || it.source.lowercase().contains(q)
        }
    }
    val matchedPolicies = remember(policies, q) {
        if (q.isEmpty()) emptyList()
        else policies.filter {
            it.policyNumber.lowercase().contains(q) || it.planName.lowercase().contains(q) || it.customerNameSnapshot.lowercase().contains(q)
        }
    }
    val matchedTasks = remember(tasks, q) {
        if (q.isEmpty()) emptyList()
        else tasks.filter {
            it.title.lowercase().contains(q) || it.customerNameSnapshot.lowercase().contains(q) || it.policyNumberSnapshot.lowercase().contains(q)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Global Search") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Client, mobile, lead, policy # or task") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().testTag("global_search_input"),
            )
            Spacer(Modifier.height(12.dp))

            if (q.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Outlined.Search,
                    title = "Search your entire CRM",
                    description = "Instantly locate clients by name or mobile, leads, policies by policy number, and scheduled tasks.",
                )
            } else if (matchedCustomers.isEmpty() && matchedLeads.isEmpty() && matchedPolicies.isEmpty() && matchedTasks.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Outlined.Search,
                    title = "No matches for \"$query\"",
                    description = "Try a partial mobile number, policy number, or client name.",
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 32.dp),
                ) {
                    if (matchedCustomers.isNotEmpty()) {
                        item { SectionHeader(title = "Clients (${matchedCustomers.size})") }
                        items(matchedCustomers, key = { "c_${it.id}" }) { c ->
                            ElevatedLedgerCard(onClick = { onOpenCustomer(c.id) }) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(c.fullName, style = MaterialTheme.typography.titleSmall)
                                        Text(c.mobile.ifBlank { c.email.ifBlank { "No contact" } }, style = MonoDataStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    if (matchedLeads.isNotEmpty()) {
                        item { SectionHeader(title = "Leads (${matchedLeads.size})") }
                        items(matchedLeads, key = { "l_${it.id}" }) { l ->
                            ElevatedLedgerCard(onClick = { onOpenLead(l.id) }) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Outlined.WorkOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(l.fullName, style = MaterialTheme.typography.titleSmall)
                                            Text(l.mobile.ifBlank { l.source }, style = MonoDataStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    LeadStageBadge(l.stageEnum)
                                }
                            }
                        }
                    }
                    if (matchedPolicies.isNotEmpty()) {
                        item { SectionHeader(title = "Policies (${matchedPolicies.size})") }
                        items(matchedPolicies, key = { "p_${it.id}" }) { p ->
                            ElevatedLedgerCard(onClick = { onOpenPolicy(p.id) }) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Outlined.Policy, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text("#${p.policyNumber} • ${p.planName}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(p.customerNameSnapshot, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    PolicyStatusBadge(p.statusEnum)
                                }
                            }
                        }
                    }
                    if (matchedTasks.isNotEmpty()) {
                        item { SectionHeader(title = "Tasks (${matchedTasks.size})") }
                        items(matchedTasks, key = { "t_${it.id}" }) { t ->
                            ElevatedLedgerCard(onClick = onOpenTasks) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.TaskAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(t.title, style = MaterialTheme.typography.titleSmall)
                                        Text("Due ${Formatters.displayDate(t.dueDate)} • ${t.statusEnum.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
fun EngagementScreen(
    events: List<EngagementEvent>,
    onBack: () -> Unit,
    onPreviewMessage: (customerId: String, policyId: String?, category: MessageCategory) -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Client Engagement") },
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item {
                InfoBanner(
                    text = "Upcoming birthdays, anniversaries (next 45 days), policy maturities (next 90 days), and lapsed revivals. Every message requires preview, approval, and respects client opt-out status.",
                )
            }
            if (events.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Celebration,
                        title = "No upcoming milestones",
                        description = "Add DOB or anniversary dates to client profiles, or maturity dates and lapsed status to policies.",
                    )
                }
            } else {
                items(events, key = { it.id }) { ev ->
                    val icon = when (ev.category) {
                        MessageCategory.BIRTHDAY -> Icons.Outlined.Cake
                        MessageCategory.ANNIVERSARY -> Icons.Outlined.Celebration
                        MessageCategory.MATURITY_REMINDER -> Icons.Outlined.EventAvailable
                        else -> Icons.Outlined.Autorenew
                    }
                    ElevatedLedgerCard {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(ev.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                                        Text(
                                            text = if (ev.category == MessageCategory.REVIVAL_FOLLOW_UP) {
                                                "Lapsed policy • Review revival options"
                                            } else {
                                                "${Formatters.displayDate(ev.dateIso)} • ${if (ev.daysAway == 0) "Today" else "in ${ev.daysAway}d"}"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                StatusPill(
                                    label = if (ev.customer.optedOutAll) "Opted Out" else ev.category.label.substringBefore(" "),
                                    containerColor = if (ev.customer.optedOutAll) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = if (ev.customer.optedOutAll) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            OutlinedButton(
                                onClick = { onPreviewMessage(ev.customer.id, ev.policy?.id, ev.category) },
                                enabled = !ev.customer.optedOutAll,
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("engage_preview_${ev.id}"),
                            ) {
                                Icon(Icons.Outlined.Message, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (ev.customer.optedOutAll) "Blocked: Client Opted Out" else "Preview & Approve Message")
                            }
                        }
                    }
                }
            }
        }
    }
}

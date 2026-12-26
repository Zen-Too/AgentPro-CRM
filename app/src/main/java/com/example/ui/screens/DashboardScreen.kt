package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Message
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AgentProfile
import com.example.data.model.AuditEvent
import com.example.data.model.Customer
import com.example.data.model.Policy
import com.example.data.model.Reminder
import com.example.data.model.ReminderStatus
import com.example.data.model.UiState
import com.example.data.util.Formatters
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateBanner
import com.example.ui.components.ReminderStatusBadge
import com.example.ui.components.SectionHeader
import com.example.ui.theme.BurnishedGoldDark
import com.example.ui.theme.MonoDataStyle
import com.example.ui.theme.SapphireLight
import com.example.ui.theme.SapphireNavy

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    profileState: UiState<AgentProfile?>,
    customersState: UiState<List<Customer>>,
    policiesState: UiState<List<Policy>>,
    remindersState: UiState<List<Reminder>>,
    auditState: UiState<List<AuditEvent>>,
    onAddClient: () -> Unit,
    onAddPolicy: () -> Unit,
    onOpenScan: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenCustomers: () -> Unit,
    onOpenPolicies: () -> Unit,
    onOpenSettings: () -> Unit,
    onCompleteReminder: (Reminder) -> Unit,
    onOpenSearch: () -> Unit = {},
    onOpenLeads: () -> Unit = {},
    onOpenTasks: () -> Unit = {},
    onOpenMessages: () -> Unit = {},
    onOpenReports: () -> Unit = {},
    onOpenEngagement: () -> Unit = {},
    onOpenAiAssistant: () -> Unit = {},
    onOpenFamilies: () -> Unit = {},
    onOpenServicing: () -> Unit = {},
    onOpenCommissions: () -> Unit = {},
    onOpenPlayReadiness: () -> Unit = {},
    leadsCount: Int = 0,
    pendingTasksCount: Int = 0,
) {
    var showMoreHub by remember { mutableStateOf(false) }
    val profile = (profileState as? UiState.Success)?.data
    val customers = (customersState as? UiState.Success)?.data.orEmpty()
    val policies = (policiesState as? UiState.Success)?.data.orEmpty()
    val reminders = (remindersState as? UiState.Success)?.data.orEmpty()
    val audits = (auditState as? UiState.Success)?.data.orEmpty()

    val activeCustomers = remember(customers) { customers.count { !it.archived } }
    val today = remember { Formatters.todayIso() }
    val upcomingPolicies30d = remember(policies, today) {
        policies.count { p ->
            val d = Formatters.daysUntil(p.nextDueDate)
            d != null && d in 0..30
        }
    }
    val overdueReminders = remember(reminders, today) {
        reminders.filter { r ->
            val eff = r.postponedUntil.ifBlank { r.dueDate }
            r.statusEnum in listOf(ReminderStatus.PENDING, ReminderStatus.POSTPONED) &&
                Formatters.isValidIsoDate(eff) && eff < today
        }
    }
    val dueTodayReminders = remember(reminders, today) {
        reminders.filter { r ->
            val eff = r.postponedUntil.ifBlank { r.dueDate }
            r.statusEnum in listOf(ReminderStatus.PENDING, ReminderStatus.POSTPONED) && eff == today
        }
    }
    val priorityTasks = remember(overdueReminders, dueTodayReminders) {
        (overdueReminders + dueTodayReminders).take(5)
    }

    val errorMsg = (customersState as? UiState.Error)?.message
        ?: (policiesState as? UiState.Error)?.message
        ?: (remindersState as? UiState.Error)?.message

    if (showMoreHub) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showMoreHub = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "More Workspace Tools",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
                Text(
                    text = "Policies, pipeline, automation, servicing & analytics",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                MoreHubRow(Icons.Filled.Policy, "Add Policy", "Enter a new policy & schedule reminders", "hub_add_policy") {
                    showMoreHub = false; onAddPolicy()
                }
                MoreHubRow(Icons.Outlined.WorkOutline, if (leadsCount > 0) "Leads ($leadsCount active)" else "Leads", "Pipeline stages & one-tap client conversion", "hub_leads") {
                    showMoreHub = false; onOpenLeads()
                }
                MoreHubRow(Icons.Outlined.Message, "Messages", "Consent-gated WhatsApp & SMS templates", "hub_messages") {
                    showMoreHub = false; onOpenMessages()
                }
                MoreHubRow(Icons.Outlined.Cake, "Engage", "Birthdays, anniversaries, maturities & revivals", "hub_engagement") {
                    showMoreHub = false; onOpenEngagement()
                }
                MoreHubRow(Icons.Outlined.Assessment, "Reports", "Monthly/yearly PDF & CSV separated summaries", "hub_reports") {
                    showMoreHub = false; onOpenReports()
                }
                MoreHubRow(Icons.Outlined.FamilyRestroom, "Family Mapping", "Authorized family groups & linked policies", "hub_families") {
                    showMoreHub = false; onOpenFamilies()
                }
                MoreHubRow(Icons.Outlined.FolderCopy, "Policy Servicing", "Revival, maturity, claims, medical & loan trackers", "hub_servicing") {
                    showMoreHub = false; onOpenServicing()
                }
                MoreHubRow(Icons.Outlined.Payments, "Commission & Analytics", "Editable rate tables vs actual credited ledger", "hub_commissions") {
                    showMoreHub = false; onOpenCommissions()
                }
                MoreHubRow(Icons.Outlined.VerifiedUser, "Play Store Readiness", "Privacy policy, Data Safety & listing pack", "hub_play_readiness") {
                    showMoreHub = false; onOpenPlayReadiness()
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Today • ${Formatters.displayDate(today)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Hello, ${profile?.displayName?.substringBefore(" ")?.ifBlank { "Advisor" } ?: "Advisor"}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row {
                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier.testTag("dashboard_search_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Global search",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("dashboard_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Settings and privacy",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }
        }

        if (errorMsg != null) {
            item { ErrorStateBanner(errorMsg) }
        }

        // Hero Sapphire Overview Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = Color.Transparent,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(SapphireNavy, SapphireLight)))
                        .padding(20.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Shield,
                                    contentDescription = null,
                                    tint = BurnishedGoldDark,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "BOOK OF BUSINESS OVERVIEW",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White.copy(alpha = 0.85f),
                                )
                            }
                            Surface(
                                color = Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Text(
                                    text = "Independent CRM",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            HeroMetricTile(
                                label = "Active Clients",
                                value = activeCustomers.toString(),
                                icon = Icons.Outlined.Groups,
                                onClick = onOpenCustomers,
                                modifier = Modifier.weight(1f),
                            )
                            HeroMetricTile(
                                label = "Policies",
                                value = policies.size.toString(),
                                icon = Icons.Outlined.EventAvailable,
                                onClick = onOpenPolicies,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            HeroMetricTile(
                                label = "Dues (30d)",
                                value = upcomingPolicies30d.toString(),
                                icon = Icons.Outlined.Schedule,
                                accentColor = BurnishedGoldDark,
                                onClick = onOpenPolicies,
                                modifier = Modifier.weight(1f),
                            )
                            HeroMetricTile(
                                label = "Overdue Tasks",
                                value = overdueReminders.size.toString(),
                                icon = Icons.Outlined.NotificationsActive,
                                accentColor = if (overdueReminders.isNotEmpty()) Color(0xFFFFB4AB) else Color.White,
                                onClick = onOpenReminders,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        // Streamlined Top-4 Quick Actions + More Hub
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = "Quick Actions", subtitle = "Top daily workflows")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickActionButton(
                        icon = Icons.Filled.PersonAdd,
                        label = "Add Client",
                        testTag = "quick_add_client",
                        onClick = onAddClient,
                        modifier = Modifier.weight(1f),
                    )
                    QuickActionButton(
                        icon = Icons.Filled.DocumentScanner,
                        label = "Scan Doc",
                        testTag = "quick_scan_doc",
                        onClick = onOpenScan,
                        modifier = Modifier.weight(1f),
                    )
                    QuickActionButton(
                        icon = Icons.Outlined.AutoAwesome,
                        label = "AI Brief",
                        testTag = "quick_ai_assistant",
                        onClick = onOpenAiAssistant,
                        modifier = Modifier.weight(1f),
                    )
                    QuickActionButton(
                        icon = Icons.Filled.AddTask,
                        label = "Reminders",
                        testTag = "quick_reminders",
                        onClick = onOpenReminders,
                        modifier = Modifier.weight(1f),
                    )
                }
                ElevatedLedgerCard(
                    onClick = { showMoreHub = true },
                    modifier = Modifier.testTag("more_tools_hub_button"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Apps,
                                contentDescription = "More tools",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "More Tools Hub",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            )
                            Text(
                                text = buildString {
                                    append("Policies, Leads")
                                    if (leadsCount > 0) append(" ($leadsCount)")
                                    append(", Messages, Reports, Servicing & Analytics")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Priority Reminders (Overdue + Due Today)
        item {
            SectionHeader(
                title = "Focus Today",
                subtitle = if (priorityTasks.isEmpty()) "No due or overdue follow-ups" else "${overdueReminders.size} overdue • ${dueTodayReminders.size} due today",
                action = {
                    TextButton(onClick = onOpenReminders) {
                        Text("See all")
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            )
        }

        if (priorityTasks.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.EventAvailable,
                    title = "All caught up for today",
                    description = "Add policies with due dates to automatically schedule 15, 7, 3-day and overdue follow-up alerts.",
                    action = {
                        TextButton(onClick = onAddPolicy) {
                            Text("Add first policy")
                        }
                    }
                )
            }
        } else {
            items(priorityTasks, key = { it.id }) { reminder ->
                val eff = reminder.postponedUntil.ifBlank { reminder.dueDate }
                val isOverdue = Formatters.isValidIsoDate(eff) && eff < today
                ElevatedLedgerCard(onClick = onOpenReminders) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            ReminderStatusBadge(status = reminder.statusEnum, isOverdue = isOverdue)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = reminder.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${reminder.customerNameSnapshot.ifBlank { "General task" }} • Due ${Formatters.displayDate(eff)}",
                                style = MonoDataStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        TextButton(
                            onClick = { onCompleteReminder(reminder) },
                            modifier = Modifier.testTag("complete_reminder_${reminder.id}"),
                        ) {
                            Text("Done")
                        }
                    }
                }
            }
        }

        // Recent Audit Activity
        if (audits.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Recent Activity",
                    subtitle = "Tamper-evident agent audit log",
                )
            }
            items(audits.take(5), key = { it.id }) { event ->
                ElevatedLedgerCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = event.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = event.eventType.replace("_", " "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricTile(
    label: String,
    value: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = Color.White,
) {
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        color = Color.White.copy(alpha = 0.11f),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(icon, contentDescription = null, tint = accentColor.copy(alpha = 0.9f), modifier = Modifier.size(18.dp))
                Text(
                    text = value,
                    style = MonoDataStyle.copy(
                        fontSize = MaterialTheme.typography.headlineSmall.fontSize,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = accentColor,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun QuickActionButton(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ElevatedLedgerCard(
        onClick = onClick,
        modifier = modifier.testTag(testTag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MoreHubRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

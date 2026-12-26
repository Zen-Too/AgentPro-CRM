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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AgentTask
import com.example.data.model.RepeatSchedule
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.data.model.TaskType
import com.example.data.model.UiState
import com.example.data.util.Formatters
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateBanner
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoDataStyle

@Composable
fun TasksScreen(
    tasksState: UiState<List<AgentTask>>,
    onCreateTask: (AgentTask) -> Unit,
    onToggleComplete: (AgentTask) -> Unit,
    onOpenReminders: () -> Unit,
    onOpenEngagement: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedType by remember { mutableStateOf<TaskType?>(null) }
    var selectedPriority by remember { mutableStateOf<TaskPriority?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val today = remember { Formatters.todayIso() }

    val tabs = listOf("Today", "Upcoming", "Overdue", "Completed")
    val filtered = remember(tasks, selectedTab, selectedType, selectedPriority, today) {
        tasks.filter { t ->
            val typeOk = selectedType == null || t.taskTypeEnum == selectedType
            val priorityOk = selectedPriority == null || t.priorityEnum == selectedPriority
            val bucketOk = when (selectedTab) {
                0 -> t.statusEnum == TaskStatus.PENDING && t.dueDate == today
                1 -> t.statusEnum == TaskStatus.PENDING && t.dueDate > today
                2 -> t.statusEnum == TaskStatus.PENDING && Formatters.isValidIsoDate(t.dueDate) && t.dueDate < today
                else -> t.statusEnum == TaskStatus.COMPLETED
            }
            typeOk && priorityOk && bucketOk
        }.sortedWith(compareBy({ it.dueDate }, { -it.priorityEnum.ordinal }))
    }

    val overdueCount = remember(tasks, today) {
        tasks.count { it.statusEnum == TaskStatus.PENDING && Formatters.isValidIsoDate(it.dueDate) && it.dueDate < today }
    }
    val todayCount = remember(tasks, today) {
        tasks.count { it.statusEnum == TaskStatus.PENDING && it.dueDate == today }
    }

    if (showCreateDialog) {
        CreateTaskDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { task ->
                showCreateDialog = false
                onCreateTask(task)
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
                modifier = Modifier.testTag("add_task_fab"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Create task")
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
            Text("Tasks & Schedule", style = MaterialTheme.typography.headlineMedium)
            Text(
                "$todayCount today • $overdueCount overdue • ${tasks.count { it.statusEnum == TaskStatus.COMPLETED }} completed",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))

            // Quick switchers into Phase 1 Due Reminders & Phase 2 Engagement Reminders
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = false,
                    onClick = onOpenReminders,
                    leadingIcon = { Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Premium Alerts") },
                    modifier = Modifier.testTag("tasks_open_reminders"),
                )
                FilterChip(
                    selected = false,
                    onClick = onOpenEngagement,
                    leadingIcon = { Icon(Icons.Outlined.Cake, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Engagement") },
                    modifier = Modifier.testTag("tasks_open_engagement"),
                )
            }
            Spacer(Modifier.height(8.dp))

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("tasks_tab_${label.lowercase()}"),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TaskType.entries) { type ->
                    FilterChip(
                        selected = selectedType == type,
                        onClick = { selectedType = if (selectedType == type) null else type },
                        label = { Text(type.label) },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TaskPriority.entries) { p ->
                    FilterChip(
                        selected = selectedPriority == p,
                        onClick = { selectedPriority = if (selectedPriority == p) null else p },
                        label = { Text(p.label) },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            when (tasksState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> ErrorStateBanner(tasksState.message)
                is UiState.Success -> {
                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            icon = if (selectedTab == 3) Icons.Outlined.CheckCircle else Icons.Outlined.TaskAlt,
                            title = "No ${tabs[selectedTab].lowercase()} tasks",
                            description = "Plan calls, meetings, medical appointments, document pickups or recurring follow-ups.",
                            action = {
                                Button(onClick = { showCreateDialog = true }) { Text("New task") }
                            }
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 96.dp),
                        ) {
                            items(filtered, key = { it.id }) { task ->
                                val isDone = task.statusEnum == TaskStatus.COMPLETED
                                val isOverdue = !isDone && Formatters.isValidIsoDate(task.dueDate) && task.dueDate < today
                                ElevatedLedgerCard(modifier = Modifier.testTag("task_card_${task.id}")) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Checkbox(
                                            checked = isDone,
                                            onCheckedChange = { onToggleComplete(task) },
                                            modifier = Modifier.testTag("toggle_task_${task.id}"),
                                        )
                                        Column(modifier = Modifier.weight(1f).padding(top = 6.dp, end = 6.dp)) {
                                            Text(
                                                text = task.title,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                                                ),
                                                color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                StatusPill(
                                                    label = task.taskTypeEnum.label,
                                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                PriorityBadge(task.priorityEnum)
                                                if (task.repeatEnum != RepeatSchedule.NONE) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Repeat,
                                                        contentDescription = "Repeats ${task.repeatEnum.label}",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = buildString {
                                                    if (task.customerNameSnapshot.isNotBlank()) append("${task.customerNameSnapshot} • ")
                                                    if (task.policyNumberSnapshot.isNotBlank()) append("#${task.policyNumberSnapshot} • ")
                                                    append("Due ${Formatters.displayDate(task.dueDate)}")
                                                    if (task.repeatEnum != RepeatSchedule.NONE) append(" (${task.repeatEnum.label})")
                                                },
                                                style = MonoDataStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                                color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            if (task.notes.isNotBlank()) {
                                                Spacer(Modifier.height(3.dp))
                                                Text(
                                                    text = task.notes,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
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
fun CreateTaskDialog(
    initialCustomerId: String = "",
    initialCustomerName: String = "",
    initialPolicyId: String = "",
    initialPolicyNumber: String = "",
    onDismiss: () -> Unit,
    onSave: (AgentTask) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf(Formatters.todayIso()) }
    var taskType by remember { mutableStateOf(TaskType.CALL) }
    var priority by remember { mutableStateOf(TaskPriority.MEDIUM) }
    var repeat by remember { mutableStateOf(RepeatSchedule.NONE) }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("New Daily Task")
                if (initialCustomerName.isNotBlank() || initialPolicyNumber.isNotBlank()) {
                    Text(
                        text = listOfNotNull(
                            initialCustomerName.ifBlank { null },
                            initialPolicyNumber.takeIf { it.isNotBlank() }?.let { "#$it" }
                        ).joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                error?.let { ErrorStateBanner(it) }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; error = null },
                    label = { Text("Task Title *") },
                    placeholder = { Text("e.g. Call for proposal docs") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("task_title_input"),
                )
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it; error = null },
                    label = { Text("Due Date (YYYY-MM-DD) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Category", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TaskType.entries) { t ->
                        FilterChip(selected = taskType == t, onClick = { taskType = t }, label = { Text(t.label) })
                    }
                }
                Text("Priority", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TaskPriority.entries) { p ->
                        FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.label) })
                    }
                }
                Text("Repeat", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(RepeatSchedule.entries) { r ->
                        FilterChip(selected = repeat == r, onClick = { repeat = r }, label = { Text(r.label) })
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        title.isBlank() -> error = "Task title is required."
                        !Formatters.isValidIsoDate(dueDate.trim()) -> error = "Use YYYY-MM-DD format."
                        else -> onSave(
                            AgentTask(
                                customerId = initialCustomerId,
                                customerNameSnapshot = initialCustomerName,
                                policyId = initialPolicyId,
                                policyNumberSnapshot = initialPolicyNumber,
                                title = title.trim(),
                                taskType = taskType.name,
                                dueDate = dueDate.trim(),
                                priority = priority.name,
                                repeatSchedule = repeat.name,
                                notes = notes.trim(),
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_task_button"),
            ) {
                Text("Save Task")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

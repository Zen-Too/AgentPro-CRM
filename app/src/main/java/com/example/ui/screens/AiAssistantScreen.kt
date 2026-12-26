package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AiActionLog
import com.example.data.model.AiChatMessage
import com.example.data.model.AiDailySummaryResult
import com.example.data.model.AiTaskState
import com.example.data.model.UiState
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateBanner
import com.example.ui.components.InfoBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainerDark
import com.example.ui.theme.AmberContainerLight
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BurnishedGoldDark

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantScreen(
    summaryState: AiTaskState<AiDailySummaryResult>,
    chatMessages: List<AiChatMessage>,
    qaState: AiTaskState<String>,
    logsState: UiState<List<AiActionLog>>,
    onGenerateSummary: () -> Unit,
    onAskQuestion: (String) -> Unit,
    onClearChat: () -> Unit,
    onAcceptAction: (String) -> Unit,
    onBack: () -> Unit,
    onOpenActionCategory: (String) -> Unit = {},
) {
    var tabIndex by remember { mutableIntStateOf(0) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("AI Daily Assistant") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (tabIndex == 1 && chatMessages.isNotEmpty()) {
                        IconButton(onClick = onClearChat) {
                            Icon(Icons.Outlined.DeleteSweep, contentDescription = "Clear conversation")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            PrimaryTabRow(selectedTabIndex = tabIndex) {
                listOf("Daily Brief", "Ask CRM", "AI Log").forEachIndexed { idx, label ->
                    Tab(
                        selected = tabIndex == idx,
                        onClick = { tabIndex = idx },
                        text = { Text(label) },
                        modifier = Modifier.testTag("ai_tab_${idx}"),
                    )
                }
            }

            when (tabIndex) {
                0 -> DailyBriefTab(
                    summaryState = summaryState,
                    onGenerateSummary = onGenerateSummary,
                    onAcceptAction = onAcceptAction,
                    onOpenActionCategory = onOpenActionCategory,
                )
                1 -> GroundedQaTab(
                    messages = chatMessages,
                    qaState = qaState,
                    onAsk = onAskQuestion,
                )
                2 -> AiAuditLogTab(logsState = logsState)
            }
        }
    }
}

fun aiActionTargetLabel(category: String): String {
    val c = category.lowercase()
    return when {
        "proposal" in c || "lead" in c -> "Open Leads"
        "medical" in c || "claim" in c || "loan" in c || "servicing" in c -> "Open Servicing"
        "doc" in c || "ocr" in c || "scan" in c -> "Open Scanner"
        "premium" in c || "due" in c || "reminder" in c -> "Open Reminders"
        "maturit" in c || "revival" in c || "policy" in c -> "Open Policies"
        "family" in c -> "Open Families"
        "commission" in c -> "Open Commissions"
        else -> "Open Tasks"
    }
}

@Composable
private fun DailyBriefTab(
    summaryState: AiTaskState<AiDailySummaryResult>,
    onGenerateSummary: () -> Unit,
    onAcceptAction: (String) -> Unit,
    onOpenActionCategory: (String) -> Unit,
) {
    val dark = isSystemInDarkTheme()
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            InfoBanner(
                text = "Third-party AI disclosure: Sends only a minimized summary of your authorized records to Gemini via Firebase AI Logic (App Check protected). Never used for model training. AI assists planning only — verify critical details before acting.",
            )
        }

        item {
            Button(
                onClick = onGenerateSummary,
                enabled = summaryState !is AiTaskState.Loading,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("generate_ai_brief_button"),
            ) {
                if (summaryState is AiTaskState.Loading) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text("Analyzing authorized records...")
                } else {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (summaryState is AiTaskState.Success) "Refresh Daily Briefing" else "Generate Daily Briefing")
                }
            }
        }

        when (summaryState) {
            is AiTaskState.Idle -> item {
                EmptyStateCard(
                    icon = Icons.Outlined.Psychology,
                    title = "Ready to plan your day",
                    description = "Generate a grounded summary highlighting overdue reminders, pending proposals, unverified docs, medical follow-ups, and upcoming maturities.",
                )
            }
            is AiTaskState.Loading, is AiTaskState.Streaming -> Unit
            is AiTaskState.Error -> item { ErrorStateBanner(summaryState.message) }
            is AiTaskState.Success -> {
                val res = summaryState.data
                item {
                    ElevatedLedgerCard {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Today's Overview", style = MaterialTheme.typography.titleMedium)
                                StatusPill(
                                    label = res.modelUsed,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Text(res.overview, style = MaterialTheme.typography.bodyMedium)
                            Text(res.disclaimer, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (res.highlights.isNotEmpty()) {
                    item { SectionHeader(title = "Grounded Highlights") }
                    item {
                        ElevatedLedgerCard {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                res.highlights.forEach { h ->
                                    Text("• $h", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
                if (res.missingOrUnverified.isNotEmpty()) {
                    item { SectionHeader(title = "Missing or Unverified") }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            res.missingOrUnverified.forEach { m ->
                                InfoBanner(text = m, isWarning = true, icon = Icons.Outlined.WarningAmber)
                            }
                        }
                    }
                }
                if (res.prioritizedActions.isNotEmpty()) {
                    item { SectionHeader(title = "Suggested Actions", subtitle = "Requires your review before sending or editing") }
                    items(res.prioritizedActions) { act ->
                        val (bg, fg) = when (act.urgency.uppercase()) {
                            "URGENT" -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                            "HIGH" -> if (dark) AmberContainerDark to BurnishedGoldDark else AmberContainerLight to AmberWarning
                            else -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                        }
                        val targetLabel = aiActionTargetLabel(act.category)
                        ElevatedLedgerCard(
                            onClick = { onOpenActionCategory(act.category) },
                            modifier = Modifier.testTag("ai_action_card_${act.category.lowercase()}"),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(act.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                                    StatusPill(label = act.urgency, containerColor = bg, contentColor = fg)
                                }
                                Text("${act.category} • ${act.reason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Button(
                                        onClick = { onOpenActionCategory(act.category) },
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("ai_action_open_${act.category.lowercase()}"),
                                    ) {
                                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(targetLabel, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { onAcceptAction("${act.category}: ${act.title}") },
                                        modifier = Modifier.height(48.dp),
                                    ) {
                                        Text("Log Reviewed")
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
private fun GroundedQaTab(
    messages: List<AiChatMessage>,
    qaState: AiTaskState<String>,
    onAsk: (String) -> Unit,
) {
    var input by remember { mutableStateOf("") }
    val suggestions = listOf(
        "Which tasks are overdue?",
        "Any maturities in 90 days?",
        "What needs verification?",
        "Summarize my pending proposals",
    )

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(suggestions) { q ->
                FilterChip(
                    selected = false,
                    onClick = { onAsk(q) },
                    label = { Text(q) },
                    enabled = qaState !is AiTaskState.Loading && qaState !is AiTaskState.Streaming,
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            if (messages.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.AutoAwesome,
                        title = "Ask about your authorized records",
                        description = "Answers are strictly grounded in your current CRM snapshot. Unsupported questions will be marked unknown rather than guessed.",
                    )
                }
            } else {
                items(messages) { msg ->
                    ChatBubble(role = msg.role, text = msg.text)
                }
            }
            when (qaState) {
                is AiTaskState.Loading -> item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Checking authorized snapshot...", style = MaterialTheme.typography.bodySmall)
                    }
                }
                is AiTaskState.Streaming -> item {
                    ChatBubble(role = "model", text = qaState.partialText)
                }
                is AiTaskState.Error -> item { ErrorStateBanner(qaState.message) }
                else -> Unit
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask a grounded question...") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("ai_qa_input"),
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = {
                    if (input.isNotBlank()) {
                        onAsk(input.trim())
                        input = ""
                    }
                },
                enabled = input.isNotBlank() && qaState !is AiTaskState.Loading && qaState !is AiTaskState.Streaming,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .testTag("ai_qa_send_button"),
            ) {
                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send question", tint = Color.White)
            }
        }
    }
}

@Composable
private fun ChatBubble(role: String, text: String) {
    val isUser = role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            contentColor = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(0.88f),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(12.dp),
            )
        }
    }
}

@Composable
private fun AiAuditLogTab(logsState: UiState<List<AiActionLog>>) {
    when (logsState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorStateBanner(logsState.message) }
        is UiState.Success -> {
            val logs = logsState.data
            if (logs.isEmpty()) {
                Box(Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Outlined.History,
                        title = "No AI activity logged yet",
                        description = "Daily briefings, grounded Q&A, document intelligence suggestions, and human review decisions are logged immutably here.",
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(logs, key = { it.id }) { log ->
                        ElevatedLedgerCard {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(log.actionTypeEnum.label, style = MaterialTheme.typography.titleSmall)
                                    StatusPill(
                                        label = if (log.humanConfirmed) "Reviewed" else "Pending Review",
                                        containerColor = if (log.humanConfirmed) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = if (log.humanConfirmed) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                                Text(log.promptSummary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text(log.responseSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (log.modelUsed.isNotBlank()) {
                                    Text("Engine: ${log.modelUsed}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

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
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import com.example.data.model.Customer
import com.example.data.model.FamilyGroup
import com.example.data.model.Policy
import com.example.data.model.UiState
import com.example.data.util.Formatters
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateBanner
import com.example.ui.components.InfoBanner
import com.example.ui.components.PolicyStatusBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoDataStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamilyGroupsScreen(
    groupsState: UiState<List<FamilyGroup>>,
    customers: List<Customer>,
    policies: List<Policy>,
    onSaveGroup: (FamilyGroup) -> Unit,
    onOpenPolicy: (String) -> Unit,
    onBack: () -> Unit,
) {
    var showDialog by remember { mutableStateOf(false) }
    val customerMap = remember(customers) { customers.associateBy { it.id } }

    if (showDialog) {
        CreateFamilyGroupDialog(
            customers = customers.filter { !it.archived },
            onDismiss = { showDialog = false },
            onSave = { grp ->
                showDialog = false
                onSaveGroup(grp)
            },
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Family Policy Mapping") },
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
                modifier = Modifier.testTag("add_family_group_fab"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Create family group")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                InfoBanner(
                    text = "Link household members ONLY with explicit authorization. This view consolidates due dates, maturities, and follow-up notes — it makes NO claims about insurance adequacy or coverage advice.",
                )
            }
            when (groupsState) {
                is UiState.Loading -> item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
                is UiState.Error -> item { ErrorStateBanner(groupsState.message) }
                is UiState.Success -> {
                    val groups = groupsState.data
                    if (groups.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Outlined.FamilyRestroom,
                                title = "No family groups mapped",
                                description = "Create an authorized household group to view linked members' policy due dates, maturities, and review notes in one place.",
                                action = {
                                    Button(onClick = { showDialog = true }) { Text("Create Family Group") }
                                }
                            )
                        }
                    } else {
                        items(groups, key = { it.id }) { grp ->
                            val memberPolicies = policies.filter { it.customerId in grp.memberCustomerIds }
                            ElevatedLedgerCard {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(grp.familyName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                                        StatusPill(
                                            label = if (grp.authorizationConfirmed) "Authorized" else "Pending Auth",
                                            containerColor = if (grp.authorizationConfirmed) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = if (grp.authorizationConfirmed) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        StatusPill(
                                            label = "${grp.memberCustomerIds.size} members • ${memberPolicies.size} policies",
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        if (grp.sensitiveDataRestricted) {
                                            Icon(Icons.Outlined.Lock, contentDescription = "Sensitive details restricted", tint = MaterialTheme.colorScheme.primary)
                                            Text("Privacy lock on", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    grp.memberCustomerIds.forEach { cid ->
                                        val member = customerMap[cid]
                                        val pols = memberPolicies.filter { it.customerId == cid }
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = member?.fullName ?: "Linked Member",
                                                style = MaterialTheme.typography.titleSmall,
                                            )
                                            if (pols.isEmpty()) {
                                                Text("No policies linked yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            } else {
                                                pols.forEach { p ->
                                                    ElevatedLedgerCard(onClick = { onOpenPolicy(p.id) }) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically,
                                                        ) {
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text("#${p.policyNumber} • ${p.planName}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                                                                Text(
                                                                    "Due: ${Formatters.displayDate(p.nextDueDate)} • Mat: ${Formatters.displayDate(p.maturityDate)}",
                                                                    style = MonoDataStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                )
                                                            }
                                                            PolicyStatusBadge(p.statusEnum)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    if (grp.followUpNotes.isNotBlank() && !grp.sensitiveDataRestricted) {
                                        Text("Review notes: ${grp.followUpNotes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    } else if (grp.sensitiveDataRestricted && grp.followUpNotes.isNotBlank()) {
                                        Text("Follow-up notes hidden under family privacy lock.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
private fun CreateFamilyGroupDialog(
    customers: List<Customer>,
    onDismiss: () -> Unit,
    onSave: (FamilyGroup) -> Unit,
) {
    var familyName by remember { mutableStateOf("") }
    var headId by remember { mutableStateOf(customers.firstOrNull()?.id.orEmpty()) }
    var selectedIds by remember { mutableStateOf(setOfNotNull(customers.firstOrNull()?.id)) }
    var authConfirmed by remember { mutableStateOf(false) }
    var restrictSensitive by remember { mutableStateOf(true) }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Family Group") },
        text = {
            if (customers.isEmpty()) {
                Text("Add at least one active client before creating a family group.")
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    error?.let { ErrorStateBanner(it) }
                    OutlinedTextField(
                        value = familyName,
                        onValueChange = { familyName = it; error = null },
                        label = { Text("Family Name *") },
                        placeholder = { Text("e.g. Sharma Household") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Select Household Members", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(customers) { c ->
                            FilterChip(
                                selected = c.id in selectedIds,
                                onClick = {
                                    selectedIds = if (c.id in selectedIds) {
                                        (selectedIds - c.id).ifEmpty { setOf(c.id) }
                                    } else selectedIds + c.id
                                    if (headId !in selectedIds) headId = selectedIds.first()
                                },
                                label = { Text(c.fullName) },
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = authConfirmed, onCheckedChange = { authConfirmed = it; error = null })
                        Spacer(Modifier.width(4.dp))
                        Text("I confirm member authorization to link these records.", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Hide sensitive notes in family view", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = restrictSensitive, onCheckedChange = { restrictSensitive = it })
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Follow-up Notes") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = customers.isNotEmpty(),
                onClick = {
                    when {
                        familyName.isBlank() -> error = "Family name is required."
                        !authConfirmed -> error = "Confirm member authorization first."
                        selectedIds.isEmpty() -> error = "Select at least one member."
                        else -> onSave(
                            FamilyGroup(
                                familyName = familyName.trim(),
                                headCustomerId = headId.ifBlank { selectedIds.first() },
                                memberCustomerIdsCsv = selectedIds.joinToString(","),
                                memberLabelsCsv = selectedIds.mapNotNull { id -> customers.firstOrNull { it.id == id }?.fullName }.joinToString(", "),
                                authorizationConfirmed = authConfirmed,
                                sensitiveDataRestricted = restrictSensitive,
                                followUpNotes = notes.trim(),
                            )
                        )
                    }
                }
            ) { Text("Save Group") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

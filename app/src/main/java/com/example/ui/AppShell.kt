package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.LeadStage
import com.example.data.model.MessageCategory
import com.example.data.model.ReminderStatus
import com.example.data.model.TaskStatus
import com.example.data.model.UiState
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.CommissionAnalyticsScreen
import com.example.ui.screens.CustomerDetailScreen
import com.example.ui.screens.CustomerFormScreen
import com.example.ui.screens.CustomersListScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EngagementScreen
import com.example.ui.screens.FamilyGroupsScreen
import com.example.ui.screens.GlobalSearchScreen
import com.example.ui.screens.LeadDetailScreen
import com.example.ui.screens.LeadFormScreen
import com.example.ui.screens.LeadsListScreen
import com.example.ui.screens.MessagingHubScreen
import com.example.ui.screens.PlayReadinessScreen
import com.example.ui.screens.PoliciesListScreen
import com.example.ui.screens.PolicyDetailScreen
import com.example.ui.screens.PolicyFormScreen
import com.example.ui.screens.RemindersScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.screens.ServicingTrackersScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TasksScreen
import com.example.viewmodel.CrmViewModel
import com.example.viewmodel.Phase2ViewModel
import com.example.viewmodel.Phase3ViewModel
import kotlinx.coroutines.launch

object Routes {
    const val DASHBOARD = "dashboard"
    const val CUSTOMERS = "customers"
    const val CUSTOMER_DETAIL = "customer_detail/{customerId}"
    const val CUSTOMER_FORM = "customer_form?customerId={customerId}"
    const val POLICIES = "policies"
    const val POLICY_DETAIL = "policy_detail/{policyId}"
    const val POLICY_FORM = "policy_form?policyId={policyId}&customerId={customerId}"
    const val SCAN = "scan"
    const val REMINDERS = "reminders"
    const val SETTINGS = "settings"

    // Phase 2 routes
    const val LEADS = "leads"
    const val LEAD_DETAIL = "lead_detail/{leadId}"
    const val LEAD_FORM = "lead_form?leadId={leadId}"
    const val TASKS = "tasks"
    const val MESSAGES = "messages?customerId={customerId}&policyId={policyId}&category={category}"
    const val REPORTS = "reports"
    const val SEARCH = "search"
    const val ENGAGEMENT = "engagement"

    // Phase 3 routes
    const val AI_ASSISTANT = "ai_assistant"
    const val FAMILIES = "families"
    const val SERVICING = "servicing"
    const val COMMISSIONS = "commissions"
    const val PLAY_READINESS = "play_readiness"

    fun customerDetail(id: String) = "customer_detail/$id"
    fun customerForm(id: String? = null) = if (id.isNullOrBlank()) "customer_form" else "customer_form?customerId=$id"
    fun policyDetail(id: String) = "policy_detail/$id"
    fun policyForm(policyId: String? = null, customerId: String? = null): String {
        val params = buildList {
            if (!policyId.isNullOrBlank()) add("policyId=$policyId")
            if (!customerId.isNullOrBlank()) add("customerId=$customerId")
        }
        return if (params.isEmpty()) "policy_form" else "policy_form?${params.joinToString("&")}"
    }
    fun leadDetail(id: String) = "lead_detail/$id"
    fun leadForm(id: String? = null) = if (id.isNullOrBlank()) "lead_form" else "lead_form?leadId=$id"
    fun messages(customerId: String? = null, policyId: String? = null, category: MessageCategory? = null): String {
        val params = buildList {
            if (!customerId.isNullOrBlank()) add("customerId=$customerId")
            if (!policyId.isNullOrBlank()) add("policyId=$policyId")
            if (category != null) add("category=${category.name}")
        }
        return if (params.isEmpty()) "messages" else "messages?${params.joinToString("&")}"
    }
}

private data class TopTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val topTabs = listOf(
    TopTab(Routes.DASHBOARD, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    TopTab(Routes.CUSTOMERS, "Clients", Icons.Filled.Groups, Icons.Outlined.Groups),
    TopTab(Routes.LEADS, "Leads", Icons.Filled.Work, Icons.Outlined.WorkOutline),
    TopTab(Routes.POLICIES, "Policies", Icons.Filled.Policy, Icons.Outlined.Policy),
    TopTab(Routes.TASKS, "Tasks", Icons.Filled.TaskAlt, Icons.Outlined.TaskAlt),
)

@Composable
fun AgentProAppShell(
    viewModel: CrmViewModel,
    phase2ViewModel: Phase2ViewModel,
    phase3ViewModel: Phase3ViewModel,
    onSignOut: () -> Unit,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showTopChrome = topTabs.any { it.route == currentRoute }
    val scope = rememberCoroutineScope()

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val customersState by viewModel.customersState.collectAsStateWithLifecycle()
    val policiesState by viewModel.policiesState.collectAsStateWithLifecycle()
    val documentsState by viewModel.documentsState.collectAsStateWithLifecycle()
    val remindersState by viewModel.remindersState.collectAsStateWithLifecycle()
    val auditState by viewModel.auditState.collectAsStateWithLifecycle()
    val scanState by viewModel.scanState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val leadsState by phase2ViewModel.leadsState.collectAsStateWithLifecycle()
    val tasksState by phase2ViewModel.tasksState.collectAsStateWithLifecycle()
    val templatesState by phase2ViewModel.templatesState.collectAsStateWithLifecycle()
    val messageLogsState by phase2ViewModel.messageLogsState.collectAsStateWithLifecycle()
    val paymentsState by phase2ViewModel.paymentsState.collectAsStateWithLifecycle()
    val isP2Busy by phase2ViewModel.isBusy.collectAsStateWithLifecycle()

    val familyGroupsState by phase3ViewModel.familyGroupsState.collectAsStateWithLifecycle()
    val servicingCasesState by phase3ViewModel.servicingCasesState.collectAsStateWithLifecycle()
    val commissionConfigsState by phase3ViewModel.commissionConfigsState.collectAsStateWithLifecycle()
    val commissionEntriesState by phase3ViewModel.commissionEntriesState.collectAsStateWithLifecycle()
    val aiLogsState by phase3ViewModel.aiLogsState.collectAsStateWithLifecycle()
    val dailySummaryState by phase3ViewModel.dailySummaryState.collectAsStateWithLifecycle()
    val chatMessages by phase3ViewModel.chatMessages.collectAsStateWithLifecycle()
    val qaState by phase3ViewModel.qaState.collectAsStateWithLifecycle()
    val docIntelState by phase3ViewModel.docIntelState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }
    LaunchedEffect(phase2ViewModel) {
        phase2ViewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }
    LaunchedEffect(phase3ViewModel) {
        phase3ViewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navigateTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val customers = (customersState as? UiState.Success)?.data.orEmpty()
    val policies = (policiesState as? UiState.Success)?.data.orEmpty()
    val docs = (documentsState as? UiState.Success)?.data.orEmpty()
    val leads = (leadsState as? UiState.Success)?.data.orEmpty()
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val reminders = (remindersState as? UiState.Success)?.data.orEmpty()
    val payments = (paymentsState as? UiState.Success)?.data.orEmpty()
    val messageTemplates = (templatesState as? UiState.Success)?.data.orEmpty()
    val messageLogs = (messageLogsState as? UiState.Success)?.data.orEmpty()
    val familyGroups = (familyGroupsState as? UiState.Success)?.data.orEmpty()
    val servicingCases = (servicingCasesState as? UiState.Success)?.data.orEmpty()
    val commissionConfigs = (commissionConfigsState as? UiState.Success)?.data.orEmpty()
    val commissionEntries = (commissionEntriesState as? UiState.Success)?.data.orEmpty()
    val aiLogs = (aiLogsState as? UiState.Success)?.data.orEmpty()
    val profile = (profileState as? UiState.Success)?.data

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showTopChrome && !useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        topTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (showTopChrome && useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        topTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.DASHBOARD,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 920.dp),
                    ) {
                        composable(Routes.DASHBOARD) {
                            DashboardScreen(
                                profileState = profileState,
                                customersState = customersState,
                                policiesState = policiesState,
                                remindersState = remindersState,
                                auditState = auditState,
                                onAddClient = { navController.navigate(Routes.customerForm()) },
                                onAddPolicy = { navController.navigate(Routes.policyForm()) },
                                onOpenScan = { navController.navigate(Routes.SCAN) },
                                onOpenReminders = { navController.navigate(Routes.REMINDERS) },
                                onOpenCustomers = { navigateTab(Routes.CUSTOMERS) },
                                onOpenPolicies = { navigateTab(Routes.POLICIES) },
                                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                                onCompleteReminder = { r ->
                                    viewModel.updateReminderStatus(r, ReminderStatus.COMPLETED)
                                },
                                onOpenSearch = { navController.navigate(Routes.SEARCH) },
                                onOpenLeads = { navigateTab(Routes.LEADS) },
                                onOpenTasks = { navigateTab(Routes.TASKS) },
                                onOpenMessages = { navController.navigate(Routes.messages()) },
                                onOpenReports = { navController.navigate(Routes.REPORTS) },
                                onOpenEngagement = { navController.navigate(Routes.ENGAGEMENT) },
                                onOpenAiAssistant = { navController.navigate(Routes.AI_ASSISTANT) },
                                onOpenFamilies = { navController.navigate(Routes.FAMILIES) },
                                onOpenServicing = { navController.navigate(Routes.SERVICING) },
                                onOpenCommissions = { navController.navigate(Routes.COMMISSIONS) },
                                onOpenPlayReadiness = { navController.navigate(Routes.PLAY_READINESS) },
                                leadsCount = leads.count { it.stageEnum !in listOf(LeadStage.CONVERTED, LeadStage.NOT_INTERESTED) },
                                pendingTasksCount = tasks.count { it.statusEnum == TaskStatus.PENDING },
                            )
                        }

                        composable(Routes.CUSTOMERS) {
                            CustomersListScreen(
                                customersState = customersState,
                                policiesState = policiesState,
                                onCustomerClick = { id -> navController.navigate(Routes.customerDetail(id)) },
                                onAddCustomer = { navController.navigate(Routes.customerForm()) },
                            )
                        }

                        composable(
                            route = Routes.CUSTOMER_DETAIL,
                            arguments = listOf(navArgument("customerId") { type = NavType.StringType }),
                        ) { entry ->
                            val customerId = entry.arguments?.getString("customerId").orEmpty()
                            val docs = (documentsState as? UiState.Success)?.data.orEmpty()
                            val customer = customers.firstOrNull { it.id == customerId }
                            CustomerDetailScreen(
                                customer = customer,
                                policies = policies.filter { it.customerId == customerId },
                                documents = docs.filter { it.customerId == customerId },
                                reminders = reminders.filter { it.customerId == customerId },
                                onBack = { navController.popBackStack() },
                                onEdit = { navController.navigate(Routes.customerForm(customerId)) },
                                onToggleArchive = { customer?.let { viewModel.toggleArchiveCustomer(it) } },
                                onAddPolicy = { navController.navigate(Routes.policyForm(customerId = customerId)) },
                                onOpenPolicy = { pid -> navController.navigate(Routes.policyDetail(pid)) },
                                onMessageClient = { navController.navigate(Routes.messages(customerId = customerId)) },
                                onCreateTask = { task -> phase2ViewModel.saveTask(task) },
                            )
                        }

                        composable(
                            route = Routes.CUSTOMER_FORM,
                            arguments = listOf(
                                navArgument("customerId") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                }
                            ),
                        ) { entry ->
                            val customerId = entry.arguments?.getString("customerId")
                            val existing = customerId?.let { id -> customers.firstOrNull { it.id == id } }
                            CustomerFormScreen(
                                existing = existing,
                                isBusy = isBusy,
                                findDuplicates = viewModel::findPotentialDuplicateCustomers,
                                onBack = { navController.popBackStack() },
                                onSave = { c ->
                                    viewModel.saveCustomer(c) { savedId ->
                                        navController.popBackStack()
                                        if (existing == null) {
                                            navController.navigate(Routes.customerDetail(savedId))
                                        }
                                    }
                                },
                            )
                        }

                        composable(Routes.POLICIES) {
                            PoliciesListScreen(
                                policiesState = policiesState,
                                onPolicyClick = { id -> navController.navigate(Routes.policyDetail(id)) },
                                onAddPolicy = { navController.navigate(Routes.policyForm()) },
                            )
                        }

                        composable(
                            route = Routes.POLICY_DETAIL,
                            arguments = listOf(navArgument("policyId") { type = NavType.StringType }),
                        ) { entry ->
                            val policyId = entry.arguments?.getString("policyId").orEmpty()
                            val docs = (documentsState as? UiState.Success)?.data.orEmpty()
                            val policy = policies.firstOrNull { it.id == policyId }
                            PolicyDetailScreen(
                                policy = policy,
                                documents = docs.filter { it.policyId == policyId },
                                reminders = reminders.filter { it.policyId == policyId },
                                payments = payments.filter { it.policyId == policyId },
                                onBack = { navController.popBackStack() },
                                onEdit = { navController.navigate(Routes.policyForm(policyId = policyId)) },
                                onDelete = {
                                    policy?.let {
                                        viewModel.deletePolicy(it) { navController.popBackStack() }
                                    }
                                },
                                onGenerateReminders = { policy?.let { viewModel.generateRemindersForPolicy(it) } },
                                onOpenCustomer = { cid -> navController.navigate(Routes.customerDetail(cid)) },
                                onRecordPayment = { pay -> phase2ViewModel.recordConfirmedPayment(pay) },
                                onCreateTask = { task -> phase2ViewModel.saveTask(task) },
                            )
                        }

                        composable(
                            route = Routes.POLICY_FORM,
                            arguments = listOf(
                                navArgument("policyId") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                },
                                navArgument("customerId") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                },
                            ),
                        ) { entry ->
                            val policyId = entry.arguments?.getString("policyId")
                            val customerId = entry.arguments?.getString("customerId")
                            val existing = policyId?.let { id -> policies.firstOrNull { it.id == id } }
                            PolicyFormScreen(
                                existing = existing,
                                customers = customers,
                                preselectedCustomerId = customerId,
                                isBusy = isBusy,
                                findDuplicatePolicy = viewModel::findDuplicatePolicy,
                                onBack = { navController.popBackStack() },
                                onCreateCustomerFirst = {
                                    navController.popBackStack()
                                    navController.navigate(Routes.customerForm())
                                },
                                onSave = { policy, autoRemind ->
                                    viewModel.savePolicy(policy, autoRemind) { savedId ->
                                        navController.popBackStack()
                                        if (existing == null) {
                                            navController.navigate(Routes.policyDetail(savedId))
                                        }
                                    }
                                },
                            )
                        }

                        composable(Routes.SCAN) {
                            ScanScreen(
                                scanState = scanState,
                                documentsState = documentsState,
                                isBusy = isBusy,
                                createCameraFile = viewModel::createCameraCaptureFile,
                                onDocTypeChange = viewModel::setScanDocType,
                                onProcessUri = viewModel::processScannedUri,
                                onSelectExistingCustomer = viewModel::selectScanCustomer,
                                onResetSession = {
                                    phase3ViewModel.resetDocIntelligence()
                                    viewModel.resetScanSession()
                                },
                                docIntelState = docIntelState,
                                onRunDocIntelligence = { text ->
                                    phase3ViewModel.runDocumentIntelligence(text, customers, policies)
                                },
                                onDecisionLogged = { summary, accepted ->
                                    phase3ViewModel.recordAiSuggestionDecision(summary, accepted)
                                },
                                onConfirmAndSave = { docType, customerName, existingCid, policyNo, planName, planNo, sumAssured, premium, freq, startDate, nextDue, maturity, term, ppt, nominee, relation, uncertain, createRem ->
                                    viewModel.confirmAndSaveScannedRecord(
                                        docType = docType,
                                        customerName = customerName,
                                        existingCustomerId = existingCid,
                                        policyNumber = policyNo,
                                        planName = planName,
                                        planNumber = planNo,
                                        sumAssured = sumAssured,
                                        premiumAmount = premium,
                                        frequency = freq,
                                        commencementDate = startDate,
                                        nextDueDate = nextDue,
                                        maturityDate = maturity,
                                        policyTermYears = term,
                                        premiumPayingTermYears = ppt,
                                        nomineeName = nominee,
                                        nomineeRelation = relation,
                                        uncertainFields = uncertain,
                                        createReminders = createRem,
                                        onSaved = { policyId ->
                                            phase3ViewModel.resetDocIntelligence()
                                            if (policyId.isNotBlank()) {
                                                navController.navigate(Routes.policyDetail(policyId))
                                            }
                                        },
                                    )
                                },
                            )
                        }

                        composable(Routes.REMINDERS) {
                            RemindersScreen(
                                remindersState = remindersState,
                                hasNotificationPermission = viewModel.hasNotificationPermission(),
                                onCreateReminder = { viewModel.saveCustomReminder(it) },
                                onUpdateStatus = { r, status, until, note ->
                                    viewModel.updateReminderStatus(r, status, until, note)
                                },
                                onOpenNotificationSettings = { navController.navigate(Routes.SETTINGS) },
                            )
                        }

                        // --- Phase 2 Destinations ---

                        composable(Routes.LEADS) {
                            LeadsListScreen(
                                leadsState = leadsState,
                                onLeadClick = { id -> navController.navigate(Routes.leadDetail(id)) },
                                onAddLead = { navController.navigate(Routes.leadForm()) },
                            )
                        }

                        composable(
                            route = Routes.LEAD_DETAIL,
                            arguments = listOf(navArgument("leadId") { type = NavType.StringType }),
                        ) { entry ->
                            val leadId = entry.arguments?.getString("leadId").orEmpty()
                            val lead = leads.firstOrNull { it.id == leadId }
                            LeadDetailScreen(
                                lead = lead,
                                customers = customers,
                                isBusy = isP2Busy,
                                onBack = { navController.popBackStack() },
                                onEdit = { navController.navigate(Routes.leadForm(leadId)) },
                                onChangeStage = { stage ->
                                    lead?.let { phase2ViewModel.saveLead(it.copy(stage = stage.name)) }
                                },
                                onAddInteraction = { note ->
                                    lead?.let { phase2ViewModel.appendLeadInteraction(it, note) }
                                },
                                onConvertToCustomer = { existingCid ->
                                    lead?.let {
                                        phase2ViewModel.convertLeadToCustomer(it, existingCid) { cid ->
                                            navController.navigate(Routes.customerDetail(cid))
                                        }
                                    }
                                },
                                onOpenCustomer = { cid -> navController.navigate(Routes.customerDetail(cid)) },
                            )
                        }

                        composable(
                            route = Routes.LEAD_FORM,
                            arguments = listOf(
                                navArgument("leadId") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                }
                            ),
                        ) { entry ->
                            val leadId = entry.arguments?.getString("leadId")
                            val existing = leadId?.let { id -> leads.firstOrNull { it.id == id } }
                            LeadFormScreen(
                                existing = existing,
                                defaultAgentName = profile?.displayName ?: "",
                                isBusy = isP2Busy,
                                onBack = { navController.popBackStack() },
                                onSave = { lead ->
                                    phase2ViewModel.saveLead(lead) { savedId ->
                                        navController.popBackStack()
                                        if (existing == null) {
                                            navController.navigate(Routes.leadDetail(savedId))
                                        }
                                    }
                                },
                            )
                        }

                        composable(Routes.TASKS) {
                            TasksScreen(
                                tasksState = tasksState,
                                onCreateTask = { phase2ViewModel.saveTask(it) },
                                onToggleComplete = { phase2ViewModel.toggleTaskComplete(it) },
                                onOpenReminders = { navController.navigate(Routes.REMINDERS) },
                                onOpenEngagement = { navController.navigate(Routes.ENGAGEMENT) },
                            )
                        }

                        composable(
                            route = Routes.MESSAGES,
                            arguments = listOf(
                                navArgument("customerId") { type = NavType.StringType; nullable = true; defaultValue = null },
                                navArgument("policyId") { type = NavType.StringType; nullable = true; defaultValue = null },
                                navArgument("category") { type = NavType.StringType; nullable = true; defaultValue = null },
                            ),
                        ) { entry ->
                            val cid = entry.arguments?.getString("customerId")
                            val pid = entry.arguments?.getString("policyId")
                            val cat = entry.arguments?.getString("category")?.let { MessageCategory.fromRaw(it) }
                            MessagingHubScreen(
                                customers = customers,
                                policies = policies,
                                templatesState = templatesState,
                                logsState = messageLogsState,
                                initialCustomerId = cid,
                                initialPolicyId = pid,
                                initialCategory = cat,
                                isBusy = isP2Busy,
                                checkConsent = phase2ViewModel::checkConsent,
                                onSaveTemplate = { phase2ViewModel.saveTemplate(it) },
                                onRecordDispatch = { customer, policyNo, channel, title, body, promo, handedOff ->
                                    phase2ViewModel.recordMessageDispatch(
                                        customer = customer,
                                        policyNumber = policyNo,
                                        channel = channel,
                                        templateTitle = title,
                                        renderedBody = body,
                                        promotional = promo,
                                        handedOffToApp = handedOff,
                                    )
                                },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(Routes.REPORTS) {
                            ReportsScreen(
                                leads = leads,
                                policies = policies,
                                tasks = tasks,
                                reminders = reminders,
                                payments = payments,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(Routes.SEARCH) {
                            GlobalSearchScreen(
                                customers = customers,
                                leads = leads,
                                policies = policies,
                                tasks = tasks,
                                onBack = { navController.popBackStack() },
                                onOpenCustomer = { cid -> navController.navigate(Routes.customerDetail(cid)) },
                                onOpenLead = { lid -> navController.navigate(Routes.leadDetail(lid)) },
                                onOpenPolicy = { pid -> navController.navigate(Routes.policyDetail(pid)) },
                                onOpenTasks = { navigateTab(Routes.TASKS) },
                            )
                        }

                        composable(Routes.ENGAGEMENT) {
                            val events = remember(customers, policies) {
                                phase2ViewModel.buildEngagementEvents(customers, policies)
                            }
                            EngagementScreen(
                                events = events,
                                onBack = { navController.popBackStack() },
                                onPreviewMessage = { cid, pid, cat ->
                                    navController.navigate(Routes.messages(cid, pid, cat))
                                },
                            )
                        }

                        // --- Phase 3 Destinations ---

                        composable(Routes.AI_ASSISTANT) {
                            val snapshot = remember(
                                customers, policies, leads, tasks, reminders, docs, payments, servicingCases, commissionEntries
                            ) {
                                phase3ViewModel.buildMinimalAuthorizedSnapshot(
                                    customers = customers,
                                    policies = policies,
                                    leads = leads,
                                    tasks = tasks,
                                    reminders = reminders,
                                    documents = docs,
                                    payments = payments,
                                    servicingCases = servicingCases,
                                    commissionEntries = commissionEntries,
                                )
                            }
                            AiAssistantScreen(
                                summaryState = dailySummaryState,
                                chatMessages = chatMessages,
                                qaState = qaState,
                                logsState = aiLogsState,
                                onGenerateSummary = { phase3ViewModel.generateDailySummary(snapshot) },
                                onAskQuestion = { q -> phase3ViewModel.askGroundedQuestion(q, snapshot) },
                                onClearChat = phase3ViewModel::clearChat,
                                onAcceptAction = { summary ->
                                    phase3ViewModel.recordAiSuggestionDecision(summary, accepted = true)
                                },
                                onOpenActionCategory = { category ->
                                    val key = category.lowercase()
                                    when {
                                        key.contains("proposal") || key.contains("lead") -> navigateTab(Routes.LEADS)
                                        key.contains("medical") || key.contains("claim") ||
                                            key.contains("loan") || key.contains("servicing") -> navController.navigate(Routes.SERVICING)
                                        key.contains("doc") || key.contains("ocr") || key.contains("scan") -> navController.navigate(Routes.SCAN)
                                        key.contains("premium") || key.contains("due") || key.contains("reminder") -> navController.navigate(Routes.REMINDERS)
                                        key.contains("maturit") || key.contains("revival") || key.contains("policy") -> navigateTab(Routes.POLICIES)
                                        key.contains("family") -> navController.navigate(Routes.FAMILIES)
                                        key.contains("commission") -> navController.navigate(Routes.COMMISSIONS)
                                        else -> navigateTab(Routes.TASKS)
                                    }
                                },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(Routes.FAMILIES) {
                            FamilyGroupsScreen(
                                groupsState = familyGroupsState,
                                customers = customers,
                                policies = policies,
                                onSaveGroup = { phase3ViewModel.saveFamilyGroup(it) },
                                onOpenPolicy = { pid -> navController.navigate(Routes.policyDetail(pid)) },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(Routes.SERVICING) {
                            ServicingTrackersScreen(
                                casesState = servicingCasesState,
                                policies = policies,
                                onSaveCase = { phase3ViewModel.saveServicingCase(it) },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(Routes.COMMISSIONS) {
                            CommissionAnalyticsScreen(
                                policies = policies,
                                leads = leads,
                                tasks = tasks,
                                reminders = reminders,
                                configs = commissionConfigs,
                                entries = commissionEntries,
                                onSaveConfig = { phase3ViewModel.saveCommissionConfig(it) },
                                onSaveEntry = { phase3ViewModel.saveCommissionEntry(it) },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(Routes.PLAY_READINESS) {
                            PlayReadinessScreen(onBack = { navController.popBackStack() })
                        }

                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                profileState = profileState,
                                auditState = auditState,
                                isBusy = isBusy,
                                onBack = { navController.popBackStack() },
                                onSaveProfile = { viewModel.updateProfile(it) },
                                onBuildExportJson = {
                                    viewModel.buildExportPayload(
                                        leads = leads,
                                        tasks = tasks,
                                        messageTemplates = messageTemplates,
                                        messageLogs = messageLogs,
                                        premiumPayments = payments,
                                        familyGroups = familyGroups,
                                        servicingCases = servicingCases,
                                        commissionConfigs = commissionConfigs,
                                        commissionEntries = commissionEntries,
                                        aiActionLogs = aiLogs,
                                    )
                                },
                                onDeleteAllData = {
                                    scope.launch {
                                        phase3ViewModel.wipePhase3Data()
                                        phase2ViewModel.wipePhase2Data()
                                        viewModel.deleteAllDataAndSignOut(onDeleted = onSignOut)
                                    }
                                },
                                onSignOut = onSignOut,
                                onOpenPlayReadiness = { navController.navigate(Routes.PLAY_READINESS) },
                            )
                        }
                    }
                }
            }
        }
    }
}

package com.example

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AgentTask
import com.example.data.model.TaskStatus
import com.example.data.reminders.ReminderScheduler
import com.example.data.reports.BusinessReportSummary
import com.example.data.reports.ReportExporter
import com.example.ui.screens.PlayReadinessScreen
import com.example.ui.theme.AgentProTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AgentProRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `app metadata strings and support email are properly configured`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        val supportEmail = context.getString(R.string.support_email)
        val disclaimer = context.getString(R.string.disclaimer_independence)

        assertEquals("AgentPro CRM", appName)
        assertTrue("App title must be <= 30 chars for Play policy", appName.length <= 30)
        assertEquals("satyamrajpoot1286@gmail.com", supportEmail)
        assertFalse(supportEmail.contains(".example"))
        assertTrue(disclaimer.contains("Not affiliated", ignoreCase = true))
    }

    @Test
    fun `manifest declares zero prohibited Play Store permissions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val perms = pkgInfo.requestedPermissions?.toSet().orEmpty()
        val forbidden = listOf(
            "android.permission.READ_SMS",
            "android.permission.SEND_SMS",
            "android.permission.RECEIVE_SMS",
            "android.permission.READ_CONTACTS",
            "android.permission.READ_CALL_LOG",
            "android.permission.READ_MEDIA_IMAGES",
            "android.permission.READ_MEDIA_VIDEO",
            "android.permission.READ_EXTERNAL_STORAGE",
            "android.permission.ACCESS_FINE_LOCATION",
            "android.permission.ACCESS_BACKGROUND_LOCATION",
        )
        forbidden.forEach { perm ->
            assertFalse("Forbidden permission declared: $perm", perm in perms)
        }
    }

    @Test
    fun `pdf report filename sanitizes special characters in periodLabel`() {
        val fileName = ReportExporter.reportFileName("Dec/2026: Q4?")
        assertEquals("AgentPro_Report_Dec_2026__Q4.pdf", fileName)
        assertFalse(fileName.contains("/"))
        assertFalse(fileName.contains(":"))
        assertEquals("AgentPro_Report_report.pdf", ReportExporter.reportFileName("///"))
    }

    @Test
    fun `reminder scheduler cancelTaskReminder does not crash when no alarm exists`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val scheduler = ReminderScheduler(context)
        scheduler.cancelTaskReminder("nonexistent_task_id")
        scheduler.cancelReminder("nonexistent_reminder_id")
        // Scheduling a past-date task safely returns false
        val pastTask = AgentTask(id = "past1", title = "Old call", dueDate = "2020-01-01", status = TaskStatus.PENDING.name)
        assertFalse(scheduler.scheduleTaskReminder(pastTask))
    }

    @Test
    fun `play readiness screen opens privacy policy data safety and content rating dialogs`() {
        composeRule.setContent {
            AgentProTheme {
                PlayReadinessScreen(onBack = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("view_privacy_policy_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Privacy Policy").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("view_data_safety_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Data Safety Answers").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("view_content_rating_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Content Rating & App Content").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()
    }

    @Test
    fun `full phase 1 to 3 JSON export includes all 15 sections and schema version`() {
        val jsonStr = com.example.data.util.AgentDataExporter.buildExportJson(
            profile = com.example.data.model.AgentProfile(displayName = "Ravi Verma", email = "ravi@test.com", mobile = "9876543210"),
            customers = listOf(com.example.data.model.Customer(id = "c1", fullName = "Anita", anniversaryDate = "2015-02-14", whatsappOptIn = true)),
            policies = listOf(com.example.data.model.Policy(id = "p1", customerId = "c1", policyNumber = "9001", planNumber = "915", nomineeName = "Raj")),
            documents = listOf(com.example.data.model.ScannedDocument(id = "d1", customerId = "c1", policyId = "p1", fileName = "bond.pdf")),
            reminders = listOf(com.example.data.model.Reminder(id = "r1", customerId = "c1", policyId = "p1", title = "Due soon")),
            leads = listOf(com.example.data.model.Lead(id = "l1", fullName = "Suresh")),
            tasks = listOf(com.example.data.model.AgentTask(id = "t1", title = "Call Suresh")),
            messageTemplates = listOf(com.example.data.model.MessageTemplate(id = "tm1", title = "Renewal Reminder")),
            messageLogs = listOf(com.example.data.model.MessageLog(id = "ml1", templateTitle = "Renewal Reminder")),
            premiumPayments = listOf(com.example.data.model.PremiumPayment(id = "pay1", amountPaid = 12000L)),
            familyGroups = listOf(com.example.data.model.FamilyGroup(id = "fg1", familyName = "Verma Household")),
            servicingCases = listOf(com.example.data.model.ServicingCase(id = "sc1", title = "Revival follow-up")),
            commissionConfigs = listOf(com.example.data.model.CommissionConfig(id = "cc1", planCategory = "Endowment")),
            commissionEntries = listOf(com.example.data.model.CommissionEntry(id = "ce1", amountCredited = 3500L)),
            aiActionLogs = listOf(com.example.data.model.AiActionLog(id = "al1", actionType = "DAILY_SUMMARY")),
            exportedAt = "2026-12-26",
        )
        val root = org.json.JSONObject(jsonStr)
        assertEquals("phase-3-full", root.getString("schemaVersion"))
        assertEquals("AgentPro CRM", root.getString("app"))
        assertEquals("2026-12-26", root.getString("exportedAt"))
        assertEquals("9876543210", root.getJSONObject("agent").getString("mobile"))

        listOf(
            "customers", "policies", "documents", "reminders",
            "leads", "tasks", "messageTemplates", "messageLogs",
            "premiumPayments", "familyGroups", "servicingCases",
            "commissionConfigs", "commissionEntries", "aiActionLogs",
        ).forEach { key ->
            assertTrue("Expected non-empty array for $key", root.getJSONArray(key).length() == 1)
        }
        assertEquals("2015-02-14", root.getJSONArray("customers").getJSONObject(0).getString("anniversaryDate"))
        assertEquals("915", root.getJSONArray("policies").getJSONObject(0).getString("planNumber"))
        assertEquals("Verma Household", root.getJSONArray("familyGroups").getJSONObject(0).getString("familyName"))
        assertEquals(3500L, root.getJSONArray("commissionEntries").getJSONObject(0).getLong("amountCredited"))
    }

    @Test
    fun `dashboard shows top 4 quick actions and opens More Workspace Tools sheet`() {
        var openedServicing = false
        composeRule.setContent {
            AgentProTheme {
                com.example.ui.screens.DashboardScreen(
                    profileState = com.example.data.model.UiState.Success(
                        com.example.data.model.AgentProfile(displayName = "Anita Rao")
                    ),
                    customersState = com.example.data.model.UiState.Success(emptyList()),
                    policiesState = com.example.data.model.UiState.Success(emptyList()),
                    remindersState = com.example.data.model.UiState.Success(emptyList()),
                    auditState = com.example.data.model.UiState.Success(emptyList()),
                    onAddClient = {},
                    onAddPolicy = {},
                    onOpenScan = {},
                    onOpenReminders = {},
                    onOpenCustomers = {},
                    onOpenPolicies = {},
                    onOpenSettings = {},
                    onCompleteReminder = {},
                    onOpenServicing = { openedServicing = true },
                    leadsCount = 3,
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("quick_add_client"))
        composeRule.onNodeWithTag("quick_add_client").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_scan_doc").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_ai_assistant").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_reminders").assertIsDisplayed()

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("more_tools_hub_button"))
        composeRule.onNodeWithTag("more_tools_hub_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("More Workspace Tools").assertIsDisplayed()
        composeRule.onNodeWithTag("hub_leads").assertIsDisplayed()
        composeRule.onNodeWithTag("hub_commissions").assertExists()
        composeRule.onNodeWithTag("hub_play_readiness").assertExists()
        composeRule.onNodeWithTag("hub_servicing").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(openedServicing)
    }

    @Test
    fun `ai assistant priority action cards open the linked screen category`() {
        val openedCategories = mutableListOf<String>()
        val summary = com.example.data.model.AiDailySummaryResult(
            overview = "2 priority items need your review today.",
            highlights = listOf("1 proposal pending follow-up", "1 medical appointment due this week"),
            missingOrUnverified = emptyList(),
            prioritizedActions = listOf(
                com.example.data.model.AiPriorityAction(
                    title = "Follow up pending proposal",
                    category = "Proposal",
                    reason = "Submitted 4 days ago",
                    urgency = "HIGH",
                ),
                com.example.data.model.AiPriorityAction(
                    title = "Confirm medical appointment",
                    category = "Medical",
                    reason = "Scheduled this week",
                    urgency = "URGENT",
                ),
            ),
            disclaimer = "AI suggestions require advisor verification.",
            modelUsed = "Gemini Flash",
        )
        composeRule.setContent {
            AgentProTheme {
                com.example.ui.screens.AiAssistantScreen(
                    summaryState = com.example.data.model.AiTaskState.Success(summary),
                    chatMessages = emptyList(),
                    qaState = com.example.data.model.AiTaskState.Idle,
                    logsState = com.example.data.model.UiState.Success(emptyList()),
                    onGenerateSummary = {},
                    onAskQuestion = {},
                    onClearChat = {},
                    onAcceptAction = {},
                    onBack = {},
                    onOpenActionCategory = { openedCategories += it },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("ai_action_open_proposal"))
        composeRule.onNodeWithTag("ai_action_open_proposal").assertIsDisplayed().performClick()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("ai_action_open_medical"))
        composeRule.onNodeWithTag("ai_action_open_medical").assertIsDisplayed().performClick()
        assertEquals(listOf("Proposal", "Medical"), openedCategories)
    }

    @Test
    fun `firebase google sign-in web client id resource is non-blank and sha1 helper does not crash`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val clientId = context.getString(R.string.default_web_client_id)
        assertTrue(clientId.endsWith(".apps.googleusercontent.com"))
        // Under Robolectric test package without APK signature, getAppSigningSha1 returns null safely without crashing
        val sha1 = com.example.data.firebase.getAppSigningSha1(context)
        assertTrue(sha1 == null || sha1.contains(":"))
    }
}

package com.example

import com.example.data.model.AgentTask
import com.example.data.model.CommissionEntry
import com.example.data.model.Customer
import com.example.data.model.Lead
import com.example.data.model.LeadStage
import com.example.data.model.MessageChannel
import com.example.data.model.Policy
import com.example.data.model.PolicyStatus
import com.example.data.model.PremiumFrequency
import com.example.data.model.PremiumPayment
import com.example.data.model.Reminder
import com.example.data.model.ReminderStatus
import com.example.data.model.RepeatSchedule
import com.example.data.model.ServicingCase
import com.example.data.model.ServicingCaseType
import com.example.data.model.ServicingStatus
import com.example.data.model.TaskStatus
import com.example.data.ocr.OnDeviceOcrEngine
import com.example.data.reports.ReportExporter
import com.example.data.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentProLogicUnitTest {

    @Test
    fun `formatters validate ISO dates strictly`() {
        assertTrue(Formatters.isValidIsoDate("2026-12-25"))
        assertTrue(Formatters.isValidIsoDate("2024-02-29")) // leap year
        assertFalse(Formatters.isValidIsoDate("2026-02-29")) // non-leap year
        assertFalse(Formatters.isValidIsoDate("2026-02-31"))
        assertFalse(Formatters.isValidIsoDate("25/12/2026"))
        assertFalse(Formatters.isValidIsoDate("2026-12-25abc"))
        assertFalse(Formatters.isValidIsoDate(""))
    }

    @Test
    fun `formatters compute offset and recurring dates accurately`() {
        assertEquals("2026-12-30", Formatters.offsetDaysIso("2026-12-25", 5))
        assertEquals("2026-12-10", Formatters.offsetDaysIso("2026-12-25", -15))
        assertEquals("2026-12-26", Formatters.nextRecurringDate("2026-12-25", RepeatSchedule.DAILY))
        assertEquals("2027-01-01", Formatters.nextRecurringDate("2026-12-25", RepeatSchedule.WEEKLY))
        assertEquals("2027-01-25", Formatters.nextRecurringDate("2026-12-25", RepeatSchedule.MONTHLY))
        assertNull(Formatters.nextRecurringDate("2026-12-25", RepeatSchedule.NONE))
    }

    @Test
    fun `formatters daysUntil handles today future past and invalid dates`() {
        val today = Formatters.todayIso()
        assertEquals(0, Formatters.daysUntil(today))
        assertEquals(7, Formatters.daysUntil(Formatters.offsetDaysIso(today, 7)))
        assertEquals(-3, Formatters.daysUntil(Formatters.offsetDaysIso(today, -3)))
        assertNull(Formatters.daysUntil("not-a-date"))
    }

    @Test
    fun `formatters formatInr marks zero or negative as unverified`() {
        assertEquals("Unverified", Formatters.formatInr(0L))
        assertEquals("Unverified", Formatters.formatInr(-500L))
        assertEquals("—", Formatters.formatInrOrDash(0L))
        assertTrue(Formatters.formatInr(50_000L).contains("50,000"))
    }

    @Test
    fun `ocr engine extracts policy fields and rejects impossible calendar dates`() {
        val ocr = OnDeviceOcrEngine()
        val sample = """
            Policy No: 987654321
            Plan Name: Jeevan Anand
            Plan No: 915
            Life Assured: Mr. Rajesh Sharma
            Sum Assured: Rs. 5,00,000
            Instalment Premium: Rs. 24,500.00
            Mode: Half-Yearly
            Date of Commencement: 15/06/2022
            Next Due Date: 31/02/2026
            Maturity Date: 15/06/2042
            Policy Term: 20 yrs
            PPT: 15 yrs
            Nominee: Mrs. Anita Sharma
        """.trimIndent()

        val draft = ocr.parsePolicyText(sample)
        assertEquals("987654321", draft.policyNumber)
        assertEquals("915", draft.planNumber)
        assertEquals("Jeevan Anand", draft.planName)
        assertEquals("Rajesh Sharma", draft.customerName)
        assertEquals("500000", draft.sumAssured)
        assertEquals("24500", draft.premiumAmount)
        assertEquals(PremiumFrequency.HALF_YEARLY, draft.frequency)
        assertEquals("2022-06-15", draft.commencementDate)
        assertEquals("2042-06-15", draft.maturityDate)
        assertEquals("20", draft.policyTermYears)
        assertEquals("15", draft.premiumPayingTermYears)
        assertEquals("Anita Sharma", draft.nomineeName)
        // Impossible date 31/02/2026 must be dropped and flagged uncertain
        assertEquals("", draft.nextDueDate)
        assertTrue("nextDueDate" in draft.uncertainFields)
    }

    @Test
    fun `ocr engine does not capture next line header when field value is empty`() {
        val ocr = OnDeviceOcrEngine()
        val sample = """
            Life Assured:
            Policy No: 123456789
            Nominee:
            Plan No: 914
        """.trimIndent()
        val draft = ocr.parsePolicyText(sample)
        assertEquals("", draft.customerName)
        assertEquals("", draft.nomineeName)
        assertTrue("customerName" in draft.uncertainFields)
        assertTrue("nomineeName" in draft.uncertainFields)
    }

    @Test
    fun `report exporter keeps due amounts strictly separate from confirmed paid receipts`() {
        val today = Formatters.todayIso()
        val period = today.take(7)
        val futureDue = Formatters.offsetDaysIso(today, 2)
        val pastDue = Formatters.offsetDaysIso(today, -5)
        // Ensure futureDue stays inside the same period check when near month end
        val policies = listOf(
            Policy(id = "p1", policyNumber = "111", planName = "Plan A", premiumAmount = 10_000L, nextDueDate = today),
            Policy(id = "p2", policyNumber = "222", planName = "Plan B", premiumAmount = 20_000L, nextDueDate = pastDue),
            Policy(id = "p3", policyNumber = "333", planName = "Plan C", premiumAmount = 15_000L, nextDueDate = futureDue),
        )
        val payments = listOf(
            PremiumPayment(id = "pay1", policyId = "p1", policyNumberSnapshot = "111", customerNameSnapshot = "=SUM(A1:A2)", amountPaid = 10_000L, paidDate = today, receiptNumber = "RCP\"01"),
        )
        val summary = ReportExporter.computeSummary(
            periodPrefix = period,
            periodLabel = period,
            leads = listOf(Lead(id = "l1", fullName = "A", stage = LeadStage.PROPOSAL_SUBMITTED.name, nextFollowUpDate = today)),
            policies = policies,
            tasks = listOf(AgentTask(id = "t1", title = "Call", dueDate = today, status = TaskStatus.COMPLETED.name, completedAtIso = today)),
            reminders = listOf(Reminder(id = "r1", title = "Due", dueDate = today, status = ReminderStatus.COMPLETED.name)),
            payments = payments,
        )

        assertEquals(10_000L, summary.confirmedPaidAmount)
        assertEquals(1, summary.confirmedPaymentsCount)
        assertEquals(20_000L, summary.overdueUnpaidAmountEstimate)
        assertEquals(1, summary.leadsCount)
        assertEquals(1, summary.proposalsCount)
        assertEquals(1, summary.tasksCompletedCount)
        assertEquals(1, summary.remindersHandledCount)

        val csv = ReportExporter.buildCsv(summary, policies, payments)
        // Verify CSV formula injection is neutralized with leading apostrophe and quotes doubled
        assertTrue(csv.contains("\"'=SUM(A1:A2)\""))
        assertTrue(csv.contains("\"RCP\"\"01\""))
        assertTrue(csv.contains("Estimated Upcoming Dues"))
        assertTrue(csv.contains("Confirmed Paid Premiums"))
    }

    @Test
    fun `enum fromRaw fallbacks never crash on unknown values`() {
        assertNotNull(LeadStage.fromRaw("GARBAGE"))
        assertNotNull(PolicyStatus.fromRaw("GARBAGE"))
        assertNotNull(PremiumFrequency.fromRaw("GARBAGE"))
        assertNotNull(ServicingCaseType.fromRaw("GARBAGE"))
        assertNotNull(ServicingStatus.fromRaw("GARBAGE"))
        assertNotNull(MessageChannel.WHATSAPP)
        assertEquals(ServicingCaseType.REVIVAL, ServicingCaseType.fromRaw(null))
        assertEquals(ServicingStatus.OPEN, ServicingStatus.fromRaw(null))
    }

    @Test
    fun `customer consent and policy data model invariants hold`() {
        val optedOut = Customer(fullName = "Test", optedOutAll = true, whatsappOptIn = true, smsOptIn = true, consentCaptured = true)
        assertTrue(optedOut.optedOutAll)
        val commission = CommissionEntry(amountCredited = 5000L, creditedDate = "2026-12-25")
        assertEquals(5000L, commission.amountCredited)
        val medicalCase = ServicingCase(caseType = ServicingCaseType.MEDICAL.name, title = "Blood test", restrictedSensitive = true)
        assertEquals(ServicingCaseType.MEDICAL, medicalCase.caseTypeEnum)
        assertTrue(medicalCase.restrictedSensitive)
    }

    @Test
    fun `aiActionTargetLabel maps every CRM category to its linked screen label`() {
        assertEquals("Open Leads", com.example.ui.screens.aiActionTargetLabel("Proposal"))
        assertEquals("Open Leads", com.example.ui.screens.aiActionTargetLabel("Lead Follow-up"))
        assertEquals("Open Servicing", com.example.ui.screens.aiActionTargetLabel("Medical"))
        assertEquals("Open Servicing", com.example.ui.screens.aiActionTargetLabel("Claim"))
        assertEquals("Open Servicing", com.example.ui.screens.aiActionTargetLabel("Policy Loan"))
        assertEquals("Open Scanner", com.example.ui.screens.aiActionTargetLabel("Missing Document"))
        assertEquals("Open Reminders", com.example.ui.screens.aiActionTargetLabel("Premium Due"))
        assertEquals("Open Policies", com.example.ui.screens.aiActionTargetLabel("Maturity"))
        assertEquals("Open Policies", com.example.ui.screens.aiActionTargetLabel("Revival"))
        assertEquals("Open Families", com.example.ui.screens.aiActionTargetLabel("Family Review"))
        assertEquals("Open Commissions", com.example.ui.screens.aiActionTargetLabel("Commission"))
        assertEquals("Open Tasks", com.example.ui.screens.aiActionTargetLabel("General Follow-up"))
    }

    @Test
    fun `sign-in diagnostics never return empty messages and include SHA-1 guidance`() {
        val sha = "A1:F8:F1:96:58:DB:CA:7F:D0:29:36:81:6B:1B:B0:0F:29:99:5E:18"
        val genericCancel = com.example.data.firebase.buildCancellationMessage("activity is cancelled by the user", sha)
        assertTrue(genericCancel.contains("Google Sign-In closed before completing"))
        assertTrue(genericCancel.contains(sha))

        val cooldownCancel = com.example.data.firebase.buildCancellationMessage(
            "Caller has been temporarily blocked due to too many canceled sign-in prompts",
            sha,
        )
        assertTrue(cooldownCancel.contains("temporarily paused"))

        val noCredMsg = com.example.data.firebase.buildSignInErrorMessage(
            androidx.credentials.exceptions.NoCredentialException("No credentials available"),
            sha,
        )
        assertTrue(noCredMsg.contains("Settings"))
        assertTrue(noCredMsg.contains(sha))

        val devErrorMsg = com.example.data.firebase.buildSignInErrorMessage(
            IllegalStateException("[10] Developer console is not set up correctly"),
            sha,
        )
        assertTrue(devErrorMsg.contains("configuration mismatch"))
        assertTrue(devErrorMsg.contains(sha))
    }
}

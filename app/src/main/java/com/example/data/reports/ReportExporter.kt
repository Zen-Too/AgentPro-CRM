package com.example.data.reports

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.example.data.model.AgentTask
import com.example.data.model.Lead
import com.example.data.model.LeadStage
import com.example.data.model.Policy
import com.example.data.model.PremiumPayment
import com.example.data.model.Reminder
import com.example.data.model.ReminderStatus
import com.example.data.model.TaskStatus
import com.example.data.util.Formatters
import java.io.File
import java.io.FileOutputStream

data class BusinessReportSummary(
    val periodLabel: String,
    val leadsCount: Int,
    val proposalsCount: Int,
    val policiesCount: Int,
    val tasksCompletedCount: Int,
    val remindersHandledCount: Int,
    val upcomingDueAmountEstimate: Long,
    val overdueUnpaidAmountEstimate: Long,
    val confirmedPaidAmount: Long,
    val confirmedPaymentsCount: Int,
)

object ReportExporter {

    fun computeSummary(
        periodPrefix: String, // "YYYY-MM" or "YYYY"
        periodLabel: String,
        leads: List<Lead>,
        policies: List<Policy>,
        tasks: List<AgentTask>,
        reminders: List<Reminder>,
        payments: List<PremiumPayment>,
    ): BusinessReportSummary {
        val today = Formatters.todayIso()
        val leadsInPeriod = leads.filter { l ->
            val createdIso = l.createdAt?.toDate()?.let {
                java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(it)
            }.orEmpty()
            createdIso.startsWith(periodPrefix) || l.nextFollowUpDate.startsWith(periodPrefix)
        }
        val proposalsInPeriod = leadsInPeriod.count {
            it.stageEnum in listOf(LeadStage.PROPOSAL_IN_PROGRESS, LeadStage.PROPOSAL_SUBMITTED, LeadStage.CONVERTED)
        }
        val policiesInPeriod = policies.filter { p ->
            p.commencementDate.startsWith(periodPrefix) || p.nextDueDate.startsWith(periodPrefix) ||
                (p.createdAt?.toDate()?.let {
                    java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(it)
                }.orEmpty().startsWith(periodPrefix))
        }
        val tasksCompleted = tasks.count {
            it.statusEnum == TaskStatus.COMPLETED && it.completedAtIso.ifBlank { it.dueDate }.startsWith(periodPrefix)
        }
        val remindersHandled = reminders.count {
            it.statusEnum in listOf(ReminderStatus.COMPLETED, ReminderStatus.DISMISSED) &&
                it.dueDate.startsWith(periodPrefix)
        }

        val paidPolicyIdsInPeriod = payments
            .filter { it.paidDate.startsWith(periodPrefix) }
            .map { it.policyId }
            .toSet()

        val upcomingDueEstimate = policies
            .filter { it.nextDueDate.startsWith(periodPrefix) && it.nextDueDate >= today && it.id !in paidPolicyIdsInPeriod }
            .sumOf { it.premiumAmount }

        val overdueUnpaidEstimate = policies
            .filter { Formatters.isValidIsoDate(it.nextDueDate) && it.nextDueDate < today && it.id !in paidPolicyIdsInPeriod }
            .sumOf { it.premiumAmount }

        val periodPayments = payments.filter { it.paidDate.startsWith(periodPrefix) }
        val confirmedPaid = periodPayments.sumOf { it.amountPaid }

        return BusinessReportSummary(
            periodLabel = periodLabel,
            leadsCount = leadsInPeriod.size,
            proposalsCount = proposalsInPeriod,
            policiesCount = policiesInPeriod.size,
            tasksCompletedCount = tasksCompleted,
            remindersHandledCount = remindersHandled,
            upcomingDueAmountEstimate = upcomingDueEstimate,
            overdueUnpaidAmountEstimate = overdueUnpaidEstimate,
            confirmedPaidAmount = confirmedPaid,
            confirmedPaymentsCount = periodPayments.size,
        )
    }

    private fun csvField(value: String): String {
        val trimmed = value.replace("\r", " ").replace("\n", " ")
        val neutralized = if (trimmed.isNotEmpty() && trimmed[0] in charArrayOf('=', '+', '-', '@', '\t')) {
            "'$trimmed"
        } else trimmed
        return "\"${neutralized.replace("\"", "\"\"")}\""
    }

    fun buildCsv(summary: BusinessReportSummary, policies: List<Policy>, payments: List<PremiumPayment>): String {
        val sb = StringBuilder()
        sb.appendLine("AgentPro CRM Business Report (${summary.periodLabel})")
        sb.appendLine("DISCLAIMER,\"Agent-entered and estimated figures only. Not official LIC records.\"")
        sb.appendLine()
        sb.appendLine("Metric,Value")
        sb.appendLine("Leads Tracked,${summary.leadsCount}")
        sb.appendLine("Proposals (In Progress / Submitted / Converted),${summary.proposalsCount}")
        sb.appendLine("Policies Entered / Active in Period,${summary.policiesCount}")
        sb.appendLine("Tasks Completed,${summary.tasksCompletedCount}")
        sb.appendLine("Reminders Handled,${summary.remindersHandledCount}")
        sb.appendLine("Estimated Upcoming Dues (INR - Unconfirmed),${summary.upcomingDueAmountEstimate}")
        sb.appendLine("Estimated Overdue Unpaid (INR - Unconfirmed),${summary.overdueUnpaidAmountEstimate}")
        sb.appendLine("Confirmed Paid Premiums (INR - Receipt Verified),${summary.confirmedPaidAmount}")
        sb.appendLine()
        sb.appendLine("Confirmed Payment Receipts")
        sb.appendLine("Paid Date,Policy Number,Client,Amount (INR),Mode,Receipt Ref")
        payments.forEach { p ->
            sb.appendLine("${csvField(p.paidDate)},${csvField(p.policyNumberSnapshot)},${csvField(p.customerNameSnapshot)},${p.amountPaid},${csvField(p.paymentModeEnum.label)},${csvField(p.receiptNumber)}")
        }
        sb.appendLine()
        sb.appendLine("Scheduled Policy Dues (Separate from Paid)")
        sb.appendLine("Policy Number,Client,Plan,Premium Estimate (INR),Next Due Date,Status")
        policies.forEach { pol ->
            sb.appendLine("${csvField(pol.policyNumber)},${csvField(pol.customerNameSnapshot)},${csvField(pol.planName)},${pol.premiumAmount},${csvField(pol.nextDueDate)},${csvField(pol.statusEnum.label)}")
        }
        return sb.toString()
    }

    fun reportFileName(periodLabel: String): String {
        val safeLabel = periodLabel.replace(Regex("[^A-Za-z0-9_-]"), "_").trim('_').take(40).ifBlank { "report" }
        return "AgentPro_Report_$safeLabel.pdf"
    }

    fun generatePdfReportFile(context: Context, summary: BusinessReportSummary): File {
        val dir = File(context.cacheDir, "captures").apply { mkdirs() }
        val file = File(dir, reportFileName(summary.periodLabel))
        val doc = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            val titlePaint = Paint().apply {
                color = Color.rgb(12, 45, 76)
                textSize = 22f
                isFakeBoldText = true
            }
            val subtitlePaint = Paint().apply {
                color = Color.rgb(71, 85, 105)
                textSize = 11f
            }
            val headingPaint = Paint().apply {
                color = Color.rgb(12, 45, 76)
                textSize = 14f
                isFakeBoldText = true
            }
            val bodyPaint = Paint().apply {
                color = Color.rgb(15, 23, 42)
                textSize = 12f
            }
            val warnPaint = Paint().apply {
                color = Color.rgb(180, 83, 9)
                textSize = 10f
            }

            var y = 60f
            canvas.drawText("AgentPro CRM — Business Report", 42f, y, titlePaint)
            y += 22f
            canvas.drawText("Period: ${summary.periodLabel}   •   Generated: ${Formatters.todayIso()}", 42f, y, subtitlePaint)
            y += 24f
            canvas.drawText("DISCLAIMER: Agent-entered estimates only. Not official LIC of India records.", 42f, y, warnPaint)
            y += 34f

            canvas.drawText("Activity Summary", 42f, y, headingPaint)
            y += 22f
            val metrics = listOf(
                "Leads Tracked" to summary.leadsCount.toString(),
                "Proposals (In Progress / Submitted / Converted)" to summary.proposalsCount.toString(),
                "Policies Entered / Active in Period" to summary.policiesCount.toString(),
                "Daily Tasks Completed" to summary.tasksCompletedCount.toString(),
                "Due-Date Reminders Handled" to summary.remindersHandledCount.toString(),
            )
            metrics.forEach { (label, valText) ->
                canvas.drawText(label, 52f, y, bodyPaint)
                canvas.drawText(valText, 480f, y, bodyPaint)
                y += 20f
            }

            y += 22f
            canvas.drawText("Separated Financial Figures (Due vs Confirmed Paid)", 42f, y, headingPaint)
            y += 24f
            canvas.drawText("Estimated Upcoming Dues (Unconfirmed):", 52f, y, bodyPaint)
            canvas.drawText(Formatters.formatInrOrDash(summary.upcomingDueAmountEstimate), 410f, y, bodyPaint)
            y += 22f
            canvas.drawText("Estimated Overdue Unpaid (Unconfirmed):", 52f, y, bodyPaint)
            canvas.drawText(Formatters.formatInrOrDash(summary.overdueUnpaidAmountEstimate), 410f, y, bodyPaint)
            y += 22f
            canvas.drawText("Confirmed Paid Premiums (${summary.confirmedPaymentsCount} receipt(s)):", 52f, y, bodyPaint)
            canvas.drawText(Formatters.formatInrOrDash(summary.confirmedPaidAmount), 410f, y, bodyPaint)

            y += 40f
            canvas.drawText("Unpaid/due amounts are NEVER combined with confirmed paid receipts.", 42f, y, subtitlePaint)
            doc.finishPage(page)

            FileOutputStream(file).use { doc.writeTo(it) }
            return file
        } finally {
            doc.close()
        }
    }
}

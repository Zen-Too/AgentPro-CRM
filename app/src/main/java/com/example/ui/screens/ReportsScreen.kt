package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.model.AgentTask
import com.example.data.model.Lead
import com.example.data.model.Policy
import com.example.data.model.PremiumPayment
import com.example.data.model.Reminder
import com.example.data.reports.ReportExporter
import com.example.data.util.Formatters
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.InfoBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainerDark
import com.example.ui.theme.AmberContainerLight
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BurnishedGoldDark
import com.example.ui.theme.EmeraldContainerDark
import com.example.ui.theme.EmeraldContainerLight
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.MonoDataStyle
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    leads: List<Lead>,
    policies: List<Policy>,
    tasks: List<AgentTask>,
    reminders: List<Reminder>,
    payments: List<PremiumPayment>,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    var monthlyMode by remember { mutableStateOf(true) }
    var periodOffset by remember { mutableIntStateOf(0) }

    val (periodPrefix, periodLabel) = remember(monthlyMode, periodOffset) {
        val cal = Calendar.getInstance()
        if (monthlyMode) {
            cal.add(Calendar.MONTH, periodOffset)
            SimpleDateFormat("yyyy-MM", Locale.US).format(cal.time) to
                SimpleDateFormat("MMMM yyyy", Locale.US).format(cal.time)
        } else {
            cal.add(Calendar.YEAR, periodOffset)
            val yr = SimpleDateFormat("yyyy", Locale.US).format(cal.time)
            yr to "Year $yr"
        }
    }

    val summary = remember(periodPrefix, periodLabel, leads, policies, tasks, reminders, payments) {
        ReportExporter.computeSummary(
            periodPrefix = periodPrefix,
            periodLabel = periodLabel,
            leads = leads,
            policies = policies,
            tasks = tasks,
            reminders = reminders,
            payments = payments,
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Business Reports") },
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 36.dp),
        ) {
            item {
                InfoBanner(
                    text = "Figures below are agent-entered estimates and local logs — NOT official LIC of India records. Unpaid/due estimates are strictly separated from confirmed paid receipts.",
                    isWarning = true,
                )
            }

            item {
                ElevatedLedgerCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = monthlyMode,
                                onClick = { monthlyMode = true; periodOffset = 0 },
                                label = { Text("Monthly") },
                                modifier = Modifier.testTag("report_mode_monthly"),
                            )
                            FilterChip(
                                selected = !monthlyMode,
                                onClick = { monthlyMode = false; periodOffset = 0 },
                                label = { Text("Yearly") },
                                modifier = Modifier.testTag("report_mode_yearly"),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            IconButton(onClick = { periodOffset -= 1 }) {
                                Icon(Icons.Outlined.ChevronLeft, contentDescription = "Previous period")
                            }
                            Text(periodLabel, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            IconButton(onClick = { periodOffset += 1 }) {
                                Icon(Icons.Outlined.ChevronRight, contentDescription = "Next period")
                            }
                        }
                    }
                }
            }

            item { SectionHeader(title = "Activity Counts") }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricCard("Leads Tracked", summary.leadsCount.toString(), Modifier.weight(1f))
                        MetricCard("Proposals", summary.proposalsCount.toString(), Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricCard("Policies", summary.policiesCount.toString(), Modifier.weight(1f))
                        MetricCard("Tasks Done", summary.tasksCompletedCount.toString(), Modifier.weight(1f))
                    }
                    MetricCard("Due-Date Reminders Handled", summary.remindersHandledCount.toString(), Modifier.fillMaxWidth())
                }
            }

            item { SectionHeader(title = "Due Estimates vs Confirmed Paid", subtitle = "Never combined into a single total") }
            item {
                ElevatedLedgerCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        SeparatedAmountRow(
                            title = "Estimated Upcoming Dues",
                            subtitle = "Scheduled, NOT confirmed paid",
                            amount = Formatters.formatInrOrDash(summary.upcomingDueAmountEstimate),
                            pillLabel = "Unconfirmed Estimate",
                            pillBg = if (dark) AmberContainerDark else AmberContainerLight,
                            pillFg = if (dark) BurnishedGoldDark else AmberWarning,
                        )
                        SeparatedAmountRow(
                            title = "Estimated Overdue Unpaid",
                            subtitle = "Past due date, no logged receipt",
                            amount = Formatters.formatInrOrDash(summary.overdueUnpaidAmountEstimate),
                            pillLabel = "Unpaid Estimate",
                            pillBg = MaterialTheme.colorScheme.errorContainer,
                            pillFg = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        SeparatedAmountRow(
                            title = "Confirmed Paid Premiums",
                            subtitle = "${summary.confirmedPaymentsCount} receipt-backed entry/entries",
                            amount = Formatters.formatInrOrDash(summary.confirmedPaidAmount),
                            pillLabel = "Receipt Verified",
                            pillBg = if (dark) EmeraldContainerDark else EmeraldContainerLight,
                            pillFg = if (dark) Color(0xFF8CE6DB) else EmeraldVerified,
                        )
                    }
                }
            }

            item { SectionHeader(title = "Export Report") }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            val pdfFile = ReportExporter.generatePdfReportFile(context, summary)
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "application/pdf"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_SUBJECT, "AgentPro Report - $periodLabel")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(share, "Share PDF Report"))
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("export_pdf_button"),
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export PDF Report")
                    }
                    OutlinedButton(
                        onClick = {
                            val csv = ReportExporter.buildCsv(summary, policies, payments.filter { it.paidDate.startsWith(periodPrefix) })
                            val dir = File(context.cacheDir, "captures").apply { mkdirs() }
                            val csvFile = File(dir, "AgentPro_Report_${periodLabel.replace(" ", "_")}.csv")
                            csvFile.writeText(csv)
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", csvFile)
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_SUBJECT, "AgentPro CSV Report - $periodLabel")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(share, "Share CSV Report"))
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("export_csv_button"),
                    ) {
                        Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export CSV / Excel File")
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    ElevatedLedgerCard(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = value,
                style = MonoDataStyle.copy(
                    fontSize = MaterialTheme.typography.headlineSmall.fontSize,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SeparatedAmountRow(
    title: String,
    subtitle: String,
    amount: String,
    pillLabel: String,
    pillBg: Color,
    pillFg: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            StatusPill(label = pillLabel, containerColor = pillBg, contentColor = pillFg)
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = amount,
            style = MonoDataStyle.copy(
                fontSize = MaterialTheme.typography.titleMedium.fontSize,
                fontWeight = FontWeight.Bold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

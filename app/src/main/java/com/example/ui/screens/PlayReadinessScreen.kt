package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.InfoBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill

private data class ReadinessItem(
    val title: String,
    val detail: String,
    val status: String,
)

private data class PackModal(
    val title: String,
    val subject: String,
    val body: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayReadinessScreen(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val supportEmail = stringResource(R.string.support_email)
    var activeModal by remember { mutableStateOf<PackModal?>(null) }

    val checklist = listOf(
        ReadinessItem("Target API & Packaging", "targetSdk = 37, compileSdk = 37, adaptive icon & local fonts bundled. Export release AAB with Play App Signing.", "Ready"),
        ReadinessItem("Independent Publisher Identity", "No official LIC ownership, endorsement, or restricted logos claimed anywhere in app or listing.", "Verified"),
        ReadinessItem("Minimal Permissions", "Only INTERNET, ACCESS_NETWORK_STATE, optional CAMERA, and optional POST_NOTIFICATIONS. Zero SMS, Contacts, Call-Log, or broad storage permissions.", "Compliant"),
        ReadinessItem("Privacy Policy HTML Generated", "Complete HTML policy saved to docs/privacy-policy.html. Host it via GitHub Pages / Netlify to get your live HTTPS URL for Play Console.", "Upload URL"),
        ReadinessItem("Data Safety Answers Prepared", "All 12 accurate Firebase Auth, Firestore, App Check, ML Kit OCR & Gemini AI disclosures are ready in docs/play-console-declarations.md.", "Paste Ready"),
        ReadinessItem("Content Rating Answers Prepared", "IARC questionnaire answers prepared (Productivity category, no ads/violence/gambling, target 18+ advisors).", "Paste Ready"),
        ReadinessItem("Account & Data Deletion", "In-app Delete All Account Data wipes Phases 1–3 collections and local vault scans, plus email fallback.", "Ready"),
        ReadinessItem("AI Safety & App Check", "Firebase AI Logic uses App Check (debug token in dev, reCAPTCHA Enterprise in release). Grounded prompts never fabricate records.", "Ready"),
    )

    val privacyPolicyText = remember(supportEmail) {
        """
        PRIVACY POLICY — AGENTPRO CRM
        Package: com.aistudio.agentprocrm.kvnxtr
        Effective / Last Updated: December 25, 2026
        Contact: $supportEmail

        INDEPENDENT DISCLAIMER:
        AgentPro CRM is an independent productivity app for insurance advisors in India. It is NOT affiliated with, endorsed by, or owned by LIC of India or any government agency.

        1. DATA COLLECTED
        • Google Sign-In identity (UID, name, email) for authentication & per-agent isolation.
        • Agent-entered CRM records: clients, policies, leads, tasks, reminders, family groups, templates, message logs, payments, commission configs & entries, and servicing notes (medical notes masked by default & redacted before AI calls).
        • Document metadata (file name, MIME type, SHA-256 hash, OCR status). Original images/PDFs stay strictly on-device in app-private storage (allowBackup=false).
        • AI action audit logs & Firebase App Check security tokens.

        2. PERMISSIONS
        • INTERNET & ACCESS_NETWORK_STATE (sync, auth, App Check, optional AI)
        • CAMERA (optional document scanning)
        • POST_NOTIFICATIONS (optional local due-date alerts)
        • ZERO SMS, Contacts, Call-Log, Location, or broad storage permissions.

        3. OCR & OPTIONAL AI
        • OCR runs locally via Google ML Kit (images never leave the phone).
        • Optional Gemini AI via Firebase AI Logic (protected by App Check) receives minimized text snapshots only when tapped. Not sold or used for model training. AI outputs require human review.

        4. SECURITY, SHARING & DELETION
        • Encrypted in transit (HTTPS/TLS). Strict Firestore per-UID isolation. No ads, no data selling.
        • In-app export: Settings & Privacy -> Export My Records (JSON).
        • In-app deletion: Settings & Privacy -> Delete All Account Data.
        • Email deletion fallback: $supportEmail (processed within 30 days).

        5. TARGET AUDIENCE
        Built for adult insurance advisors (18+). Not directed to children.
        """.trimIndent()
    }

    val dataSafetyText = remember(supportEmail) {
        """
        GOOGLE PLAY DATA SAFETY FORM ANSWERS
        Package: com.aistudio.agentprocrm.kvnxtr

        • Collects or shares required data? YES
        • Encrypted in transit (TLS/HTTPS)? YES
        • Account/data deletion provided? YES (In-app + $supportEmail)
        • Third-party ads or data selling? NO

        COLLECTED (Shared = NO for all):
        1. Personal info -> Name (Required; App functionality, Account mgmt)
        2. Personal info -> Email address (Required; App functionality, Account mgmt)
        3. Personal info -> User IDs / Firebase UID (Required; App functionality, Account mgmt, Security)
        4. Personal info -> Phone number (Optional; App functionality)
        5. Personal info -> Address (Optional; App functionality)
        6. Personal info -> Other info (Optional: DOB, nominee, advisor code, consent flags)
        7. Financial info -> Other financial info (Optional: policy sums/premiums, manual payment & commission logs; no bank/cards)
        8. Health info -> Health info (Optional: agent-entered medical exam follow-up notes; masked & redacted before AI)
        9. Messages -> Other in-app messages (Optional: message templates/logs & AI Q&A history)
        10. Files and docs -> Files and docs (Optional: OCR metadata & optional extracted text analysis)
        11. App info -> Diagnostics (Required via App Check/reCAPTCHA; Security & fraud prevention)
        12. Device or other IDs (Required via Auth/App Check; Security & account mgmt)

        NOT COLLECTED:
        Location, Contacts, SMS/MMS, Call Logs, Audio, Calendar, Web browsing, Installed apps, Payment cards, Ad IDs.
        """.trimIndent()
    }

    val contentRatingText = remember(supportEmail) {
        """
        IARC CONTENT RATING & APP CONTENT ANSWERS

        • Category: Utility, Productivity, Communication, or Other
        • Contact email: $supportEmail
        • Violence, Sexuality, Profanity, Drugs, Gambling: NO to all
        • User-to-user public chat / Location sharing: NO
        • In-app digital purchases: NO
        • Ads: NO
        • Target audience: 18 and over (adult insurance advisors)
        • Government app: NO (independent, not LIC official)
        • Financial features: Does NOT provide financial features (record-keeping CRM only)
        • Health apps: NO (advisor appointment notes only)
        • Expected Rating: Everyone / Rated for 3+

        APP ACCESS FOR REVIEWERS:
        Google Sign-In required via Credential Manager. Any Google account creates a clean isolated workspace to test clients, policies, leads, tasks, scans, and optional AI summaries.
        """.trimIndent()
    }

    val storeListingText = remember(supportEmail) {
        """
        App Title (<=30 chars): AgentPro CRM
        Short Description: Independent CRM, reminders & AI daily planner for insurance advisors.

        Full Description:
        AgentPro CRM is an independent productivity and policy-management app built for insurance advisors in India. It helps you organize client profiles, linked policies, family groups, follow-up leads, recurring daily tasks, document scans with on-device OCR review, and business reports — all isolated securely to your signed-in Google account.

        Key Features:
        • Client & Policy CRM with unverified-field flags and family group mapping
        • Lead pipeline with interaction logs and duplicate-checked one-tap conversion
        • Daily task planner with categories, recurrence, and local AlarmManager alerts
        • Compliant WhatsApp & SMS template workflow with opt-in/opt-out consent gates
        • Servicing trackers for revivals, maturities, claims, medical exams & loan enquiries
        • Reports & commission ledger separating estimates from confirmed actual receipts
        • AI Daily Assistant & Document Intelligence powered by Firebase AI Logic (grounded strictly in your authorized records)

        Disclaimer: AgentPro CRM is an independent advisor tool and is NOT affiliated with, endorsed by, or sponsored by Life Insurance Corporation of India (LIC) or any government agency.

        Support Contact: $supportEmail
        """.trimIndent()
    }

    activeModal?.let { modal ->
        AlertDialog(
            onDismissRequest = { activeModal = null },
            title = { Text(modal.title) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(modal.body, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, modal.subject)
                            putExtra(Intent.EXTRA_TEXT, modal.body)
                        }
                        context.startActivity(Intent.createChooser(send, "Share ${modal.title}"))
                    },
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share")
                }
            },
            dismissButton = {
                TextButton(onClick = { activeModal = null }, modifier = Modifier.height(48.dp)) {
                    Text("Close")
                }
            },
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Play Store Readiness") },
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
            contentPadding = PaddingValues(top = 8.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                InfoBanner(
                    text = "Ready-to-paste declarations are prepared below and exported in docs/privacy-policy.html and docs/play-console-declarations.md. Upload the HTML to GitHub Pages (or Netlify) and paste these answers into Google Play Console.",
                )
            }
            item { SectionHeader(title = "Ready-Made Declaration Packs") }
            item {
                ElevatedLedgerCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                activeModal = PackModal(
                                    title = "Privacy Policy",
                                    subject = "AgentPro CRM - Privacy Policy",
                                    body = privacyPolicyText,
                                )
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("view_privacy_policy_button"),
                        ) {
                            Icon(Icons.Outlined.Policy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("View & Share Privacy Policy")
                        }
                        OutlinedButton(
                            onClick = {
                                activeModal = PackModal(
                                    title = "Data Safety Answers",
                                    subject = "AgentPro CRM - Play Console Data Safety Form",
                                    body = dataSafetyText,
                                )
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("view_data_safety_button"),
                        ) {
                            Icon(Icons.Outlined.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("View & Share Data Safety Answers")
                        }
                        OutlinedButton(
                            onClick = {
                                activeModal = PackModal(
                                    title = "Content Rating & App Content",
                                    subject = "AgentPro CRM - IARC Content Rating Answers",
                                    body = contentRatingText,
                                )
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("view_content_rating_button"),
                        ) {
                            Icon(Icons.Outlined.StarOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("View & Share Content Rating Answers")
                        }
                        OutlinedButton(
                            onClick = {
                                val combined = listOf(privacyPolicyText, dataSafetyText, contentRatingText, storeListingText)
                                    .joinToString("\n\n==============================\n\n")
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "AgentPro CRM - Complete Play Submission Pack")
                                    putExtra(Intent.EXTRA_TEXT, combined)
                                }
                                context.startActivity(Intent.createChooser(send, "Share Full Submission Pack"))
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("share_full_pack_button"),
                        ) {
                            Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Share Complete Submission Pack")
                        }
                    }
                }
            }
            item { SectionHeader(title = "Pre-Submission Checklist") }
            items(checklist) { item ->
                val needsAction = item.status == "Upload URL" || item.status == "Paste Ready"
                ElevatedLedgerCard {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            if (needsAction) Icons.Outlined.VerifiedUser else Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = if (needsAction) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                                StatusPill(
                                    label = item.status,
                                    containerColor = if (needsAction) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = if (needsAction) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                            Text(item.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            item { SectionHeader(title = "Store Listing Pack") }
            item {
                ElevatedLedgerCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(storeListingText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            "Support: $supportEmail",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Button(
                            onClick = {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "AgentPro CRM - Play Store Listing Pack")
                                    putExtra(Intent.EXTRA_TEXT, storeListingText)
                                }
                                context.startActivity(Intent.createChooser(send, "Share Store Listing Pack"))
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("share_store_listing_button"),
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Share Store Listing Pack")
                        }
                    }
                }
            }
        }
    }
}

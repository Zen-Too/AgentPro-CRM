package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.model.AiTaskState
import com.example.data.model.Customer
import com.example.data.model.DocType
import com.example.data.model.DocumentIntelligenceResult
import com.example.data.model.PremiumFrequency
import com.example.data.model.ScannedDocument
import com.example.data.model.UiState
import com.example.data.util.Formatters
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.ErrorStateBanner
import com.example.ui.components.InfoBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoDataStyle
import com.example.viewmodel.ScanSessionState
import java.io.File

@Composable
fun ScanScreen(
    scanState: ScanSessionState,
    documentsState: UiState<List<ScannedDocument>>,
    isBusy: Boolean,
    createCameraFile: () -> File,
    onDocTypeChange: (DocType) -> Unit,
    onProcessUri: (Uri, String?, String?) -> Unit,
    onSelectExistingCustomer: (String?) -> Unit,
    onResetSession: () -> Unit,
    onConfirmAndSave: (
        docType: DocType,
        customerName: String,
        existingCustomerId: String?,
        policyNumber: String,
        planName: String,
        planNumber: String,
        sumAssured: String,
        premiumAmount: String,
        frequency: PremiumFrequency,
        commencementDate: String,
        nextDueDate: String,
        maturityDate: String,
        policyTermYears: String,
        premiumPayingTermYears: String,
        nomineeName: String,
        nomineeRelation: String,
        uncertainFields: List<String>,
        createReminders: Boolean,
    ) -> Unit,
    docIntelState: AiTaskState<DocumentIntelligenceResult> = AiTaskState.Idle,
    onRunDocIntelligence: (String) -> Unit = {},
    onDecisionLogged: (String, Boolean) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var cameraPermissionMessage by remember { mutableStateOf<String?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            onProcessUri(uri, "image/jpeg", "camera_scan_${System.currentTimeMillis()}.jpg")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraPermissionMessage = null
            val file = createCameraFile()
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } else {
            cameraPermissionMessage = "Camera permission denied. You can still select images or PDFs without any permission."
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onProcessUri(uri, context.contentResolver.getType(uri), queryDisplayName(context, uri))
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onProcessUri(uri, "application/pdf", queryDisplayName(context, uri))
        }
    }

    val documents = (documentsState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text("Document Scanner", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "On-device ML Kit OCR • Mandatory review before saving",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            InfoBanner(
                text = "Privacy: OCR runs entirely on this device with Google ML Kit. Original files stay inside app-private storage (never in the public gallery).",
                icon = Icons.Outlined.Lock,
            )
        }

        cameraPermissionMessage?.let { msg ->
            item { InfoBanner(text = msg, isWarning = true) }
        }

        if (scanState.vaultFile == null) {
            // Capture / Upload Mode
            item {
                ElevatedLedgerCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("1. Document Type", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(DocType.entries) { dt ->
                                FilterChip(
                                    selected = scanState.docType == dt,
                                    onClick = { onDocTypeChange(dt) },
                                    label = { Text(dt.label) },
                                )
                            }
                        }

                        Text("2. Capture or Import", style = MaterialTheme.typography.titleSmall)
                        Button(
                            onClick = {
                                val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                if (hasCam) {
                                    val file = createCameraFile()
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                    pendingCameraUri = uri
                                    takePictureLauncher.launch(uri)
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            enabled = !scanState.isProcessing,
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("scan_camera_button"),
                        ) {
                            Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Capture with Camera")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = !scanState.isProcessing,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("scan_photo_picker_button"),
                            ) {
                                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Image")
                            }
                            OutlinedButton(
                                onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                                enabled = !scanState.isProcessing,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("scan_pdf_picker_button"),
                            ) {
                                Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("PDF")
                            }
                        }

                        if (scanState.isProcessing) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("Extracting text on-device…", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            if (scanState.ocrFailedMessage != null) {
                item { ErrorStateBanner(scanState.ocrFailedMessage) }
            }

            // Recent Vault Documents
            item {
                SectionHeader(
                    title = "Private Document Vault (${documents.size})",
                    subtitle = "Saved inside app-private storage with SHA-256 integrity hash",
                )
            }
            if (documents.isEmpty()) {
                item {
                    ElevatedLedgerCard {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Outlined.DocumentScanner, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(Modifier.height(10.dp))
                            Text("No scanned documents yet", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Use test documents during development. Do not store real customer documents without proper authorization.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(documents, key = { it.id }) { doc ->
                    ElevatedLedgerCard {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(doc.fileName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${doc.docTypeEnum.label} • ${doc.ocrStatusEnum.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (doc.sha256Checksum.isNotBlank()) {
                                    Text(
                                        "SHA-256: ${doc.sha256Checksum.take(16)}…",
                                        style = MonoDataStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            StatusPill(
                                label = if (doc.ocrStatusEnum.name == "VERIFIED_BY_AGENT") "Verified" else "Review",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        } else {
            // Mandatory OCR Review & Human Verification Step
            item {
                OcrReviewForm(
                    scanState = scanState,
                    isBusy = isBusy,
                    docIntelState = docIntelState,
                    onDocTypeChange = onDocTypeChange,
                    onRunDocIntelligence = onRunDocIntelligence,
                    onDecisionLogged = onDecisionLogged,
                    onSelectExistingCustomer = onSelectExistingCustomer,
                    onResetSession = onResetSession,
                    onConfirmAndSave = onConfirmAndSave,
                )
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun OcrReviewForm(
    scanState: ScanSessionState,
    isBusy: Boolean,
    docIntelState: AiTaskState<DocumentIntelligenceResult>,
    onDocTypeChange: (DocType) -> Unit,
    onRunDocIntelligence: (String) -> Unit,
    onDecisionLogged: (String, Boolean) -> Unit,
    onSelectExistingCustomer: (String?) -> Unit,
    onResetSession: () -> Unit,
    onConfirmAndSave: (
        DocType, String, String?, String, String, String, String, String,
        PremiumFrequency, String, String, String, String, String, String, String, List<String>, Boolean
    ) -> Unit,
) {
    val draft = scanState.draft ?: return
    val file = scanState.vaultFile ?: return

    var customerName by remember(draft) { mutableStateOf(draft.customerName) }
    var policyNumber by remember(draft) { mutableStateOf(draft.policyNumber) }
    var planName by remember(draft) { mutableStateOf(draft.planName) }
    var planNumber by remember(draft) { mutableStateOf(draft.planNumber) }
    var sumAssured by remember(draft) { mutableStateOf(draft.sumAssured) }
    var premiumAmount by remember(draft) { mutableStateOf(draft.premiumAmount) }
    var frequency by remember(draft) { mutableStateOf(draft.frequency) }
    var commencementDate by remember(draft) { mutableStateOf(draft.commencementDate) }
    var nextDueDate by remember(draft) { mutableStateOf(draft.nextDueDate) }
    var maturityDate by remember(draft) { mutableStateOf(draft.maturityDate) }
    var policyTerm by remember(draft) { mutableStateOf(draft.policyTermYears) }
    var ppt by remember(draft) { mutableStateOf(draft.premiumPayingTermYears) }
    var nomineeName by remember(draft) { mutableStateOf(draft.nomineeName) }
    var nomineeRelation by remember(draft) { mutableStateOf(draft.nomineeRelation) }
    var createReminders by remember { mutableStateOf(true) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val uncertain = draft.uncertainFields.toSet()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ElevatedLedgerCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Review Extracted Data", style = MaterialTheme.typography.titleMedium)
                        Text(file.fileName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    TextButton(onClick = onResetSession) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Retake")
                    }
                }

                if (scanState.ocrFailedMessage != null) {
                    ErrorStateBanner(scanState.ocrFailedMessage)
                }

                if (uncertain.isNotEmpty()) {
                    InfoBanner(
                        text = "${uncertain.size} field(s) marked uncertain/missing by OCR. Please check against the original document before confirming.",
                        isWarning = true,
                        icon = Icons.Outlined.WarningAmber,
                    )
                }
            }
        }

        // Optional AI Document Intelligence (Gemini via Firebase AI Logic)
        ElevatedLedgerCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("AI Document Intelligence (Optional)", style = MaterialTheme.typography.titleSmall)
                    }
                    StatusPill(
                        label = "Beta",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Text(
                    "Sends extracted OCR text only (never the image file) to Gemini via Firebase AI Logic to suggest document type, matches, and conflicts. Not proof of payment or official status.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                when (docIntelState) {
                    is AiTaskState.Idle -> {
                        OutlinedButton(
                            onClick = { onRunDocIntelligence(draft.rawTextPreview) },
                            enabled = draft.rawTextPreview.isNotBlank() && !isBusy,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("run_ai_doc_intel_button"),
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (draft.rawTextPreview.isBlank()) "No OCR text available" else "Analyze Type & Check Conflicts")
                        }
                    }
                    is AiTaskState.Loading, is AiTaskState.Streaming -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Checking classification & duplicate conflicts…", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    is AiTaskState.Error -> {
                        ErrorStateBanner(docIntelState.message)
                        OutlinedButton(
                            onClick = { onRunDocIntelligence(draft.rawTextPreview) },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Text("Retry AI Analysis")
                        }
                    }
                    is AiTaskState.Success -> {
                        val res = docIntelState.data
                        Text(
                            "Suggested Type: ${res.suggestedDocType.ifBlank { "Unknown" }}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                        if (res.confidenceNote.isNotBlank()) {
                            Text(res.confidenceNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (res.suggestedCustomerMatch.isNotBlank()) {
                            Text("Client Match Hint: ${res.suggestedCustomerMatch}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (res.suggestedPolicyMatch.isNotBlank()) {
                            Text("Policy Match Hint: ${res.suggestedPolicyMatch}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (res.detectedConflicts.isNotEmpty()) {
                            InfoBanner(
                                text = "Possible conflicts: " + res.detectedConflicts.joinToString(" • "),
                                isWarning = true,
                                icon = Icons.Outlined.WarningAmber,
                            )
                        }
                        if (res.reviewWarning.isNotBlank()) {
                            InfoBanner(text = res.reviewWarning)
                        }
                        val matchedDocType = DocType.entries.firstOrNull { dt ->
                            dt.name.equals(res.suggestedDocType.trim(), ignoreCase = true) ||
                                dt.label.equals(res.suggestedDocType.trim(), ignoreCase = true) ||
                                res.suggestedDocType.contains(dt.label.substringBefore(" "), ignoreCase = true)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (matchedDocType != null && matchedDocType != scanState.docType) {
                                Button(
                                    onClick = {
                                        onDocTypeChange(matchedDocType)
                                        onDecisionLogged("Applied AI doc type ${matchedDocType.label}", true)
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("apply_ai_doc_type_button"),
                                ) {
                                    Text("Use ${matchedDocType.label}")
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    onDecisionLogged("Reviewed & dismissed AI doc suggestion (${res.suggestedDocType})", false)
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Text("Log Dismiss")
                            }
                        }
                        Text(
                            "Model: ${res.modelUsed} • Human review mandatory before saving.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Duplicate / Existing Client Confirmation Guard
        if (scanState.matchedCustomerSuggestions.isNotEmpty()) {
            ElevatedLedgerCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Possible Existing Client Match", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Agent confirmation required — records are never merged automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = scanState.selectedCustomerId == null,
                            onClick = { onSelectExistingCustomer(null) },
                            label = { Text("Create New Client") },
                        )
                    }
                    scanState.matchedCustomerSuggestions.forEach { suggestion: Customer ->
                        FilterChip(
                            selected = scanState.selectedCustomerId == suggestion.id,
                            onClick = {
                                onSelectExistingCustomer(suggestion.id)
                                customerName = suggestion.fullName
                            },
                            label = { Text("Link: ${suggestion.fullName} ${if (suggestion.mobile.isNotBlank()) "(${suggestion.mobile})" else ""}") },
                        )
                    }
                }
            }
        }

        validationError?.let { ErrorStateBanner(it) }

        ElevatedLedgerCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Editable Verification Fields", style = MaterialTheme.typography.titleSmall)
                ReviewField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = "Life Assured / Client Name",
                    isUncertain = "customerName" in uncertain && customerName.isBlank(),
                )
                ReviewField(
                    value = policyNumber,
                    onValueChange = { policyNumber = it },
                    label = "Policy Number",
                    isUncertain = "policyNumber" in uncertain && policyNumber.length < 6,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.weight(1.6f)) {
                        ReviewField(
                            value = planName,
                            onValueChange = { planName = it },
                            label = "Plan Name",
                            isUncertain = "planName" in uncertain && planName.isBlank(),
                        )
                    }
                    Box(modifier = Modifier.weight(0.9f)) {
                        ReviewField(
                            value = planNumber,
                            onValueChange = { planNumber = it },
                            label = "Plan #",
                            isUncertain = false,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        ReviewField(
                            value = sumAssured,
                            onValueChange = { sumAssured = it.filter(Char::isDigit) },
                            label = "Sum Assured (₹)",
                            isUncertain = "sumAssured" in uncertain && sumAssured.isBlank(),
                            keyboardType = KeyboardType.Number,
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        ReviewField(
                            value = premiumAmount,
                            onValueChange = { premiumAmount = it.filter(Char::isDigit) },
                            label = "Premium (₹)",
                            isUncertain = "premiumAmount" in uncertain && premiumAmount.isBlank(),
                            keyboardType = KeyboardType.Number,
                        )
                    }
                }

                Text(
                    "Frequency${if (frequency == PremiumFrequency.UNKNOWN) " (Verify)" else ""}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (frequency == PremiumFrequency.UNKNOWN) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PremiumFrequency.entries) { f ->
                        FilterChip(selected = frequency == f, onClick = { frequency = f }, label = { Text(f.label) })
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        ReviewField(
                            value = commencementDate,
                            onValueChange = { commencementDate = it },
                            label = "Start (YYYY-MM-DD)",
                            isUncertain = "commencementDate" in uncertain && commencementDate.isBlank(),
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        ReviewField(
                            value = nextDueDate,
                            onValueChange = { nextDueDate = it },
                            label = "Next Due (YYYY-MM-DD)",
                            isUncertain = "nextDueDate" in uncertain && nextDueDate.isBlank(),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        ReviewField(
                            value = policyTerm,
                            onValueChange = { policyTerm = it.filter(Char::isDigit) },
                            label = "Term (yrs)",
                            isUncertain = "policyTermYears" in uncertain && policyTerm.isBlank(),
                            keyboardType = KeyboardType.Number,
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        ReviewField(
                            value = ppt,
                            onValueChange = { ppt = it.filter(Char::isDigit) },
                            label = "PPT (yrs)",
                            isUncertain = "premiumPayingTermYears" in uncertain && ppt.isBlank(),
                            keyboardType = KeyboardType.Number,
                        )
                    }
                }
                ReviewField(
                    value = maturityDate,
                    onValueChange = { maturityDate = it },
                    label = "Maturity Date (YYYY-MM-DD)",
                    isUncertain = "maturityDate" in uncertain && maturityDate.isBlank(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.weight(1.3f)) {
                        ReviewField(
                            value = nomineeName,
                            onValueChange = { nomineeName = it },
                            label = "Nominee Name",
                            isUncertain = "nomineeName" in uncertain && nomineeName.isBlank(),
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        ReviewField(
                            value = nomineeRelation,
                            onValueChange = { nomineeRelation = it },
                            label = "Relation",
                            isUncertain = false,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Auto-create due reminders", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = createReminders, onCheckedChange = { createReminders = it })
                }

                if (draft.rawTextPreview.isNotBlank()) {
                    Text("Raw OCR Preview", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = draft.rawTextPreview.take(400),
                        style = MonoDataStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Button(
            onClick = {
                when {
                    customerName.isBlank() && scanState.selectedCustomerId == null ->
                        validationError = "Enter client name or link an existing client."
                    commencementDate.isNotBlank() && !Formatters.isValidIsoDate(commencementDate.trim()) ->
                        validationError = "Commencement date must be YYYY-MM-DD."
                    nextDueDate.isNotBlank() && !Formatters.isValidIsoDate(nextDueDate.trim()) ->
                        validationError = "Next due date must be YYYY-MM-DD."
                    maturityDate.isNotBlank() && !Formatters.isValidIsoDate(maturityDate.trim()) ->
                        validationError = "Maturity date must be YYYY-MM-DD."
                    else -> {
                        val remainingUncertain = buildList {
                            if (policyNumber.isBlank()) add("policyNumber")
                            if (sumAssured.isBlank()) add("sumAssured")
                            if (premiumAmount.isBlank()) add("premiumAmount")
                            if (frequency == PremiumFrequency.UNKNOWN) add("frequency")
                            if (nextDueDate.isBlank()) add("nextDueDate")
                        }
                        onConfirmAndSave(
                            scanState.docType,
                            customerName.trim(),
                            scanState.selectedCustomerId,
                            policyNumber.trim(),
                            planName.trim(),
                            planNumber.trim(),
                            sumAssured.trim(),
                            premiumAmount.trim(),
                            frequency,
                            commencementDate.trim(),
                            nextDueDate.trim(),
                            maturityDate.trim(),
                            policyTerm.trim(),
                            ppt.trim(),
                            nomineeName.trim(),
                            nomineeRelation.trim(),
                            remainingUncertain,
                            createReminders,
                        )
                    }
                }
            },
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("confirm_ocr_save_button"),
        ) {
            if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Confirm & Save Verified Record", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
            }
        }
    }
}

@Composable
private fun ReviewField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isUncertain: Boolean,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(if (isUncertain) "$label • Verify" else label) },
        isError = isUncertain,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? {
    return try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    } catch (_: Exception) {
        null
    }
}

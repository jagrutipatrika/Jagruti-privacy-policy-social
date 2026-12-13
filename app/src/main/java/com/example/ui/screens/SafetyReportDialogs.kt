package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Copyright
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ReportContentType
import com.example.data.model.ReportDialogRequest
import com.example.data.model.ReportReason

@Composable
fun SafetyReportDialog(
    request: ReportDialogRequest,
    isBusy: Boolean = false,
    errorMessage: String? = null,
    onClearError: () -> Unit = {},
    onDismiss: () -> Unit,
    onSubmit: (ReportReason, String) -> Unit,
    onOpenCopyrightForm: (ReportDialogRequest) -> Unit = {}
) {
    var selectedReason by remember(request.contentId, request.contentType) {
        mutableStateOf(ReportReason.HARASSMENT)
    }
    var description by remember(request.contentId, request.contentType) {
        mutableStateOf("")
    }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Default.Flag,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(
                text = "Report ${request.contentType.displayLabel}",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
            ) {
                item(key = "target_summary") {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(10.dp)
                        ) {
                            val handleLabel = request.reportedUserHandle.trim()
                                .takeIf { it.isNotBlank() }
                                ?.let { " (@$it)" }
                                ?: ""
                            Text(
                                text = "${request.reportedUserName}$handleLabel",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (request.contentPreview.isNotBlank()) {
                                Text(
                                    text = request.contentPreview,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    item(key = "report_error") {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("safety_report_error_banner")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }

                item(key = "reason_prompt") {
                    Text(
                        text = "Select a reason for editorial safety review:",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                items(ReportReason.entries, key = { it.name }) { reason ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable(enabled = !isBusy) {
                                selectedReason = reason
                                onClearError()
                            }
                            .testTag("safety_reason_${reason.name.lowercase()}")
                    ) {
                        RadioButton(
                            selected = selectedReason == reason,
                            onClick = {
                                selectedReason = reason
                                onClearError()
                            },
                            enabled = !isBusy
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = reason.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (selectedReason == ReportReason.PLAGIARISM_COPYRIGHT) {
                    item(key = "copyright_shortcut") {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(10.dp)
                            ) {
                                Text(
                                    text = "Formal Copyright / Plagiarism Complaint",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "If you are the original author or rights holder requesting takedown review, you can submit a detailed Copyright Complaint with a good-faith declaration.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                OutlinedButton(
                                    onClick = { onOpenCopyrightForm(request) },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("open_copyright_from_report_button")
                                ) {
                                    Icon(Icons.Default.Copyright, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open Copyright Complaint Form")
                                }
                            }
                        }
                    }
                }

                item(key = "description_field") {
                    OutlinedTextField(
                        value = description,
                        onValueChange = {
                            description = it.take(1000)
                            onClearError()
                        },
                        enabled = !isBusy,
                        label = { Text("Written explanation (optional)") },
                        placeholder = { Text("Add specific context, quotes, or details to help moderators...") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("safety_report_description_input")
                    )
                }

                item(key = "confidentiality_notice") {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Confidential Review: Your report goes directly to Jagruti Patrika moderators without contacting or alerting the reported person. Your account ID is logged solely for moderator review and duplicate-abuse prevention and is never disclosed to the reported user.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedReason, description) },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("submit_safety_report_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text("Submit Report")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun SafetyReportConfirmationDialog(
    reportId: String,
    contentType: ReportContentType,
    onDismiss: () -> Unit,
    onViewSafetyCenter: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Report Received") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Thank you for helping keep Jagruti Patrika safe and respectful.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Text(
                            text = "Report ID: $reportId",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Category: ${contentType.displayLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = "Your report was saved for editorial moderation without contacting the reported person. Your identity is never shown to the reported user.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("safety_report_confirm_close_button")
            ) {
                Text("Done")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    onViewSafetyCenter()
                },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("View My Reports")
            }
        }
    )
}

@Composable
fun CopyrightComplaintDialog(
    initialTargetId: String = "",
    initialTargetTitle: String = "",
    initialReportedUserId: String = "",
    initialReportedAuthorName: String = "",
    defaultName: String = "",
    defaultEmail: String = "",
    isBusy: Boolean = false,
    errorMessage: String? = null,
    onDismiss: () -> Unit,
    onSubmit: (
        complainantName: String,
        contactEmail: String,
        originalWorkDescription: String,
        infringingTargetId: String,
        infringingTargetUrlOrTitle: String,
        infringementExplanation: String,
        evidenceReference: String,
        reportedUserId: String,
        reportedAuthorName: String,
        goodFaithDeclared: Boolean
    ) -> Unit
) {
    var complainantName by remember(defaultName) { mutableStateOf(defaultName) }
    var contactEmail by remember(defaultEmail) { mutableStateOf(defaultEmail) }
    var originalWorkDescription by remember { mutableStateOf("") }
    var infringingTargetUrlOrTitle by remember(initialTargetTitle) { mutableStateOf(initialTargetTitle) }
    var infringingTargetId by remember(initialTargetId) { mutableStateOf(initialTargetId) }
    var infringementExplanation by remember { mutableStateOf("") }
    var evidenceReference by remember { mutableStateOf("") }
    var goodFaithDeclared by remember { mutableStateOf(false) }

    val canSubmitLocally = !isBusy &&
        complainantName.trim().length >= 2 &&
        contactEmail.trim().contains("@") &&
        originalWorkDescription.trim().length >= 10 &&
        infringingTargetUrlOrTitle.trim().length >= 2 &&
        infringementExplanation.trim().length >= 10 &&
        goodFaithDeclared

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Default.Gavel,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Copyright & Plagiarism Complaint") },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
            ) {
                item(key = "intro") {
                    Text(
                        text = "Submit a formal claim if an uploaded work infringes your original literary copyright or commits plagiarism. Complainant contact details are kept confidential for Editorial Admin review only.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!errorMessage.isNullOrBlank()) {
                    item(key = "copyright_error") {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }

                item(key = "name_field") {
                    OutlinedTextField(
                        value = complainantName,
                        onValueChange = { complainantName = it.take(100) },
                        enabled = !isBusy,
                        label = { Text("Your Full Name / Rights Holder *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("copyright_name_input")
                    )
                }

                item(key = "email_field") {
                    OutlinedTextField(
                        value = contactEmail,
                        onValueChange = { contactEmail = it.take(160) },
                        enabled = !isBusy,
                        label = { Text("Contact Email *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("copyright_email_input")
                    )
                }

                item(key = "target_title_field") {
                    OutlinedTextField(
                        value = infringingTargetUrlOrTitle,
                        onValueChange = { infringingTargetUrlOrTitle = it.take(300) },
                        enabled = !isBusy,
                        label = { Text("Infringing Work Title / URL / Profile *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("copyright_target_input")
                    )
                }

                if (initialTargetId.isBlank()) {
                    item(key = "target_id_field") {
                        OutlinedTextField(
                            value = infringingTargetId,
                            onValueChange = { infringingTargetId = it.take(128) },
                            enabled = !isBusy,
                            label = { Text("Post or Author ID (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                item(key = "original_work_field") {
                    OutlinedTextField(
                        value = originalWorkDescription,
                        onValueChange = { originalWorkDescription = it.take(2000) },
                        enabled = !isBusy,
                        label = { Text("Description of Original Work * (min 10 chars)") },
                        placeholder = { Text("Title, publication history, date written, or where your original appears...") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("copyright_original_work_input")
                    )
                }

                item(key = "explanation_field") {
                    OutlinedTextField(
                        value = infringementExplanation,
                        onValueChange = { infringementExplanation = it.take(2000) },
                        enabled = !isBusy,
                        label = { Text("Infringement / Plagiarism Details * (min 10 chars)") },
                        placeholder = { Text("Explain which stanzas, passages, or parts were copied without authorization...") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("copyright_explanation_input")
                    )
                }

                item(key = "evidence_field") {
                    OutlinedTextField(
                        value = evidenceReference,
                        onValueChange = { evidenceReference = it.take(500) },
                        enabled = !isBusy,
                        label = { Text("Supporting Evidence Link or Citation (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item(key = "good_faith_checkbox") {
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable(enabled = !isBusy) { goodFaithDeclared = !goodFaithDeclared }
                            .testTag("copyright_good_faith_checkbox")
                    ) {
                        Checkbox(
                            checked = goodFaithDeclared,
                            onCheckedChange = { goodFaithDeclared = it },
                            enabled = !isBusy
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Good-Faith Declaration: I declare in good faith that the identified material is not authorized by the copyright owner or the law, and that the information in this complaint is accurate.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        complainantName,
                        contactEmail,
                        originalWorkDescription,
                        infringingTargetId,
                        infringingTargetUrlOrTitle,
                        infringementExplanation,
                        evidenceReference,
                        initialReportedUserId,
                        initialReportedAuthorName,
                        goodFaithDeclared
                    )
                },
                enabled = canSubmitLocally,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("submit_copyright_complaint_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text("Submit Claim")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

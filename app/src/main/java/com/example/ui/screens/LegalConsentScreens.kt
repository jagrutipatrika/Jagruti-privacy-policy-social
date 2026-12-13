package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ConsentRequirement
import com.example.data.model.ConsentStatus
import com.example.data.model.LegalDocType
import com.example.data.model.LegalDocument
import com.example.data.model.LegalDocumentsCatalog
import com.example.data.model.ResolvedLegalDocuments
import com.example.ui.theme.OdiaDisplayFontFamily
import com.example.ui.theme.OdiaFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun openLegalContactEmail(
    context: Context,
    subject: String = "Jagruti Patrika — Legal / Support Inquiry",
    body: String = "",
    onFeedbackMessage: (String) -> Unit = {}
) {
    val mailUri = Uri.parse(
        "mailto:${LegalDocumentsCatalog.CONTACT_EMAIL}" +
            "?subject=${Uri.encode(subject)}" +
            "&body=${Uri.encode(body)}"
    )
    val intent = Intent(Intent.ACTION_SENDTO, mailUri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val launched = runCatching {
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    if (!launched) {
        runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(
                ClipData.newPlainText("Jagruti Patrika Contact Email", LegalDocumentsCatalog.CONTACT_EMAIL)
            )
        }
        onFeedbackMessage("Copied ${LegalDocumentsCatalog.CONTACT_EMAIL} to clipboard.")
    }
}

fun openLegalWebsite(
    context: Context,
    onFeedbackMessage: (String) -> Unit = {}
) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(LegalDocumentsCatalog.WEBSITE_URL)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val launched = runCatching {
        context.startActivity(intent)
        true
    }.getOrDefault(false)
    if (!launched) {
        onFeedbackMessage("Website: ${LegalDocumentsCatalog.WEBSITE_URL}")
    }
}

fun formatConsentDate(seconds: Long?): String {
    if (seconds == null || seconds <= 0L) return "Recorded"
    return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(seconds * 1000L))
}

@Composable
fun ConsentGateLoadingScreen(
    isError: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(modifier = modifier.fillMaxSize()) { innerPadding ->
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp)
        ) {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(
                        text = "ଜାଗୃତି ପତ୍ରିକା • Jagruti Patrika",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = OdiaDisplayFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (isError) {
                        Text(
                            text = errorMessage ?: "Unable to verify agreement status right now.",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.error
                        )
                        Button(
                            onClick = onRetry,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("consent_gate_retry_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Retry")
                        }
                    } else {
                        CircularProgressIndicator(modifier = Modifier.size(32.dp))
                        Text(
                            text = "Checking agreements & account status...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("consent_gate_sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConsentScreen(
    legalDocuments: ResolvedLegalDocuments,
    requirement: ConsentRequirement,
    consentStatus: ConsentStatus?,
    userEmail: String?,
    linkedProviders: List<String>,
    isBusy: Boolean,
    onOpenDocument: (LegalDocType) -> Unit,
    onSubmitConsent: (termsAccepted: Boolean, guidelinesAccepted: Boolean, privacyAcknowledged: Boolean) -> Unit,
    onSignOut: () -> Unit,
    onFeedbackMessage: (String) -> Unit,
    snackbarHostState: SnackbarHostState? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    // Strict rule: required checkboxes MUST always start unchecked.
    var termsChecked by rememberSaveable(legalDocuments.terms.version, requirement.needsTerms) {
        mutableStateOf(false)
    }
    var guidelinesChecked by rememberSaveable(legalDocuments.guidelines.version, requirement.needsGuidelines) {
        mutableStateOf(false)
    }
    var privacyChecked by rememberSaveable(legalDocuments.privacy.version, requirement.needsPrivacy) {
        mutableStateOf(false)
    }

    val effectiveTermsAccepted = !requirement.needsTerms || termsChecked
    val effectiveGuidelinesAccepted = !requirement.needsGuidelines || guidelinesChecked
    val effectivePrivacyAcknowledged = !requirement.needsPrivacy || privacyChecked
    val canProceed = effectiveTermsAccepted && effectiveGuidelinesAccepted && effectivePrivacyAcknowledged && !isBusy

    Scaffold(
        snackbarHost = {
            if (snackbarHostState != null) {
                SnackbarHost(snackbarHostState)
            }
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 16.dp)
                    .testTag("mandatory_consent_screen")
            ) {
                // Header Masthead
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(18.dp)
                    ) {
                        Text(
                            text = "ଜାଗୃତି ପତ୍ରିକା • ଓଡ଼ିଆ ସାହିତ୍ୟ ସମାଜ",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = OdiaDisplayFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Welcome to Jagruti Patrika",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Please read and accept our legal documents before using the platform.",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = OdiaFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (!requirement.isFirstConsent) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Text(
                                text = "Updated Legal Document Review Required",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "One or more documents below have been updated with material changes. Previously accepted unchanged documents remain valid.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                // 1. Terms & Conditions
                LegalConsentDocCard(
                    docType = LegalDocType.TERMS,
                    document = legalDocuments.terms,
                    needsConsent = requirement.needsTerms,
                    checked = termsChecked,
                    alreadyAcceptedVersion = consentStatus?.termsVersion,
                    isFirstConsent = requirement.isFirstConsent,
                    onCheckedChange = { termsChecked = it },
                    onOpenDocument = { onOpenDocument(LegalDocType.TERMS) }
                )

                // 2. Community Guidelines
                LegalConsentDocCard(
                    docType = LegalDocType.GUIDELINES,
                    document = legalDocuments.guidelines,
                    needsConsent = requirement.needsGuidelines,
                    checked = guidelinesChecked,
                    alreadyAcceptedVersion = consentStatus?.guidelinesVersion,
                    isFirstConsent = requirement.isFirstConsent,
                    onCheckedChange = { guidelinesChecked = it },
                    onOpenDocument = { onOpenDocument(LegalDocType.GUIDELINES) }
                )

                // 3. Privacy Policy
                LegalConsentDocCard(
                    docType = LegalDocType.PRIVACY,
                    document = legalDocuments.privacy,
                    needsConsent = requirement.needsPrivacy,
                    checked = privacyChecked,
                    alreadyAcceptedVersion = consentStatus?.privacyVersion,
                    isFirstConsent = requirement.isFirstConsent,
                    onCheckedChange = { privacyChecked = it },
                    onOpenDocument = { onOpenDocument(LegalDocType.PRIVACY) }
                )

                // Primary Continue Action
                Button(
                    onClick = {
                        onSubmitConsent(
                            effectiveTermsAccepted,
                            effectiveGuidelinesAccepted,
                            effectivePrivacyAcknowledged
                        )
                    },
                    enabled = canProceed,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("consent_submit_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Saving Consent Record...")
                    } else {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (requirement.isFirstConsent) "Accept & Continue" else "Confirm Updated Agreements",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }

                // Account Security, Sign Out, and Legal Contact (accessible even before consenting)
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Account & Legal Contact",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        if (!userEmail.isNullOrBlank()) {
                            Text(
                                text = "Signed in as $userEmail",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (linkedProviders.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if ("google.com" in linkedProviders) {
                                    AssistChip(onClick = {}, enabled = false, label = { Text("Google Sign-In") })
                                }
                                if ("password" in linkedProviders) {
                                    AssistChip(onClick = {}, enabled = false, label = { Text("Email & Password") })
                                }
                            }
                        }
                        Text(
                            text = "Questions, privacy requests, copyright / takedown notices, or account deletion requests: ${LegalDocumentsCatalog.CONTACT_EMAIL}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = {
                                openLegalContactEmail(
                                    context = context,
                                    subject = "Jagruti Patrika — Account, Privacy or Legal Inquiry",
                                    body = "Account Email: ${userEmail ?: ""}\n\nPlease describe your request:",
                                    onFeedbackMessage = onFeedbackMessage
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("consent_contact_email_button")
                        ) {
                            Icon(Icons.Default.MailOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Email ${LegalDocumentsCatalog.CONTACT_EMAIL}")
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("consent_sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Sign Out")
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun LegalConsentDocCard(
    docType: LegalDocType,
    document: LegalDocument,
    needsConsent: Boolean,
    checked: Boolean,
    alreadyAcceptedVersion: String?,
    isFirstConsent: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onOpenDocument: () -> Unit
) {
    val icon = when (docType) {
        LegalDocType.TERMS -> Icons.Default.Gavel
        LegalDocType.PRIVACY -> Icons.Default.PrivacyTip
        LegalDocType.GUIDELINES -> Icons.Default.Description
    }
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(
            width = 1.dp,
            color = if (needsConsent && !checked) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = document.title.ifBlank { docType.title },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Version ${document.version} • Effective ${document.effectiveDate}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = onOpenDocument,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("legal_open_${docType.code}_button")
                ) {
                    Text("Read Full Document")
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                }
            }

            if (!isFirstConsent && needsConsent && document.summaryOfChanges.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "What changed: ${document.summaryOfChanges}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            if (needsConsent) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable(role = Role.Checkbox) { onCheckedChange(!checked) }
                        .padding(vertical = 2.dp)
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = onCheckedChange,
                        modifier = Modifier.testTag("consent_checkbox_${docType.code}")
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isFirstConsent) docType.checkboxLabel else docType.updatedCheckboxLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Already accepted (v${alreadyAcceptedVersion?.ifBlank { document.version } ?: document.version})",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
fun LegalDocumentViewerDialog(
    document: LegalDocument,
    docType: LegalDocType,
    acceptedVersion: String?,
    acceptedAtSeconds: Long?,
    onFeedbackMessage: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 20.dp)
                .widthIn(max = 720.dp)
                .testTag("legal_document_viewer_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = document.title.ifBlank { docType.title },
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Version ${document.version} • Effective ${document.effectiveDate} • Updated ${document.lastUpdatedDate}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("legal_viewer_close_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close document viewer")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Body
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(scrollState)
                        .padding(16.dp)
                ) {
                    if (!acceptedVersion.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Your recorded acceptance: v$acceptedVersion (${formatConsentDate(acceptedAtSeconds)})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (document.summaryOfChanges.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Summary of Revision: ${document.summaryOfChanges}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Text(
                        text = document.content.ifBlank {
                            LegalDocumentsCatalog.defaultDocument(docType).content
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = OdiaFontFamily
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Platform Website: ${LegalDocumentsCatalog.WEBSITE_URL}\nContact Email: ${LegalDocumentsCatalog.CONTACT_EMAIL}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Footer Actions
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            openLegalContactEmail(
                                context = context,
                                subject = "Jagruti Patrika — Question regarding ${document.title.ifBlank { docType.title }} (v${document.version})",
                                onFeedbackMessage = onFeedbackMessage
                            )
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.MailOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Contact Support")
                    }
                    OutlinedButton(
                        onClick = { openLegalWebsite(context, onFeedbackMessage) },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Website")
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

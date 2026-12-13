package com.example.ui.screens

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.model.ConsentRequirement
import com.example.data.model.ConsentStatus
import com.example.data.model.LegalDocType
import com.example.data.model.LegalDocumentsCatalog
import com.example.ui.theme.JagrutiPatrikaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LegalConsentScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun firstTimeConsent_startsUncheckedAndDisablesContinueUntilAllChecked() {
        val docs = LegalDocumentsCatalog.defaultBundle()
        val requirement = ConsentRequirement(
            needsTerms = true,
            needsGuidelines = true,
            needsPrivacy = true,
            isFirstConsent = true
        )
        val openedDocs = mutableListOf<LegalDocType>()
        var submittedTriple: Triple<Boolean, Boolean, Boolean>? = null
        var signedOut = false

        composeRule.setContent {
            JagrutiPatrikaTheme {
                ConsentScreen(
                    legalDocuments = docs,
                    requirement = requirement,
                    consentStatus = null,
                    userEmail = "author@jagruti.org",
                    linkedProviders = listOf("google.com"),
                    isBusy = false,
                    onOpenDocument = { openedDocs += it },
                    onSubmitConsent = { t, g, p -> submittedTriple = Triple(t, g, p) },
                    onSignOut = { signedOut = true },
                    onFeedbackMessage = {}
                )
            }
        }

        composeRule.onNodeWithText("Welcome to Jagruti Patrika").assertExists()
        composeRule.onNodeWithText("Please read and accept our legal documents before using the platform.").assertExists()

        // All checkboxes MUST start unchecked
        composeRule.onNodeWithTag("consent_checkbox_terms").assertIsOff()
        composeRule.onNodeWithTag("consent_checkbox_guidelines").assertIsOff()
        composeRule.onNodeWithTag("consent_checkbox_privacy").assertIsOff()

        // Continue button must remain disabled until all 3 boxes are checked
        composeRule.onNodeWithTag("consent_submit_button").performScrollTo().assertIsNotEnabled()

        composeRule.onNodeWithTag("legal_open_terms_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("legal_open_privacy_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("legal_open_guidelines_button").performScrollTo().performClick()
        assertEquals(listOf(LegalDocType.TERMS, LegalDocType.PRIVACY, LegalDocType.GUIDELINES), openedDocs)

        // Check only 2 boxes -> still disabled
        composeRule.onNodeWithTag("consent_checkbox_terms").performScrollTo().performClick().assertIsOn()
        composeRule.onNodeWithTag("consent_checkbox_guidelines").performScrollTo().performClick().assertIsOn()
        composeRule.onNodeWithTag("consent_submit_button").performScrollTo().assertIsNotEnabled()

        // Check third box -> enabled & submits
        composeRule.onNodeWithTag("consent_checkbox_privacy").performScrollTo().performClick().assertIsOn()
        composeRule.onNodeWithTag("consent_submit_button").performScrollTo().assertIsEnabled().performClick()

        assertEquals(Triple(true, true, true), submittedTriple)

        composeRule.onNodeWithTag("consent_sign_out_button").performScrollTo().performClick()
        assertTrue(signedOut)
    }

    @Test
    fun selectiveReconsent_preservesUnchangedAcceptedDocsAndRequiresUpdatedDocCheck() {
        val baseDocs = LegalDocumentsCatalog.defaultBundle()
        val updatedDocs = baseDocs.copy(
            privacy = baseDocs.privacy.copy(
                version = "1.1.0",
                summaryOfChanges = "Updated notification retention wording.",
                requiresReacceptance = true
            )
        )
        val status = ConsentStatus(
            userId = "u1",
            termsVersion = "1.0.0",
            termsAccepted = true,
            guidelinesVersion = "1.0.0",
            guidelinesAccepted = true,
            privacyVersion = "1.0.0",
            privacyAcknowledged = true
        )
        val requirement = ConsentRequirement(
            needsTerms = false,
            needsGuidelines = false,
            needsPrivacy = true,
            isFirstConsent = false
        )
        var submittedTriple: Triple<Boolean, Boolean, Boolean>? = null

        composeRule.setContent {
            JagrutiPatrikaTheme {
                ConsentScreen(
                    legalDocuments = updatedDocs,
                    requirement = requirement,
                    consentStatus = status,
                    userEmail = "author@jagruti.org",
                    linkedProviders = listOf("password"),
                    isBusy = false,
                    onOpenDocument = {},
                    onSubmitConsent = { t, g, p -> submittedTriple = Triple(t, g, p) },
                    onSignOut = {},
                    onFeedbackMessage = {}
                )
            }
        }

        composeRule.onNodeWithText("Updated Legal Document Review Required").assertExists()
        composeRule.onNodeWithText("What changed: Updated notification retention wording.").assertExists()
        composeRule.onNodeWithTag("consent_checkbox_terms").assertDoesNotExist()
        composeRule.onNodeWithTag("consent_checkbox_guidelines").assertDoesNotExist()
        composeRule.onNodeWithTag("consent_checkbox_privacy").assertIsOff()
        composeRule.onNodeWithTag("consent_submit_button").performScrollTo().assertIsNotEnabled()

        composeRule.onNodeWithTag("consent_checkbox_privacy").performScrollTo().performClick().assertIsOn()
        composeRule.onNodeWithTag("consent_submit_button").performScrollTo().assertIsEnabled().performClick()

        assertEquals(Triple(true, true, true), submittedTriple)
    }
}

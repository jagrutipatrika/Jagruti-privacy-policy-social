package com.example.ui.screens

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.model.AccountModerationAction
import com.example.data.model.AccountModerationActionType
import com.example.data.model.AppealStatus
import com.example.data.model.AppealType
import com.example.data.model.ReportContentType
import com.example.data.model.ReportDialogRequest
import com.example.data.model.ReportReason
import com.example.data.model.UserSafetyState
import com.example.ui.theme.JagrutiPatrikaTheme
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SafetyAndModerationScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun safetyReportDialog_displaysAllNineReasons_andDoesNotClaimAnonymity() {
        var submittedReason: ReportReason? = null
        var submittedDetails: String? = null

        composeRule.setContent {
            JagrutiPatrikaTheme {
                SafetyReportDialog(
                    request = ReportDialogRequest(
                        contentType = ReportContentType.POETRY,
                        contentId = "post_1",
                        reportedUserId = "bob_1",
                        reportedUserName = "Bob Poet",
                        reportedUserHandle = "bob_poet",
                        contentPreview = "ମହାନଦୀ କବିତା",
                        postId = "post_1"
                    ),
                    onDismiss = {},
                    onSubmit = { reason, details ->
                        submittedReason = reason
                        submittedDetails = details
                    }
                )
            }
        }

        // All 9 reasons are accessible
        ReportReason.entries.forEach { reason ->
            composeRule.onNodeWithTag("safety_reason_${reason.name.lowercase()}")
                .performScrollTo()
                .assertExists()
        }

        // Confidentiality statement clarifies account ID logging without false anonymity claim
        composeRule.onNodeWithText(
            text = "Your account ID is logged solely for moderator review",
            substring = true
        ).assertExists()

        // Select Plagiarism or copyright infringement -> shows copyright shortcut
        composeRule.onNodeWithTag("safety_reason_plagiarism_copyright")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("open_copyright_from_report_button")
            .performScrollTo()
            .assertExists()

        // Enter optional details & submit
        composeRule.onNodeWithTag("safety_report_description_input")
            .performScrollTo()
            .performTextInput("Stanza matches my 2021 poem.")
        composeRule.onNodeWithTag("submit_safety_report_button").performClick()

        assertEquals(ReportReason.PLAGIARISM_COPYRIGHT, submittedReason)
        assertEquals("Stanza matches my 2021 poem.", submittedDetails)
    }

    @Test
    fun copyrightComplaintDialog_requiresGoodFaithDeclarationAndValidFields() {
        var submittedGoodFaith = false
        var submittedTitle = ""

        composeRule.setContent {
            JagrutiPatrikaTheme {
                CopyrightComplaintDialog(
                    initialTargetId = "post_copy_1",
                    initialTargetTitle = "Copied Poem",
                    initialReportedUserId = "bob_1",
                    initialReportedAuthorName = "Bob Poet",
                    defaultName = "Sarala Devi",
                    defaultEmail = "sarala@example.com",
                    onDismiss = {},
                    onSubmit = { _, _, _, _, targetTitle, _, _, _, _, goodFaith ->
                        submittedTitle = targetTitle
                        submittedGoodFaith = goodFaith
                    }
                )
            }
        }

        // Submit disabled initially until descriptions & good faith checkbox are filled
        composeRule.onNodeWithTag("submit_copyright_complaint_button").assertIsNotEnabled()

        composeRule.onNodeWithTag("copyright_original_work_input")
            .performScrollTo()
            .performTextInput("Original poem published in Odia anthology 2020.")
        composeRule.onNodeWithTag("copyright_explanation_input")
            .performScrollTo()
            .performTextInput("All 4 stanzas were copied word for word.")

        // Still disabled before checking good-faith declaration
        composeRule.onNodeWithTag("submit_copyright_complaint_button").assertIsNotEnabled()

        composeRule.onNodeWithTag("copyright_good_faith_checkbox")
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithTag("submit_copyright_complaint_button")
            .assertIsEnabled()
            .performClick()

        assertEquals("Copied Poem", submittedTitle)
        assertTrue(submittedGoodFaith)
    }

    @Test
    fun accountSafetyStatusScreen_allowsSuspendedUserToSubmitAppeal() {
        var submittedAppealType: AppealType? = null
        var submittedActionId: String? = null
        var submittedExplanation: String? = null

        val suspendedState = UserSafetyState(
            userId = "u1",
            accountStatus = "suspended",
            suspendedUntil = Timestamp(java.util.Date(System.currentTimeMillis() + 86_400_000L)),
            warningCount = 1L,
            activeReason = "Temporary review hold"
        )
        val action = AccountModerationAction(
            actionId = "act_suspend_1",
            userId = "u1",
            actionType = AccountModerationActionType.TEMPORARY_SUSPENSION.code,
            reason = "Temporary review hold",
            appealStatus = AppealStatus.NONE.code,
            isActive = true
        )

        composeRule.setContent {
            JagrutiPatrikaTheme {
                AccountSafetyStatusScreen(
                    safetyState = suspendedState,
                    moderationActions = listOf(action),
                    moderatedPosts = emptyList(),
                    appeals = emptyList(),
                    safetyNotifications = emptyList(),
                    myReports = emptyList(),
                    myCopyrightComplaints = emptyList(),
                    blockedUsers = emptyList(),
                    isBusy = false,
                    onBack = {},
                    onMarkSafetyNotificationRead = {},
                    onOpenReader = {},
                    onUnblockAuthor = { _, _ -> },
                    onOpenCopyrightForm = {},
                    onSubmitAppeal = { appealType, explanation, actionId, _, _, _, _, done, _ ->
                        submittedAppealType = appealType
                        submittedActionId = actionId
                        submittedExplanation = explanation
                        done()
                    }
                )
            }
        }

        composeRule.onNodeWithText("Temporarily Suspended").assertExists()
        composeRule.onNodeWithTag("appeal_action_button_act_suspend_1")
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithTag("submit_appeal_dialog_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("appeal_explanation_input")
            .performTextInput("I have updated attribution and apologize for the mistake.")
        composeRule.onNodeWithTag("submit_appeal_dialog_button")
            .assertIsEnabled()
            .performClick()

        assertEquals(AppealType.ACCOUNT_ACTION, submittedAppealType)
        assertEquals("act_suspend_1", submittedActionId)
        assertEquals("I have updated attribution and apologize for the mistake.", submittedExplanation)
    }

    @Test
    fun adminModerationConfirmationDialog_requiresEditorialReason() {
        var confirmedReason = ""
        var confirmedDuration = 0

        composeRule.setContent {
            JagrutiPatrikaTheme {
                AdminModerationConfirmationDialog(
                    request = AdminModerationConfirmRequest.AccountAction(
                        targetUserId = "bob_1",
                        targetUserName = "Bob Poet",
                        actionType = AccountModerationActionType.PUBLISHING_RESTRICTION
                    ),
                    onDismiss = {},
                    onConfirm = { reason, duration ->
                        confirmedReason = reason
                        confirmedDuration = duration
                    }
                )
            }
        }

        composeRule.onNodeWithTag("confirm_admin_moderation_action_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("admin_moderation_reason_input")
            .performTextInput("Repeated copyright violations")
        composeRule.onNodeWithTag("confirm_admin_moderation_action_button")
            .assertIsEnabled()
            .performClick()

        assertEquals("Repeated copyright violations", confirmedReason)
        assertEquals(7, confirmedDuration)
    }
}

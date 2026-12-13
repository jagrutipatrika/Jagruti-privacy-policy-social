package com.example

import com.example.data.model.AdminNotification
import com.example.data.model.AnnouncementCategory
import com.example.data.model.Conversation
import com.example.data.model.LiteraryLanguage
import com.example.data.model.PostType
import com.example.data.model.UserNotificationState
import com.example.data.model.buildNotificationPreviewText
import com.example.data.model.canonicalConversationId
import com.example.data.model.resolveNotificationFeedItems
import com.example.ui.theme.LiterarySerifFontFamily
import com.example.ui.theme.OdiaFontFamily
import com.example.ui.theme.UiSansFontFamily
import com.example.ui.theme.containsOdiaScript
import com.example.ui.theme.selectLiteraryFontFamily
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiteraryDomainUnitTest {

    @Test
    fun odiaScriptDetection_preservesOdiaMatrasAndConjuncts() {
        val odiaPoem = "ଜାଗୃତି ପତ୍ରିକା\nନୀଳ ନଦୀ ତୀରେ ସନ୍ଧ୍ୟା ଦୀପ ଜଳେ।"
        assertTrue(containsOdiaScript(odiaPoem))
        assertFalse(containsOdiaScript("Jagruti Patrika Literary Journal"))
    }

    @Test
    fun typographySelection_picksOdiaFontForOdiaAndSerifForEnglishProse() {
        assertEquals(OdiaFontFamily, selectLiteraryFontFamily("କବିତା", "English", isProse = true))
        assertEquals(OdiaFontFamily, selectLiteraryFontFamily("Hello", "Odia", isProse = true))
        assertEquals(LiterarySerifFontFamily, selectLiteraryFontFamily("Autumn by Chilika", "English", isProse = true))
        assertEquals(UiSansFontFamily, selectLiteraryFontFamily("Author Name", "English", isProse = false))
    }

    @Test
    fun postTypes_coverFiveAllowedLiteraryFormatsOnly() {
        assertEquals(
            setOf("POETRY", "STORY", "ARTICLE", "TEXT", "PHOTO"),
            PostType.entries.map { it.code }.toSet()
        )
        assertEquals(
            listOf(PostType.POETRY, PostType.STORY, PostType.ARTICLE, PostType.TEXT),
            PostType.creatableTypes
        )
        assertFalse(PostType.PHOTO.code in PostType.creatableCodes)
        assertFalse(
            com.example.data.model.LiteraryTaxonomy.creatableCategories.any { it.first == "Photo Essay" }
        )
        assertEquals(PostType.TEXT, PostType.fromCode("UNKNOWN_VIDEO"))
    }

    @Test
    fun languages_includeOdiaBilingualAndEnglish() {
        assertEquals(3, LiteraryLanguage.entries.size)
        assertEquals(LiteraryLanguage.ODIA, LiteraryLanguage.fromCode("Odia"))
    }

    @Test
    fun canonicalConversationId_isSymmetricAndDeterministic() {
        val id1 = canonicalConversationId("authorB", "authorA")
        val id2 = canonicalConversationId("authorA", "authorB")
        assertEquals("authorA_authorB", id1)
        assertEquals(id1, id2)

        val conv = Conversation(
            id = id1,
            participantIds = listOf("authorA", "authorB"),
            unreadCounts = mapOf("authorA" to 0L, "authorB" to 3L)
        )
        assertEquals("authorB", conv.otherParticipantId("authorA"))
        assertEquals(3, conv.unreadCountFor("authorB"))
        assertEquals(0, conv.unreadCountFor("authorA"))
    }

    @Test
    fun notificationPreviewAndCategories_handleBlankBodyAndLongTextCleanly() {
        val longBody = "   Odia   literature   ".repeat(25)
        val preview = buildNotificationPreviewText("Event Title", longBody, maxLen = 80)
        assertTrue(preview.length <= 80)
        assertTrue(preview.endsWith("…"))
        assertFalse(preview.contains("   "))

        assertEquals(
            "Open Mic Invitation",
            buildNotificationPreviewText("Open Mic Invitation", "   ")
        )
        assertEquals(AnnouncementCategory.OPEN_MIC, AnnouncementCategory.fromCode("Open Mic"))
        assertEquals(AnnouncementCategory.ANNOUNCEMENT, AnnouncementCategory.fromCode("unknown"))
    }

    @Test
    fun resolveNotificationFeedItems_deduplicatesSortsAndAppliesReadWatermark() {
        val t100 = Timestamp(1000L, 0)
        val t200 = Timestamp(2000L, 0)
        val t300 = Timestamp(3000L, 0)

        val nOld = AdminNotification(
            id = "post_1",
            postId = "post_1",
            postTitle = "Annual Convention",
            publishedAt = t100
        )
        val nMid = AdminNotification(
            id = "post_2",
            postId = "post_2",
            postTitle = "Open Mic Night",
            publishedAt = t200
        )
        val nMidDuplicate = AdminNotification(
            id = "dup_id",
            postId = "post_2",
            postTitle = "Open Mic Night",
            publishedAt = t200
        )
        val nNew = AdminNotification(
            id = "post_3",
            postId = "post_3",
            postTitle = "Magazine Vol 12",
            publishedAt = t300
        )

        val states = mapOf(
            "post_3" to UserNotificationState(notificationId = "post_3", userId = "u1", isRead = false)
        )

        // Watermark at t100 marks post_1 read; post_2 (t200) and post_3 (t300) stay unread; duplicate dropped
        val resolved = resolveNotificationFeedItems(
            notifications = listOf(nOld, nMid, nMidDuplicate, nNew),
            statesById = states,
            allReadBeforeAt = t100
        )
        assertEquals(listOf("post_3", "post_2", "post_1"), resolved.map { it.id })
        assertTrue(resolved.first { it.id == "post_1" }.isRead)
        assertFalse(resolved.first { it.id == "post_2" }.isRead)
        assertFalse(resolved.first { it.id == "post_3" }.isRead)

        // Individual read state overrides unread status even after watermark
        val resolvedAfterSingleRead = resolveNotificationFeedItems(
            notifications = listOf(nOld, nMid, nNew),
            statesById = mapOf("post_2" to UserNotificationState(notificationId = "post_2", userId = "u1", isRead = true)),
            allReadBeforeAt = t100
        )
        assertTrue(resolvedAfterSingleRead.first { it.id == "post_2" }.isRead)
        assertFalse(resolvedAfterSingleRead.first { it.id == "post_3" }.isRead)
    }

    @Test
    fun usernameValidator_enforcesLengthCharactersAndReservedNamesCaseInsensitively() {
        val valid = com.example.data.model.UsernameValidator.validate("  @Sarala_Poet_09 ")
        assertTrue(valid is com.example.data.model.UsernameValidationResult.Valid)
        val castValid = valid as com.example.data.model.UsernameValidationResult.Valid
        assertEquals("Sarala_Poet_09", castValid.username)
        assertEquals("sarala_poet_09", castValid.usernameLowercase)

        assertTrue(com.example.data.model.UsernameValidator.validate("ab") is com.example.data.model.UsernameValidationResult.Invalid)
        assertTrue(com.example.data.model.UsernameValidator.validate("a".repeat(31)) is com.example.data.model.UsernameValidationResult.Invalid)
        assertTrue(com.example.data.model.UsernameValidator.validate("odia poet") is com.example.data.model.UsernameValidationResult.Invalid)
        assertTrue(com.example.data.model.UsernameValidator.validate("poet.name") is com.example.data.model.UsernameValidationResult.Invalid)
        assertTrue(com.example.data.model.UsernameValidator.validate("Admin") is com.example.data.model.UsernameValidationResult.Invalid)
        assertTrue(com.example.data.model.UsernameValidator.validate("SUPPORT") is com.example.data.model.UsernameValidationResult.Invalid)
        assertTrue(com.example.data.model.UsernameValidator.validate("କବିତା") is com.example.data.model.UsernameValidationResult.Invalid)
    }

    @Test
    fun authFormValidator_validatesNamesEmailsPasswordsAndConfirmation() {
        assertEquals(null, com.example.data.model.AuthFormValidator.validateFullName("Gopabandhu Das"))
        assertTrue(com.example.data.model.AuthFormValidator.validateFullName("A") != null)

        assertEquals(null, com.example.data.model.AuthFormValidator.validateEmail("author.odia@jagruti.org"))
        assertTrue(com.example.data.model.AuthFormValidator.validateEmail("invalid-email") != null)
        assertTrue(com.example.data.model.AuthFormValidator.validateEmail("") != null)

        assertEquals(null, com.example.data.model.AuthFormValidator.validatePassword("Patrika2025"))
        assertTrue(com.example.data.model.AuthFormValidator.validatePassword("short1") != null)
        assertTrue(com.example.data.model.AuthFormValidator.validatePassword("onlyletters") != null)
        assertTrue(com.example.data.model.AuthFormValidator.validatePassword("12345678") != null)

        assertEquals(null, com.example.data.model.AuthFormValidator.validateConfirmPassword("Patrika2025", "Patrika2025"))
        assertTrue(com.example.data.model.AuthFormValidator.validateConfirmPassword("Patrika2025", "Different1") != null)
    }

    @Test
    fun legalDocumentsCatalog_containsRequiredPublisherDetailsAndNoFalseClaims() {
        val bundle = com.example.data.model.LegalDocumentsCatalog.defaultBundle()
        assertEquals("Jagruti Patrika", com.example.data.model.LegalDocumentsCatalog.APP_NAME)
        assertEquals("https://jagrutipatrika.in", com.example.data.model.LegalDocumentsCatalog.WEBSITE_URL)
        assertEquals("jagruti.emagazine@gmail.com", com.example.data.model.LegalDocumentsCatalog.CONTACT_EMAIL)

        listOf(bundle.terms, bundle.privacy, bundle.guidelines).forEach { doc ->
            assertEquals("1.0.0", doc.version)
            assertTrue(com.example.data.model.LegalDocumentsCatalog.isValidVersionFormat(doc.version))
            assertTrue(com.example.data.model.LegalDocumentsCatalog.isValidDateFormat(doc.effectiveDate))
            assertTrue(doc.content.contains("Jagruti Patrika"))
            assertTrue(doc.content.contains("https://jagrutipatrika.in"))
            assertTrue(doc.content.contains("jagruti.emagazine@gmail.com"))
            assertFalse(doc.content.contains("end-to-end encrypted", ignoreCase = true))
        }

        // Authors retain copyright
        assertTrue(bundle.terms.content.contains("YOU RETAIN FULL OWNERSHIP AND COPYRIGHT", ignoreCase = true))
        assertTrue(bundle.terms.content.contains("not affiliated with any government authority", ignoreCase = true))
        // Honest Firebase stack disclosure
        assertTrue(bundle.privacy.content.contains("Firebase Authentication"))
        assertTrue(bundle.privacy.content.contains("Cloud Firestore"))
        assertTrue(bundle.privacy.content.contains("Firebase Storage"))
        assertTrue(bundle.privacy.content.contains("Firebase Cloud Messaging"))
    }

    @Test
    fun evaluateConsentRequirement_handlesFirstTimeSelectiveAndOptionalUpdates() {
        val defaultDocs = com.example.data.model.LegalDocumentsCatalog.defaultBundle()

        // Null status -> all 3 required, firstConsent = true
        val initialReq = com.example.data.model.evaluateConsentRequirement(null, defaultDocs)
        assertTrue(initialReq.requiresConsentScreen)
        assertTrue(initialReq.isFirstConsent)
        assertTrue(initialReq.needsTerms && initialReq.needsGuidelines && initialReq.needsPrivacy)

        // All accepted at 1.0.0 -> no consent screen required
        val satisfiedStatus = com.example.data.model.ConsentStatus(
            userId = "u1",
            termsVersion = "1.0.0",
            termsAccepted = true,
            guidelinesVersion = "1.0.0",
            guidelinesAccepted = true,
            privacyVersion = "1.0.0",
            privacyAcknowledged = true
        )
        val satisfiedReq = com.example.data.model.evaluateConsentRequirement(satisfiedStatus, defaultDocs)
        assertFalse(satisfiedReq.requiresConsentScreen)
        assertFalse(satisfiedReq.isFirstConsent)

        // Minor privacy update with requiresReacceptance = false -> does NOT force re-acceptance
        val minorUpdateDocs = defaultDocs.copy(
            privacy = defaultDocs.privacy.copy(version = "1.0.1", requiresReacceptance = false)
        )
        val minorReq = com.example.data.model.evaluateConsentRequirement(satisfiedStatus, minorUpdateDocs)
        assertFalse(minorReq.requiresConsentScreen)

        // Material Terms update with requiresReacceptance = true -> ONLY needsTerms is true!
        val majorTermsDocs = minorUpdateDocs.copy(
            terms = defaultDocs.terms.copy(version = "1.1.0", requiresReacceptance = true)
        )
        val majorReq = com.example.data.model.evaluateConsentRequirement(satisfiedStatus, majorTermsDocs)
        assertTrue(majorReq.requiresConsentScreen)
        assertFalse(majorReq.isFirstConsent)
        assertTrue(majorReq.needsTerms)
        assertFalse(majorReq.needsGuidelines)
        assertFalse(majorReq.needsPrivacy)
    }

    @Test
    fun reportReasons_coverNineExactOptions_andDedupeKeyIsDeterministicAndPrivacyPreserving() {
        val expected = listOf(
            "Harassment or bullying",
            "Hate speech or discriminatory content",
            "Threats or abusive behaviour",
            "Plagiarism or copyright infringement",
            "Impersonation or fake account",
            "Spam or unwanted promotion",
            "Explicit or inappropriate content",
            "Fraudulent or misleading content",
            "Other"
        )
        assertEquals(expected, com.example.data.model.ReportReason.allLabels)

        val key1 = com.example.data.model.buildSafetyReportDedupeKey("userA", "poetry", "post_42")
        val key2 = com.example.data.model.buildSafetyReportDedupeKey(" userA ", "POETRY", " post_42 ")
        val keyOther = com.example.data.model.buildSafetyReportDedupeKey("userA", "COMMENT", "post_42")
        assertEquals(key1, key2)
        assertTrue(key1.startsWith("rep_"))
        assertEquals(36, key1.length)
        assertFalse(key1.contains("userA"))
        assertFalse(key1 == keyOther)
    }

    @Test
    fun userSafetyState_enforcesActiveExpiredAndTerminatedStandingCorrectly() {
        val now = 1_700_000_000_000L
        val future = Timestamp(java.util.Date(now + 86_400_000L))
        val past = Timestamp(java.util.Date(now - 86_400_000L))

        val warningOnly = com.example.data.model.UserSafetyState(
            userId = "u1",
            accountStatus = "active",
            warningCount = 1L
        )
        assertFalse(warningOnly.isPublishingBlocked(now))
        assertFalse(warningOnly.isMessagingBlocked(now))
        assertTrue(warningOnly.hasAnyRestrictionOrWarning(now))

        val expiredRestriction = com.example.data.model.UserSafetyState(
            userId = "u1",
            accountStatus = "restricted",
            publishingRestrictedUntil = past
        )
        assertFalse(expiredRestriction.isPublishingBlocked(now))

        val activePublishingBlock = com.example.data.model.UserSafetyState(
            userId = "u1",
            accountStatus = "restricted",
            publishingRestrictedUntil = future
        )
        assertTrue(activePublishingBlock.isPublishingBlocked(now))
        assertFalse(activePublishingBlock.isMessagingBlocked(now))

        val activeSuspension = com.example.data.model.UserSafetyState(
            userId = "u1",
            accountStatus = "suspended",
            suspendedUntil = future
        )
        assertTrue(activeSuspension.isCurrentlySuspended(now))
        assertTrue(activeSuspension.isPublishingBlocked(now))
        assertTrue(activeSuspension.isMessagingBlocked(now))

        val terminated = com.example.data.model.UserSafetyState(
            userId = "u1",
            accountStatus = "terminated",
            isTerminated = true
        )
        assertTrue(terminated.isCurrentlyTerminated())
        assertTrue(terminated.isCurrentlySuspended(now))
        assertTrue(terminated.isPublishingBlocked(now))
        assertTrue(terminated.isMessagingBlocked(now))

        assertTrue(com.example.data.model.ContentModerationStatus.isRestricted("under_review"))
        assertTrue(com.example.data.model.ContentModerationStatus.isRestricted("removed"))
        assertTrue(com.example.data.model.ContentModerationStatus.isRestricted("rejected"))
        assertFalse(com.example.data.model.ContentModerationStatus.isRestricted("published"))
    }

    @Test
    fun profilePictureResolver_followsExactFiveTierPriorityAndRestorationRules() {
        val customUrl = "https://firebasestorage.googleapis.com/v0/b/jagruti/o/profile_pictures%2Fu1%2Favatar.jpg?alt=media"
        val googleUrl = "https://lh3.googleusercontent.com/a/ACg8ocTestUser=s96-c"

        // 1. Custom upload takes priority over Google photo, legacy photo, and default avatar
        val tier1 = com.example.data.model.ProfilePictureResolver.resolve(
            profilePictureUrl = customUrl,
            googlePhotoUrl = googleUrl,
            legacyPhotoUrl = googleUrl,
            defaultAvatarType = "female"
        )
        assertEquals(customUrl, tier1.imageUrl)
        assertEquals(com.example.data.model.ProfilePictureSource.CUSTOM_UPLOAD, tier1.source)

        // 2. Removing custom upload restores Google photo when present
        val tier2 = com.example.data.model.ProfilePictureResolver.resolve(
            profilePictureUrl = "",
            googlePhotoUrl = googleUrl,
            legacyPhotoUrl = "",
            defaultAvatarType = "female"
        )
        assertEquals(googleUrl, tier2.imageUrl)
        assertEquals(com.example.data.model.ProfilePictureSource.GOOGLE_ACCOUNT, tier2.source)

        // 3. Google user without photo or Email/Password user without custom photo falls back to selected Male/Female default
        val maleDefault = com.example.data.model.ProfilePictureResolver.resolve(
            profilePictureUrl = "",
            googlePhotoUrl = "",
            legacyPhotoUrl = "",
            defaultAvatarType = "male"
        )
        assertEquals(null, maleDefault.imageUrl)
        assertEquals(com.example.data.model.DefaultAvatarType.MALE, maleDefault.defaultAvatar)
        assertEquals(com.example.data.model.ProfilePictureSource.DEFAULT_MALE, maleDefault.source)

        val femaleDefault = com.example.data.model.ProfilePictureResolver.resolve(
            profilePictureUrl = "",
            googlePhotoUrl = "",
            legacyPhotoUrl = "",
            defaultAvatarType = "female"
        )
        assertEquals(null, femaleDefault.imageUrl)
        assertEquals(com.example.data.model.DefaultAvatarType.FEMALE, femaleDefault.defaultAvatar)
        assertEquals(com.example.data.model.ProfilePictureSource.DEFAULT_FEMALE, femaleDefault.source)

        // 4. Application fallback monogram when no photo and no default avatar selected
        val monogramFallback = com.example.data.model.ProfilePictureResolver.resolve(
            profilePictureUrl = "",
            googlePhotoUrl = "",
            legacyPhotoUrl = "",
            defaultAvatarType = ""
        )
        assertEquals(null, monogramFallback.imageUrl)
        assertEquals(com.example.data.model.DefaultAvatarType.NONE, monogramFallback.defaultAvatar)
        assertEquals(com.example.data.model.ProfilePictureSource.FALLBACK_MONOGRAM, monogramFallback.source)

        // 5. Rejects unsafe content:// / file:// URIs cleanly and falls back instead
        val unsafeRejected = com.example.data.model.ProfilePictureResolver.resolve(
            profilePictureUrl = "content://media/external/images/media/42",
            googlePhotoUrl = "",
            legacyPhotoUrl = "",
            defaultAvatarType = "male"
        )
        assertEquals(null, unsafeRejected.imageUrl)
        assertEquals(com.example.data.model.ProfilePictureSource.DEFAULT_MALE, unsafeRejected.source)
    }
}




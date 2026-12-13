package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class LegalDocType(
    val code: String,
    val title: String,
    val checkboxLabel: String,
    val updatedCheckboxLabel: String
) {
    TERMS(
        code = "terms",
        title = "Terms & Conditions",
        checkboxLabel = "I have read and agree to the Terms & Conditions.",
        updatedCheckboxLabel = "I have read and agree to the updated Terms & Conditions."
    ),
    GUIDELINES(
        code = "guidelines",
        title = "Community Guidelines",
        checkboxLabel = "I have read and agree to the Community Guidelines.",
        updatedCheckboxLabel = "I have read and agree to the updated Community Guidelines."
    ),
    PRIVACY(
        code = "privacy",
        title = "Privacy Policy",
        checkboxLabel = "I acknowledge that I have been informed about the Privacy Policy.",
        updatedCheckboxLabel = "I acknowledge that I have been informed about the updated Privacy Policy."
    );

    companion object {
        fun fromCode(code: String): LegalDocType =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: TERMS
    }
}

@IgnoreExtraProperties
data class LegalDocument(
    @DocumentId val id: String = "",
    val docType: String = LegalDocType.TERMS.code,
    val title: String = "",
    val version: String = LegalDocumentsCatalog.INITIAL_VERSION,
    val effectiveDate: String = LegalDocumentsCatalog.INITIAL_EFFECTIVE_DATE,
    val lastUpdatedDate: String = LegalDocumentsCatalog.INITIAL_EFFECTIVE_DATE,
    val content: String = "",
    val summaryOfChanges: String = "",
    val requiresReacceptance: Boolean = true,
    val latestRevisionId: String = "",
    val publishedBy: String = "system",
    @ServerTimestamp val publishedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class LegalDocumentRevision(
    @DocumentId val id: String = "",
    val revisionId: String = "",
    val docType: String = LegalDocType.TERMS.code,
    val title: String = "",
    val version: String = "",
    val effectiveDate: String = "",
    val lastUpdatedDate: String = "",
    val content: String = "",
    val summaryOfChanges: String = "",
    val requiresReacceptance: Boolean = true,
    val publishedBy: String = "",
    @ServerTimestamp val publishedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class ConsentRecord(
    @DocumentId val id: String = "",
    val recordId: String = "",
    val userId: String = "",
    val consentScreenVersion: String = LegalDocumentsCatalog.CONSENT_SCREEN_VERSION,
    val termsVersion: String = "",
    val termsAccepted: Boolean = false,
    val termsAcceptedAt: Timestamp? = null,
    val guidelinesVersion: String = "",
    val guidelinesAccepted: Boolean = false,
    val guidelinesAcceptedAt: Timestamp? = null,
    val privacyVersion: String = "",
    val privacyAcknowledged: Boolean = false,
    val privacyAcknowledgedAt: Timestamp? = null,
    val context: String = "initial_consent",
    @ServerTimestamp val recordedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class ConsentStatus(
    @DocumentId val id: String = "",
    val userId: String = "",
    val latestRecordId: String = "",
    val consentScreenVersion: String = LegalDocumentsCatalog.CONSENT_SCREEN_VERSION,
    val termsVersion: String = "",
    val termsAccepted: Boolean = false,
    val termsAcceptedAt: Timestamp? = null,
    val guidelinesVersion: String = "",
    val guidelinesAccepted: Boolean = false,
    val guidelinesAcceptedAt: Timestamp? = null,
    val privacyVersion: String = "",
    val privacyAcknowledged: Boolean = false,
    val privacyAcknowledgedAt: Timestamp? = null,
    val context: String = "initial_consent",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ResolvedLegalDocuments(
    val terms: LegalDocument = LegalDocumentsCatalog.defaultDocument(LegalDocType.TERMS),
    val privacy: LegalDocument = LegalDocumentsCatalog.defaultDocument(LegalDocType.PRIVACY),
    val guidelines: LegalDocument = LegalDocumentsCatalog.defaultDocument(LegalDocType.GUIDELINES)
) {
    fun byType(type: LegalDocType): LegalDocument = when (type) {
        LegalDocType.TERMS -> terms
        LegalDocType.PRIVACY -> privacy
        LegalDocType.GUIDELINES -> guidelines
    }
}

data class ConsentRequirement(
    val needsTerms: Boolean,
    val needsGuidelines: Boolean,
    val needsPrivacy: Boolean,
    val isFirstConsent: Boolean
) {
    val requiresConsentScreen: Boolean
        get() = needsTerms || needsGuidelines || needsPrivacy
}

fun evaluateConsentRequirement(
    status: ConsentStatus?,
    docs: ResolvedLegalDocuments
): ConsentRequirement {
    if (status == null || !status.termsAccepted || !status.guidelinesAccepted || !status.privacyAcknowledged) {
        return ConsentRequirement(
            needsTerms = true,
            needsGuidelines = true,
            needsPrivacy = true,
            isFirstConsent = true
        )
    }

    val termsMismatch = status.termsVersion != docs.terms.version &&
        (docs.terms.requiresReacceptance || status.termsVersion.isBlank())
    val guidelinesMismatch = status.guidelinesVersion != docs.guidelines.version &&
        (docs.guidelines.requiresReacceptance || status.guidelinesVersion.isBlank())
    val privacyMismatch = status.privacyVersion != docs.privacy.version &&
        (docs.privacy.requiresReacceptance || status.privacyVersion.isBlank())

    return ConsentRequirement(
        needsTerms = termsMismatch,
        needsGuidelines = guidelinesMismatch,
        needsPrivacy = privacyMismatch,
        isFirstConsent = false
    )
}

object LegalDocumentsCatalog {
    const val APP_NAME = "Jagruti Patrika"
    const val WEBSITE_URL = "https://jagrutipatrika.in"
    const val CONTACT_EMAIL = "jagruti.emagazine@gmail.com"
    const val INITIAL_VERSION = "1.0.0"
    const val INITIAL_EFFECTIVE_DATE = "2026-11-19"
    const val CONSENT_SCREEN_VERSION = "consent_v1"

    fun defaultDocument(type: LegalDocType): LegalDocument = when (type) {
        LegalDocType.TERMS -> LegalDocument(
            id = LegalDocType.TERMS.code,
            docType = LegalDocType.TERMS.code,
            title = LegalDocType.TERMS.title,
            version = INITIAL_VERSION,
            effectiveDate = INITIAL_EFFECTIVE_DATE,
            lastUpdatedDate = INITIAL_EFFECTIVE_DATE,
            content = DEFAULT_TERMS_CONTENT,
            summaryOfChanges = "Initial Terms & Conditions for Jagruti Patrika.",
            requiresReacceptance = true
        )
        LegalDocType.PRIVACY -> LegalDocument(
            id = LegalDocType.PRIVACY.code,
            docType = LegalDocType.PRIVACY.code,
            title = LegalDocType.PRIVACY.title,
            version = INITIAL_VERSION,
            effectiveDate = INITIAL_EFFECTIVE_DATE,
            lastUpdatedDate = INITIAL_EFFECTIVE_DATE,
            content = DEFAULT_PRIVACY_CONTENT,
            summaryOfChanges = "Initial Privacy Policy describing Firebase Authentication, Cloud Firestore, Firebase Storage, and Firebase Cloud Messaging usage.",
            requiresReacceptance = true
        )
        LegalDocType.GUIDELINES -> LegalDocument(
            id = LegalDocType.GUIDELINES.code,
            docType = LegalDocType.GUIDELINES.code,
            title = LegalDocType.GUIDELINES.title,
            version = INITIAL_VERSION,
            effectiveDate = INITIAL_EFFECTIVE_DATE,
            lastUpdatedDate = INITIAL_EFFECTIVE_DATE,
            content = DEFAULT_GUIDELINES_CONTENT,
            summaryOfChanges = "Initial Community Guidelines for literary publishing, respectful discussion, and private messaging.",
            requiresReacceptance = true
        )
    }

    fun defaultBundle(): ResolvedLegalDocuments = ResolvedLegalDocuments(
        terms = defaultDocument(LegalDocType.TERMS),
        privacy = defaultDocument(LegalDocType.PRIVACY),
        guidelines = defaultDocument(LegalDocType.GUIDELINES)
    )

    fun isValidVersionFormat(version: String): Boolean =
        Regex("^[0-9]{1,3}\\.[0-9]{1,3}(\\.[0-9]{1,3})?$").matches(version.trim())

    fun isValidDateFormat(dateStr: String): Boolean =
        Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(dateStr.trim())

    val DEFAULT_TERMS_CONTENT: String = """
JAGRUTI PATRIKA — TERMS & CONDITIONS
Version: $INITIAL_VERSION
Effective Date: $INITIAL_EFFECTIVE_DATE | Last Updated: $INITIAL_EFFECTIVE_DATE
Platform: $APP_NAME ($WEBSITE_URL)
Contact: $CONTACT_EMAIL

Draft Notice: These Terms & Conditions govern access to and use of the Jagruti Patrika Android application and related online services. Jagruti Patrika is an independent online literary community dedicated to Odia literature, poetry, stories, creative writing, and literary discussions, and is not affiliated with any government authority.

1. ACCEPTANCE OF TERMS
By creating an account, signing in, or accessing $APP_NAME, you agree to be bound by these Terms & Conditions and our Community Guidelines, and you acknowledge our Privacy Policy. If you do not agree, do not use the platform.

2. ELIGIBILITY & MINIMUM AGE REQUIREMENTS
You must be at least 13 years old (or the minimum age required under applicable local law in India or your jurisdiction, or have verifiable parent/guardian consent where required) to register an account or publish content on $APP_NAME. You confirm that you have the legal capacity to enter into these Terms.

3. USER REGISTRATION & ACCOUNT SECURITY
You may register or sign in using Google Sign-In or Email and Password authentication (or link both methods to the same account). You are responsible for maintaining the confidentiality of your login credentials and for all activity conducted under your account. Notify $CONTACT_EMAIL immediately if you suspect unauthorized access.

4. ACCURATE PROFILE INFORMATION
You agree to provide truthful registration details (including display name and a valid email address) and not to misrepresent your identity, qualifications, or verified status.

5. USERNAME & PROFILE OWNERSHIP
Usernames (@handles) are unique across the platform on a case-insensitive basis. Reserved administrative or system names cannot be claimed. $APP_NAME may reclaim or reassign usernames involved in impersonation, trademark abuse, inactivity abuse, or policy violations. Your account identity is tied permanently to your authenticated Firebase User ID (UID).

6. USER-GENERATED CONTENT & AUTHOR OWNERSHIP
Jagruti Patrika operates on a strict author-first principle:
• YOU RETAIN FULL OWNERSHIP AND COPYRIGHT of all original poetry, stories, articles, essays, reflections, comments, and static photographs ("User Content") that you create and submit to $APP_NAME.
• Jagruti Patrika DOES NOT CLAIM OWNERSHIP over your original literary works.
• Limited License to Jagruti Patrika: By publishing User Content on public areas of the platform, you grant $APP_NAME only a limited, non-exclusive, royalty-free, worldwide license solely to host, store, index, display, format (including preserving Odia typography), and distribute your content through the platform features you choose to use. This limited license ends when you delete your content or account, subject to reasonable backup retention or legal obligations.

7. USER RESPONSIBILITY FOR SUBMITTED CONTENT
You are solely responsible for all User Content you submit, publish, or transmit via posts, comments, or private messages. You represent and warrant that you own or hold all necessary permissions for every text and photograph you publish and that your submissions do not infringe any third-party copyright, moral right, privacy right, or applicable law.

8. PROHIBITED CONTENT & ACTIVITIES
To preserve a focused literary sanctuary, the following are prohibited:
• Video uploads, reels, video calls, and animated GIFs.
• Unlawful, defamatory, obscene, sexually explicit, or non-consensual content.
• Plagiarized works, unauthorized reproductions, or attribution falsification.
• Automated scraping, credential stuffing, or attempts to bypass Firestore/Storage access rules.

9. HARASSMENT, HATE SPEECH, THREATS & IMPERSONATION
You must not engage in targeted harassment, bullying, doxxing, intimidation, threats of violence, hate speech attacking individuals or communities, or impersonating another author, public figure, or Editorial Administrator.

10. SPAM, FAKE ACCOUNTS & FRAUDULENT ACTIVITY
Creating duplicate/fake accounts, artificially inflating follower or appreciation metrics, sending unsolicited bulk messages, phishing, financial scams, or unauthorized commercial promotion is prohibited.

11. REPORTING & MODERATION
Members can report posts, comments, or abusive private-messaging accounts directly inside the app or by emailing $CONTACT_EMAIL. Authorized Editorial Administrators review pending reports and may flag, hide, archive, or remove violating content in accordance with platform rules. Verified Author blue badges are granted and revoked solely by authorized administrators.

12. ACCOUNT SUSPENSION & TERMINATION
We reserve the right to suspend, restrict, or terminate access to accounts that violate these Terms, the Community Guidelines, or applicable laws, or that pose safety or technical risks to the community.

13. BLOCKING & RESTRICTED INTERACTIONS
You may block another author at any time from private chat conversations. Blocking prevents future private messages between those accounts while preserving existing safety/moderation accountability.

14. PRIVATE MESSAGING & ACCEPTABLE USE
Author-to-author direct messaging is strictly text-only (no image, video, audio, or document attachments) and must only be used for respectful literary and personal communication. Do not use direct messaging for spam, harassment, or unsolicited solicitation.

15. PLATFORM OWNERSHIP & PERMITTED USE
All platform software, app branding, Odia/English interface layouts, and editorial compilations provided by $APP_NAME remain the intellectual property of the Jagruti Patrika project. You may use the app strictly for lawful, personal, non-automated literary participation.

16. THIRD-PARTY SERVICES & FIREBASE
$APP_NAME uses Google Firebase infrastructure (Firebase Authentication, Cloud Firestore, Firebase Storage, and Firebase Cloud Messaging) and Android Credential Manager / Google Sign-In to operate accounts, data synchronization, avatar storage, and push notifications. Your use of Google Sign-In is also subject to Google's applicable terms.

17. SERVICE AVAILABILITY & TECHNICAL INTERRUPTIONS
We strive for reliable service, but $APP_NAME is provided on an "AS IS" and "AS AVAILABLE" basis without warranties of uninterrupted, error-free operation. Maintenance, network outages, or third-party cloud interruptions may occur.

18. LIMITATION OF LIABILITY
To the fullest extent permitted by applicable law, $APP_NAME and its contributors shall not be liable for any indirect, incidental, consequential, special, or punitive damages, or loss of data, profits, or literary goodwill arising from your use of or inability to use the platform or from conduct of other users.

19. CHANGES TO TERMS
We may revise these Terms from time to time. Updated versions will state a new version number and effective date. When a material revision requires renewed consent, you will be asked to review and accept the updated Terms before continuing to use community features.

20. GOVERNING LAW & DISPUTE HANDLING
These Terms & Conditions are governed by the applicable laws of India, without regard to conflict-of-law principles. Any concern or dispute should first be raised in writing to $CONTACT_EMAIL so we may seek an amicable resolution before formal proceedings under competent courts in India.

21. CONTACT & GRIEVANCE PROCEDURE
For legal questions, copyright / takedown complaints, privacy requests, abuse reports, or account assistance, contact:
Email: $CONTACT_EMAIL
Website: $WEBSITE_URL
    """.trimIndent()

    val DEFAULT_PRIVACY_CONTENT: String = """
JAGRUTI PATRIKA — PRIVACY POLICY
Version: $INITIAL_VERSION
Effective Date: $INITIAL_EFFECTIVE_DATE | Last Updated: $INITIAL_EFFECTIVE_DATE
Platform: $APP_NAME ($WEBSITE_URL)
Grievance & Privacy Contact: $CONTACT_EMAIL

1. OVERVIEW
This Privacy Policy explains what information $APP_NAME collects, why it is collected, how it is stored and protected using integrated Firebase services, what is public versus private, and how you can exercise your rights. $APP_NAME is an independent Odia literary community ($WEBSITE_URL) and is not a government entity.

2. INFORMATION WE COLLECT
a) Registration & Account Data:
• Full name / display name, optional Odia script name, and unique username (@handle).
• Email address and email verification status (from Google Sign-In or Email/Password registration).
• Firebase Authentication User ID (UID) and linked sign-in provider identifiers ("google.com", "password"). Passwords are handled exclusively by Firebase Authentication and are never stored in Cloud Firestore.
• Optional profile picture (either your Google account photo URL if used, or a cropped JPEG avatar uploaded to Firebase Storage via Android's Photo Picker).

b) User-Generated Literary Content & Interactions:
• Published or draft literary posts (poems, stories, articles, reflections, and static JPEG/PNG/WebP photo essays), titles, categories, language tags, and reading-time estimates.
• Comments, post appreciations (likes), and reading list bookmarks.

c) Social & Messaging Information:
• Follower and following relationships and aggregate counts.
• Blocked author records.
• Private 1-to-1 text-only direct messages, conversation metadata, unread counters, and read timestamps.
• Content moderation reports and user safety reports submitted by you.

d) Notifications, Consent & Technical / Device Information:
• Firebase Cloud Messaging (FCM) device registration token, generated device ID, Android device model label (e.g., manufacturer/model), and push notification preference flags.
• Runtime permission status for Android notifications (POST_NOTIFICATIONS on Android 13+) and Photo Picker selection (no broad media-storage permission is requested).
• Immutable legal consent records (your UID, accepted document versions, consent screen version, and server acceptance timestamps).
• Standard network/transport telemetry processed by Google Firebase SDKs to authenticate sessions and deliver data/notifications. $APP_NAME does not embed third-party advertising SDKs or sell user data.

3. WHY WE COLLECT INFORMATION
We process this information strictly to:
• Authenticate your account, link sign-in methods safely, and enforce unique usernames.
• Display your author profile and publish your literary works across the community feed.
• Deliver 1-to-1 text messaging, follow lists, bookmarks, and Admin editorial announcements/push notifications.
• Enforce safety rules, blocking, copyright moderation, and legal consent verification.

4. HOW INFORMATION IS STORED & PROTECTED
Data is stored in Google Firebase services configured for $APP_NAME:
• Firebase Authentication (credential & session management).
• Cloud Firestore (database storage with per-user & role-based Security Rules).
• Firebase Storage (profile avatar images limited to < 5 MB JPEG/PNG/WebP under your UID).
• Firebase Cloud Messaging (push delivery for Admin announcements when enabled).
Important Honest Disclosure: Data is protected in transit using HTTPS/TLS and governed by Firestore & Storage security rules. However, no digital platform can guarantee absolute security, zero technical logging, or end-to-end encryption for server-stored posts or direct messages.

5. PUBLIC VS. PRIVATE INFORMATION
• Public to Authenticated Members: Your author display name, Odia pen name, @username, role, bio, city/region, profile picture URL, verification badge status, published works, follower/following lists, and comments on published works. (Public access requires signing in to the app; anonymous browsing is disabled.)
• Private / Restricted Information: Your email address and linked provider metadata (`/users/{uid}/private/info`), legal consent records (`/users/{uid}/consentRecords`), FCM device tokens & preferences, bookmarks, blocked user list, and 1-to-1 direct messages (accessible only to the two conversation participants).

6. SHARING WITH SERVICE PROVIDERS
We do not sell or rent your personal information. Data is processed by Google LLC (Firebase Authentication, Cloud Firestore, Firebase Storage, and Firebase Cloud Messaging) strictly as infrastructure service providers necessary to operate the app. Legal disclosures may occur only when strictly required by applicable Indian law or valid legal process.

7. DATA RETENTION & ACCOUNT DELETION PROCEDURE
• We retain your account, literary works, and consent records while your account remains active or as required for moderation, abuse prevention, and legal compliance (for example, immutable historical consent timestamps and safety reports).
• You may remove your profile picture, edit profile text, or delete individual posts and comments inside the app at any time.
• Account Deletion Requests: To request full deletion of your Jagruti Patrika account and associated personal data, email $CONTACT_EMAIL from your registered email address with the subject "Account Deletion Request" and your @username. We will verify ownership and process deletion or anonymization within a reasonable timeframe (typically up to 30 days), subject to legitimate legal or safety retention obligations.

8. USER RIGHTS & GRIEVANCE CONTACT
Subject to applicable law, you may request access, correction of inaccurate profile data, withdrawal of optional push notification alerts (via Notification Settings inside the app), or account deletion by writing to:
$CONTACT_EMAIL

9. CHILDREN'S PRIVACY & AGE RESTRICTIONS
$APP_NAME is not directed at children under 13 years of age (or the applicable minimum digital consent age in your jurisdiction). We do not knowingly collect personal data from children below the minimum age without appropriate parental/guardian authorization. If you believe a child has registered improperly, contact $CONTACT_EMAIL for prompt review and removal.

10. SECURITY INCIDENT HANDLING
If we become aware of a security breach affecting personal data under our control, we will investigate promptly, take reasonable remediation steps, and notify affected users or relevant authorities where required by applicable law.

11. CHANGES TO THIS PRIVACY POLICY
We may update this Privacy Policy to reflect operational or regulatory changes, updating the version number and Last Updated Date above. Material changes will be surfaced in the app for acknowledgement.

12. NOTICE ON DRAFT STATUS
This Privacy Policy is provided as platform transparency documentation for $APP_NAME ($WEBSITE_URL) and does not replace jurisdiction-specific legal counsel review prior to commercial/regulatory filings.
    """.trimIndent()

    val DEFAULT_GUIDELINES_CONTENT: String = """
JAGRUTI PATRIKA — COMMUNITY GUIDELINES
Version: $INITIAL_VERSION
Effective Date: $INITIAL_EFFECTIVE_DATE | Last Updated: $INITIAL_EFFECTIVE_DATE
Platform: $APP_NAME ($WEBSITE_URL)
Moderation & Safety Contact: $CONTACT_EMAIL

Jagruti Patrika exists to cultivate a respectful, distraction-free sanctuary for Odia and bilingual literature, poetry, short stories, essays, and thoughtful discussion. Every member—reader, writer, and administrator—agrees to follow these standards across posts, comments, profiles, and private messages.

1. NO PLAGIARISM OR COPYRIGHT INFRINGEMENT
Publish only original work that you wrote or content for which you hold explicit written permission. Always credit translations, classical quotations, and co-authors honestly. Presenting another writer's poem, story, essay, or photograph as your own is strictly prohibited.

2. NO HATE SPEECH OR DISCRIMINATORY CONTENT
Do not publish attacks, slurs, dehumanizing language, or incitement against individuals or groups based on religion, caste, region, language, gender, sexual orientation, disability, ethnicity, or background. Literary critique must address ideas and craft—never human dignity.

3. NO HARASSMENT OR BULLYING
Targeted insults, persistent unwelcome contact, humiliation, dogpiling, or sharing someone else's private information (doxxing) are prohibited across comments, profiles, and private messages.

4. NO THREATS OR ABUSIVE BEHAVIOUR
Threats of physical harm, intimidation, coercion, blackmail, or encouragement of self-harm or violence are strictly forbidden and may lead to immediate suspension.

5. NO SPAM OR REPEATED UNWANTED PROMOTIONS
Do not flood the feed, comments, or author inboxes with repetitive posts, irrelevant hashtags, chain messages, link farming, or unsolicited promotional blasts.

6. NO FAKE ACCOUNTS OR IMPERSONATION
Do not create misleading accounts pretending to be another Odia writer, literary organization, public personality, or Jagruti Patrika Editorial Administrator. Do not claim verification falsely.

7. NO EXPLICIT OR UNLAWFUL CONTENT
Sexually explicit material, graphic violence, exploitation, or content violating applicable laws of India may not be posted in any format. Remember that Jagruti Patrika supports static literary formats only (no videos, reels, or GIFs).

8. ACCEPTABLE USE OF PRIVATE MESSAGING
Author-to-author messaging is text-only and meant for constructive literary exchange and fellowship. Sending abusive remarks, unwanted advances, spam, or intimidating messages is prohibited. Use the in-chat Block and Report User options whenever needed.

9. NO MISLEADING INFORMATION OR FRAUDULENT ACTIVITY
Do not spread fabricated announcements impersonating official Editorial Notices, fake literary awards/competitions, phishing links, or deceptive fundraising schemes.

10. NO UNAUTHORIZED COMMERCIAL SOLICITATION
Do not use community posts or direct messages for unauthorized MLM recruitment, paid referral schemes, aggressive sales pitches, or commercial advertising without prior editorial approval from $CONTACT_EMAIL.

11. REPORTING VIOLATIONS & ADMINISTRATIVE REVIEW
• How to Report: On any post or inside any direct chat conversation, tap the Report option, choose a reason (such as Plagiarism, Spam, Harassment, or Misleading Media), and add optional details. You can also report urgent copyright or safety issues by emailing $CONTACT_EMAIL.
• Admin Review Process: Authorized Editorial Administrators review pending post and user safety reports in the Admin Moderation Queue. Depending on severity and context, admins may dismiss unfounded reports, flag or remove offending posts, revoke privileges, or suspend/terminate accounts.
    """.trimIndent()
}

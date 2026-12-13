package com.example.data.legal

object LegalVersions {
    const val TERMS_VERSION = "2026.11.1"
    const val PRIVACY_VERSION = "2026.11.1"
    const val GUIDELINES_VERSION = "2026.11.1"
    const val EFFECTIVE_DATE = "November 19, 2026"
    const val CONTACT_EMAIL = "jagruti.emagazine@gmail.com"
    const val WEBSITE_URL = "https://jagrutipatrika.in"
    const val ACCOUNT_DELETION_URL = "https://jagrutipatrika.in/p/account-deletion.html"
}

data class LegalSection(
    val title: String,
    val body: String
)

data class FaqItem(
    val question: String,
    val answer: String
)

object LegalDocuments {

    val termsSections: List<LegalSection> = listOf(
        LegalSection(
            title = "2.1 Nature of Jagruti Patrika",
            body = "Jagruti Patrika (ଜାଗୃତି ପତ୍ରିକା) is a literary community and digital magazine publishing platform dedicated to Odia, English, and bilingual poetry, short stories, articles, reflections, and static photo essays. The platform strictly prohibits video uploads, reels, animated GIFs, audio/document attachments in private messages, and non-literary spam."
        ),
        LegalSection(
            title = "2.2 Eligibility & Account Responsibility",
            body = "You must be at least 13 years of age (or the minimum digital consent age applicable in your jurisdiction) to create or use an account. You sign in using your verified Google Account via Android Credential Manager. You are solely responsible for maintaining the security of your Google Account and for all activity conducted under your Jagruti Patrika author profile."
        ),
        LegalSection(
            title = "2.3 User-Generated Content Ownership & License",
            body = "You retain full copyright and moral ownership of the original poems, stories, essays, comments, and photographs you publish on Jagruti Patrika. By publishing content on the platform, you grant Jagruti Patrika a non-exclusive, worldwide, royalty-free, revocable (upon deletion) license to host, display, format, distribute, and feature your published works within the application and official Jagruti Patrika editorial channels with attribution to your author name and handle."
        ),
        LegalSection(
            title = "2.4 Plagiarism & Copyright Policy",
            body = "You warrant that every literary work, quote, image, and comment you submit is either your original creation or published with documented permission from the copyright holder. Plagiarism, unauthorized reproduction, or uncredited copying of another author's work is strictly prohibited and may result in immediate content removal, verification revocation, or account suspension/ban."
        ),
        LegalSection(
            title = "2.5 Community Conduct Rules",
            body = "All members must treat fellow writers, readers, and moderators with dignity. Harassment, bullying, hate speech, caste/religious/gender slurs, threats of violence, sexually explicit content, impersonation, unsolicited commercial promotion, and misinformation are strictly forbidden across posts, comments, profiles, and private correspondence."
        ),
        LegalSection(
            title = "2.6 Private Author-to-Author Messaging",
            body = "Jagruti Patrika offers 1-to-1 text-only messaging between registered authors. Media, file, audio, and video attachments are permanently disabled. Private messages are transmitted over TLS/HTTPS and stored in Cloud Firestore with access restricted strictly to the two conversation participants. However, private messages are NOT end-to-end encrypted (E2EE) so that authorized moderators may investigate abuse reports submitted by a participant."
        ),
        LegalSection(
            title = "2.7 Moderation, Content Removal, Suspension & Termination",
            body = "Jagruti Patrika editorial administrators reserve the right to review user reports, remove or flag violating publications or comments, issue formal warnings, restrict publishing/messaging privileges, or temporarily suspend or permanently ban accounts that violate these Terms or Community Guidelines. Users affected by moderation actions may submit an appeal through the in-app Appeals workflow."
        ),
        LegalSection(
            title = "2.8 Admin, Moderator & Verification Authority",
            body = "Authorized Admins and Moderators enforce editorial standards, manage official announcements, verify author identity badges (Verified Author Blue Tick), and maintain moderation audit logs. Admin actions are logged for accountability and may be reviewed or reversed by Primary Editorial Administration."
        ),
        LegalSection(
            title = "2.9 Disclaimer of Warranties",
            body = "Jagruti Patrika is provided on an \"as is\" and \"as available\" basis without warranties of any kind, whether express or implied, including uninterrupted availability, error-free operation, or preservation against network outages."
        ),
        LegalSection(
            title = "2.10 Limitation of Liability",
            body = "To the maximum extent permitted by applicable law, Jagruti Patrika, its editors, maintainers, and contributors shall not be liable for any indirect, incidental, consequential, or punitive damages, or loss of data arising out of user-generated content, third-party conduct, or service interruptions."
        ),
        LegalSection(
            title = "2.11 Governing Law & Jurisdiction",
            body = "These Terms & Conditions are governed by and construed in accordance with the laws of India, including the Information Technology Act, 2000 and applicable digital data protection laws, with courts in Odisha, India having jurisdiction over any disputes not resolved amicably."
        ),
        LegalSection(
            title = "2.12 Changes to Terms & Contact",
            body = "We may update these Terms from time to time. When material updates are published, a new policy version will be assigned and users will be prompted to review and accept the updated Terms before continuing. For questions, copyright notices, or legal inquiries, contact ${LegalVersions.CONTACT_EMAIL} or visit ${LegalVersions.WEBSITE_URL}."
        )
    )

    val privacySections: List<LegalSection> = listOf(
        LegalSection(
            title = "1. Purpose & Scope",
            body = "This Privacy Policy explains how Jagruti Patrika collects, uses, stores, protects, and deletes information when you use the Jagruti Patrika Android application and related editorial services (${LegalVersions.WEBSITE_URL})."
        ),
        LegalSection(
            title = "2. Data Controller & Contact",
            body = "Platform: Jagruti Patrika Editorial Team\nWebsite: ${LegalVersions.WEBSITE_URL}\nOfficial Support & Privacy Email: ${LegalVersions.CONTACT_EMAIL}"
        ),
        LegalSection(
            title = "3. Information You Provide During Sign-In",
            body = "Jagruti Patrika uses Google Sign-In via Android Credential Manager and Firebase Authentication. When you sign in, we receive your Firebase User ID (UID), display name, email verification status, email address, and Google profile photo URL (if present and permitted)."
        ),
        LegalSection(
            title = "4. Author Profile Information",
            body = "We store your public literary profile in Cloud Firestore (/authors/{uid}), including display name, optional Odia pen name, handle, literary role, short biography, city/location, profile photo URL, follower/following/works counts, and verification badge status."
        ),
        LegalSection(
            title = "5. Isolated Private Account Metadata",
            body = "Your email address is stored separately in an owner-only Firestore subcollection (/users/{uid}/private/info) and is never displayed publicly on your author profile or directory card."
        ),
        LegalSection(
            title = "6. User-Generated Literary Content",
            body = "Poems, short stories, articles, text posts, static photo essays (compressed JPEG base64 inside post documents), and discussion comments you publish are stored in Cloud Firestore and visible to signed-in community members."
        ),
        LegalSection(
            title = "7. Profile Pictures & Media Storage",
            body = "When you upload a custom profile picture using the zero-permission Android Photo Picker, the cropped JPEG image is uploaded to Firebase Storage under /profile_pictures/{uid}/ and its HTTPS download URL is saved in your author profile. We do NOT request broad storage permissions."
        ),
        LegalSection(
            title = "8. Private Author Messaging Data",
            body = "One-to-one text messages and conversation metadata (participant names, handles, unread counters, read receipts, timestamps) are stored in Cloud Firestore under /conversations/{conversationId}. Only the two conversation participants can read or query messages. Private messages are encrypted in transit and at rest by Google Cloud, but are NOT end-to-end encrypted so reported abuse can be reviewed."
        ),
        LegalSection(
            title = "9. Followers, Bookmarks, Recently Viewed & Blocks",
            body = "Your follow connections, bookmarked reading list, recently viewed works history, and blocked user list are stored in Cloud Firestore under your user scope to synchronize your reading experience across logins."
        ),
        LegalSection(
            title = "10. Push Notifications & Device Identifiers",
            body = "If you enable notifications and grant Android POST_NOTIFICATIONS permission, we collect a Firebase Cloud Messaging (FCM) device registration token, an app-scoped random device ID, platform identifier (android), and device model label under /users/{uid}/devices/{deviceId} to deliver official Jagruti Patrika Admin announcements. Tokens are removed on sign-out or account deletion."
        ),
        LegalSection(
            title = "11. Consent & Policy Audit Records",
            body = "When you accept the Terms & Conditions, Privacy Policy, and Community Guidelines, we record your accepted policy versions and server timestamps under /users/{uid}/consents and /users/{uid}/consentHistory to demonstrate legal consent compliance."
        ),
        LegalSection(
            title = "12. Reports, Moderation & Appeals Data",
            body = "When you submit a report against a post, comment, author, or private message, or submit a moderation appeal or support request, we collect your reporter UID, target ID, selected category, optional explanation, moderation review notes, and audit timestamps."
        ),
        LegalSection(
            title = "13. How We Use Information",
            body = "We use your information strictly to: (a) authenticate your account and create your author profile; (b) publish and display literary works, comments, and appreciation counts; (c) enable follow connections and 1-to-1 text chat; (d) deliver Admin notices and announcements according to your notification preferences; (e) prevent plagiarism, spam, harassment, and abuse; and (f) respond to support and deletion requests."
        ),
        LegalSection(
            title = "14. No Advertising Tracking & No Sale of Data",
            body = "Jagruti Patrika does NOT include third-party advertising SDKs, does NOT track users across third-party apps or websites, and NEVER sells, rents, or trades your personal information."
        ),
        LegalSection(
            title = "15. Third-Party Infrastructure Processors",
            body = "Our backend runs on Google Firebase services (Firebase Authentication, Cloud Firestore, Firebase Storage, Firebase Cloud Messaging, and Cloud Functions). These processors handle data under Google Cloud security and privacy standards solely to operate the application."
        ),
        LegalSection(
            title = "16. Data Sharing & Legal Disclosure",
            body = "Public author profiles and published works are visible to signed-in app users. Private data (email, FCM tokens, consent history, bookmarks, blocked users, and private chats) is never shared publicly. We may disclose limited information only if required by valid legal process or to investigate severe safety threats."
        ),
        LegalSection(
            title = "17. Security Safeguards",
            body = "All client-server communication uses HTTPS/TLS encryption. Access to every Firestore collection and Firebase Storage path is governed by strict server-side Security Rules enforcing authentication, ownership validation, block checks, and role-based admin verification."
        ),
        LegalSection(
            title = "18. Data Retention Policy",
            body = "Active account data is retained while your account remains open. Device FCM tokens are removed on sign-out or account deletion. Moderation audit logs, abuse resolution records, and legal consent timestamps may be retained in minimal form after account deletion where required for safety, copyright dispute resolution, or Indian legal compliance."
        ),
        LegalSection(
            title = "19. Account Deletion & Erasure Rights",
            body = "You can permanently delete your account inside the app via Profile → Settings → Account → Delete My Account (with Google re-authentication) or request deletion online via ${LegalVersions.ACCOUNT_DELETION_URL}. Upon deletion, your Firebase Auth account, private metadata, profile photo, device tokens, notification preferences, bookmarks, recently viewed list, and profile document are erased."
        ),
        LegalSection(
            title = "20. Children's Privacy",
            body = "Jagruti Patrika is not directed to children under 13 years of age. We do not knowingly collect personal information from children under 13. If you believe a minor under 13 has created an account, please contact ${LegalVersions.CONTACT_EMAIL} for immediate removal."
        ),
        LegalSection(
            title = "21. Notification & Privacy Controls",
            body = "You have granular control over push notification categories (Admin announcements, new publications, events, competitions, messaging, and follows) and can withdraw consent or block any author at any time."
        ),
        LegalSection(
            title = "22. International Data Processing",
            body = "Your data may be processed on Google Cloud / Firebase servers (such as us-central1 or Asia regions) with appropriate technical and organizational safeguards."
        ),
        LegalSection(
            title = "23. Policy Version & Revision History",
            body = "Current Version: ${LegalVersions.PRIVACY_VERSION} (Effective ${LegalVersions.EFFECTIVE_DATE}).\n• v2026.11.1: Added mandatory onboarding consent ledger, expanded reporting/appeals disclosures, granular notification controls, recently viewed tracking, and in-app/web account deletion documentation."
        ),
        LegalSection(
            title = "24. How to Contact Us",
            body = "For privacy questions, data access/deletion inquiries, or copyright takedown notices, email ${LegalVersions.CONTACT_EMAIL} or use Settings → Help & Support inside the app."
        )
    )

    val guidelinesSections: List<LegalSection> = listOf(
        LegalSection(
            title = "1. Literature-First Sanctuary",
            body = "Jagruti Patrika exists to nurture Odia, English, and bilingual literature. Keep all posts focused on poetry, short stories, essays, cultural chronicles, book reviews, and static literary photography."
        ),
        LegalSection(
            title = "2. Originality & Attribution",
            body = "Publish only works you authored yourself or have clear permission to share. Always credit translators, co-authors, or quoted literary masters accurately."
        ),
        LegalSection(
            title = "3. Respectful Criticism & Kindness",
            body = "Engage thoughtfully in ସାହିତ୍ୟ ଆଲୋଚନା (Literary Discussion). Critique ideas and craft constructively—never attack authors personally."
        ),
        LegalSection(
            title = "4. Zero Tolerance for Abuse & Harmful Content",
            body = "Harassment, hate speech, threats, sexually explicit content, impersonation, scams, and repeated spam are strictly prohibited and lead to content removal and account restriction or permanent ban."
        ),
        LegalSection(
            title = "5. Private Messaging Etiquette",
            body = "Use 1-to-1 messaging for respectful literary collaboration. You may block or report any sender immediately if their behavior becomes inappropriate."
        ),
        LegalSection(
            title = "6. Reporting & Appeals",
            body = "If you witness a violation, use the Report option on any post, comment, author profile, or message. If your own content or account is moderated and you believe it was an error, you may submit a transparent Appeal for Admin review."
        )
    )

    val faqItems: List<FaqItem> = listOf(
        FaqItem(
            question = "How do I publish a poem, story, or article?",
            answer = "Tap the Write tab (or the + button on Feed), choose your literary format (Poetry, Story, Article, or Text Post), select Odia, Bilingual, or English, add your title and literary text with up to 5 tags, and tap Publish."
        ),
        FaqItem(
            question = "Why are images, videos, and GIFs not allowed in posts?",
            answer = "Jagruti Patrika is designed as a calm, distraction-free reading and writing sanctuary dedicated exclusively to Odia & English literary text. Image attachments are permitted only for your author profile photograph."
        ),
        FaqItem(
            question = "How do I upload, crop, or remove my profile picture?",
            answer = "Open Profile, tap your avatar or 'Upload Custom Photo' to pick an image via the zero-permission Android Photo Picker, adjust the square crop, and save. You can also sync your Google photo or tap Remove at any time."
        ),
        FaqItem(
            question = "How does the Verified Author Blue Tick work?",
            answer = "Verified Author badges are granted exclusively by authorized Jagruti Patrika Editorial Admins to recognized writers and organizations. Tapping any blue tick confirms 'Verified Author – Jagruti Patrika'."
        ),
        FaqItem(
            question = "How do I report an inappropriate post, comment, profile, or message?",
            answer = "Tap the flag icon on any post, comment, author profile, or private message, choose one of the 10 standardized safety/copyright reasons, optionally add context, and submit. Duplicate pending reports on the same item are prevented automatically."
        ),
        FaqItem(
            question = "What happens when I block an author?",
            answer = "Blocking prevents that author from starting new private chats with you, sending you messages, or following your account. Existing chat history remains intact for your reference until you delete your account."
        ),
        FaqItem(
            question = "How can I appeal a moderation warning or post removal?",
            answer = "Open Settings → Account & Moderation Status (or the Appeals banner shown on restricted accounts) to submit a clear explanation. Editorial Admins review appeals with a logged decision reason."
        ),
        FaqItem(
            question = "Can I pause push alerts without missing Admin notices?",
            answer = "Yes. Go to Settings → Notification Preferences to toggle master push alerts or specific categories (Announcements, Publications, Events, Competitions, Messages, Follows). All official notices stay visible in your In-App Notification Centre."
        ),
        FaqItem(
            question = "Are private messages end-to-end encrypted?",
            answer = "Messages are encrypted in transit and protected by strict participant-only security rules, but they are not end-to-end encrypted so moderators can investigate harassment or safety reports if needed."
        ),
        FaqItem(
            question = "How do I permanently delete my Jagruti Patrika account?",
            answer = "Go to Profile → Settings → Account → Delete My Account, review the data deletion summary, confirm with Google re-authentication, and submit. You can also initiate deletion at ${LegalVersions.ACCOUNT_DELETION_URL}."
        )
    )
}

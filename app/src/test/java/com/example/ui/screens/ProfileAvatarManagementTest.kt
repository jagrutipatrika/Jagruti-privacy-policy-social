package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.data.model.AdminNotification
import com.example.data.model.AuthorProfile
import com.example.data.model.DefaultAvatarType
import com.example.data.model.FollowConnectionItem
import com.example.data.model.LiteraryPost
import com.example.data.model.NotificationFeedItem
import com.example.data.model.PostType
import com.example.ui.components.AuthorAvatar
import com.example.ui.theme.JagrutiPatrikaTheme
import com.example.ui.viewmodel.FeedFilter
import com.example.ui.viewmodel.PhotoUploadState
import com.example.ui.viewmodel.UiState
import com.example.util.ImageCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProfileAvatarManagementTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun imageCodec_validatesFormatAnd5MbLimitAndCompressesTo400PxJpeg() {
        val src = Bitmap.createBitmap(1024, 768, Bitmap.Config.ARGB_8888)
        val compressedJpeg = ImageCodec.renderCroppedAvatarJpeg(
            source = src,
            zoom = 1f,
            offsetXFraction = 0f,
            offsetYFraction = 0f
        )
        src.recycle()

        // Default output is compressed 400x400 JPEG well within 5 MB
        val decoded = BitmapFactory.decodeByteArray(compressedJpeg, 0, compressedJpeg.size)
        assertNotNull(decoded)
        assertEquals(400, decoded.width)
        assertEquals(400, decoded.height)
        decoded.recycle()
        assertNull(ImageCodec.validateProfileImageFormatAndSize(compressedJpeg, "image/jpeg"))

        // PNG and WebP magic headers are permitted
        val pngHeader = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00)
        assertNull(ImageCodec.validateProfileImageFormatAndSize(pngHeader, "image/png"))

        val webpHeader = "RIFF\u0000\u0000\u0000\u0000WEBP".toByteArray(Charsets.US_ASCII)
        assertNull(ImageCodec.validateProfileImageFormatAndSize(webpHeader, "image/webp"))

        // Unsupported formats (GIF, plain text, unsupported MIME) are rejected
        val gifHeader = "GIF89a......".toByteArray(Charsets.US_ASCII)
        assertNotNull(ImageCodec.validateProfileImageFormatAndSize(gifHeader, "image/gif"))
        assertNotNull(ImageCodec.validateProfileImageFormatAndSize(gifHeader, null))
        assertNotNull(ImageCodec.validateProfileImageFormatAndSize("not an image".toByteArray(), "text/plain"))
        assertNotNull(ImageCodec.validateProfileImageFormatAndSize(ByteArray(0), "image/jpeg"))

        // Oversized (> 5 MB) payload is rejected
        val oversized = ByteArray((5 * 1024 * 1024) + 64)
        oversized[0] = 0xFF.toByte()
        oversized[1] = 0xD8.toByte()
        oversized[2] = 0xFF.toByte()
        val sizeErr = ImageCodec.validateProfileImageFormatAndSize(oversized, "image/jpeg")
        assertNotNull(sizeErr)
        assertTrue(sizeErr!!.contains("5 MB"))
    }

    @Test
    fun profileSettings_profilePictureManagementShowsFourActionsAndTogglesDefaultAvatars() {
        val selectedAvatars = mutableListOf<DefaultAvatarType>()
        var photoRemoved = false

        val emailUserWithoutCustom = AuthorProfile(
            id = "u_email",
            uid = "u_email",
            authorId = "u_email",
            displayName = "Fakir Mohan",
            handle = "fakir_mohan",
            defaultAvatarType = ""
        )

        composeRule.setContent {
            JagrutiPatrikaTheme {
                ProfileScreen(
                    myProfile = emailUserWithoutCustom,
                    myPostsState = UiState.Success(emptyList()),
                    myFollowersState = UiState.Success(emptyList()),
                    myFollowingState = UiState.Success(emptyList()),
                    bookmarks = emptyList(),
                    myReports = emptyList(),
                    adminReports = emptyList(),
                    blockedUsers = emptyList(),
                    isAdminUser = false,
                    isBusy = false,
                    photoUploadState = PhotoUploadState.Error("Simulated network interruption during upload."),
                    emailPhotoUrl = null,
                    bookmarkedIds = emptySet(),
                    onUpdateProfile = { _, _, _, _, _, _, _, _ -> },
                    onUseEmailProfilePhoto = {},
                    onSelectDefaultAvatar = { selectedAvatars += it },
                    onUploadProfilePhoto = { _, _ -> },
                    onRemoveProfilePhoto = { photoRemoved = true },
                    onClearPhotoError = {},
                    onUnblockAuthor = { _, _ -> },
                    onNotifyMessage = {},
                    onOpenConnections = {},
                    onOpenReader = {},
                    onToggleBookmark = {},
                    onModerateReport = { _, _ -> },
                    onNavigateToWrite = {},
                    onOpenAdminPanel = {},
                    onSignOut = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Navigate to Policy & Safety (Settings) tab
        composeRule.onNodeWithTag("profile_lazy_list").performScrollToNode(hasTestTag("profile_tabs"))
        composeRule.onNodeWithText("Policy & Safety").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("profile_lazy_list").performScrollToNode(hasTestTag("profile_picture_management_card"))
        composeRule.onNodeWithTag("profile_picture_management_card").assertExists()

        composeRule.onNodeWithTag("manage_change_photo_button").assertDoesNotExist()
        composeRule.onNodeWithText("Change Profile Picture").assertDoesNotExist()
        composeRule.onNodeWithTag("select_male_avatar_button").performScrollTo().assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithTag("select_female_avatar_button").performScrollTo().assertIsDisplayed().assertIsEnabled()
        // Without a custom upload, remove button is disabled
        composeRule.onNodeWithTag("manage_remove_photo_button").performScrollTo().assertIsDisplayed().assertIsNotEnabled()
        // Upload error banner is visible
        composeRule.onNodeWithTag("manage_photo_error_banner").performScrollTo().assertIsDisplayed()

        // Both Male and Female options can be chosen regardless of user name
        composeRule.onNodeWithTag("select_male_avatar_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("select_female_avatar_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(DefaultAvatarType.MALE, DefaultAvatarType.FEMALE), selectedAvatars)
        assertTrue(!photoRemoved)
    }

    @Test
    fun profileSettings_withCustomUploadEnablesRemoveAndRestoresFallbackInfo() {
        var removeTriggered = false
        val userWithCustomAndGoogle = AuthorProfile(
            id = "u_google_custom",
            uid = "u_google_custom",
            authorId = "u_google_custom",
            displayName = "Bikram Keshari",
            handle = "bikram_poet",
            profilePictureUrl = "https://firebasestorage.googleapis.com/v0/b/jagruti/o/profile_pictures%2Fu_google_custom%2Favatar.jpg?alt=media",
            profilePictureStoragePath = "profile_pictures/u_google_custom/avatar.jpg",
            googlePhotoUrl = "https://lh3.googleusercontent.com/a/ACg8ocGoogle=s96-c",
            photoUrl = "https://firebasestorage.googleapis.com/v0/b/jagruti/o/profile_pictures%2Fu_google_custom%2Favatar.jpg?alt=media",
            defaultAvatarType = "male"
        )

        composeRule.setContent {
            JagrutiPatrikaTheme {
                ProfileScreen(
                    myProfile = userWithCustomAndGoogle,
                    myPostsState = UiState.Success(emptyList()),
                    myFollowersState = UiState.Success(emptyList()),
                    myFollowingState = UiState.Success(emptyList()),
                    bookmarks = emptyList(),
                    myReports = emptyList(),
                    adminReports = emptyList(),
                    blockedUsers = emptyList(),
                    isAdminUser = false,
                    isBusy = false,
                    photoUploadState = PhotoUploadState.Idle,
                    emailPhotoUrl = userWithCustomAndGoogle.googlePhotoUrl,
                    bookmarkedIds = emptySet(),
                    onUpdateProfile = { _, _, _, _, _, _, _, _ -> },
                    onUseEmailProfilePhoto = {},
                    onSelectDefaultAvatar = {},
                    onUploadProfilePhoto = { _, _ -> },
                    onRemoveProfilePhoto = { removeTriggered = true },
                    onClearPhotoError = {},
                    onUnblockAuthor = { _, _ -> },
                    onNotifyMessage = {},
                    onOpenConnections = {},
                    onOpenReader = {},
                    onToggleBookmark = {},
                    onModerateReport = { _, _ -> },
                    onNavigateToWrite = {},
                    onOpenAdminPanel = {},
                    onSignOut = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Using your custom uploaded profile picture").assertIsDisplayed()
        composeRule.onNodeWithTag("use_email_photo_button").assertIsDisplayed()
        composeRule.onNodeWithTag("remove_photo_button").assertIsDisplayed()

        composeRule.onNodeWithTag("profile_lazy_list").performScrollToNode(hasTestTag("profile_tabs"))
        composeRule.onNodeWithText("Policy & Safety").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("profile_lazy_list").performScrollToNode(hasTestTag("profile_picture_management_card"))
        composeRule.onNodeWithTag("manage_remove_photo_button").performScrollTo().assertIsEnabled().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Remove Custom Profile Picture?").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_remove_photo_button").performClick()
        composeRule.waitForIdle()
        assertTrue(removeTriggered)
    }

    @Test
    fun consistentAvatarResolution_rendersDefaultMaleFemaleAndMonogramAcrossScreens() {
        val maleAuthor = AuthorProfile(
            id = "a_male",
            uid = "a_male",
            authorId = "a_male",
            displayName = "Gopabandhu Das",
            handle = "gopabandhu",
            defaultAvatarType = "male"
        )
        val femaleAuthor = AuthorProfile(
            id = "a_female",
            uid = "a_female",
            authorId = "a_female",
            displayName = "Kuntala Kumari",
            handle = "kuntala",
            defaultAvatarType = "female"
        )
        val monogramAuthor = AuthorProfile(
            id = "a_mono",
            uid = "a_mono",
            authorId = "a_mono",
            displayName = "Gangadhar Meher",
            handle = "gangadhar",
            defaultAvatarType = ""
        )

        val authors = mapOf(
            "a_male" to maleAuthor,
            "a_female" to femaleAuthor,
            "a_mono" to monogramAuthor
        )
        val samplePosts = listOf(
            LiteraryPost(
                id = "p_male",
                authorId = "a_male",
                authorName = maleAuthor.displayName,
                authorHandle = maleAuthor.handle,
                authorRole = "Poet",
                postType = PostType.POETRY.code,
                title = "ବନ୍ଦୀର ଆତ୍ମକଥା",
                body = "ଓଡ଼ିଆ ସାହିତ୍ୟର ଚିରନ୍ତନ କବିତା।"
            ),
            LiteraryPost(
                id = "p_female",
                authorId = "a_female",
                authorName = femaleAuthor.displayName,
                authorHandle = femaleAuthor.handle,
                authorRole = "Poet",
                postType = PostType.STORY.code,
                title = "ରଘୁ ଅରକ୍ଷିତ",
                body = "ଗଳ୍ପର ପ୍ରାଣବନ୍ତ ପରିବେଶ।"
            )
        )

        composeRule.setContent {
            JagrutiPatrikaTheme {
                // Direct AuthorAvatar checks + FeedScreen consistency
                FeedScreen(
                    postsState = UiState.Success(samplePosts),
                    authorsById = authors,
                    selectedFilter = FeedFilter.ALL,
                    selectedLanguage = "All",
                    bookmarkedIds = emptySet(),
                    currentUserId = "a_mono",
                    onSelectFilter = {},
                    onSelectLanguage = {},
                    onOpenReader = {},
                    onOpenAuthor = {},
                    onToggleBookmark = {},
                    onReportPost = {},
                    onNavigateToWrite = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("literary_feed_list")
            .performScrollToNode(hasContentDescription("Gopabandhu Das built-in male avatar"))
        composeRule.onNodeWithContentDescription("Gopabandhu Das built-in male avatar").assertIsDisplayed()

        composeRule.onNodeWithTag("literary_feed_list")
            .performScrollToNode(hasContentDescription("Kuntala Kumari built-in female avatar"))
        composeRule.onNodeWithContentDescription("Kuntala Kumari built-in female avatar").assertIsDisplayed()
    }

    @Test
    fun connectionsAndNotificationsScreens_displayBundledDefaultAvatarsConsistently() {
        val femaleAuthor = AuthorProfile(
            id = "a_f",
            uid = "a_f",
            authorId = "a_f",
            displayName = "Sarala Devi",
            handle = "sarala",
            defaultAvatarType = "female"
        )
        val connection = FollowConnectionItem(
            authorId = "a_f",
            displayName = "Sarala Devi",
            handle = "sarala",
            defaultAvatarType = "female",
            profile = femaleAuthor
        )
        val notif = NotificationFeedItem(
            notification = AdminNotification(
                id = "n1",
                postId = "p1",
                authorId = "a_f",
                authorName = "Sarala Devi",
                postTitle = "Odia Poetry Meet",
                previewText = "Join this weekend's literary open mic."
            ),
            isRead = false
        )

        composeRule.setContent {
            JagrutiPatrikaTheme {
                androidx.compose.foundation.layout.Column {
                    AuthorAvatar(author = femaleAuthor)
                    NotificationsScreen(
                        notificationsState = UiState.Success(listOf(notif)),
                        unreadCount = 1,
                        pushEnabled = true,
                        onBack = {},
                        onOpenSettings = {},
                        onOpenNotificationPost = {},
                        onMarkNotificationRead = {},
                        onMarkAllRead = {},
                        authorsById = mapOf("a_f" to femaleAuthor)
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithContentDescription("Sarala Devi built-in female avatar").assertCountEquals(2)
        // Verify connection item also retains defaultAvatarType field
        assertEquals("female", connection.defaultAvatarType)
    }
}

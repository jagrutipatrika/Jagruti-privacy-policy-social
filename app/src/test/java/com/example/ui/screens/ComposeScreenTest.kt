package com.example.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextInput
import com.example.data.model.PostType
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
class ComposeScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun composeScreen_hidesAllImageAndPhotoUploadControls_andValidatesTextOnlyPosts() {
        val messages = mutableListOf<String>()
        val published = mutableListOf<List<Any>>()

        composeRule.setContent {
            JagrutiPatrikaTheme {
                ComposeScreen(
                    isBusy = false,
                    isAdminUser = false,
                    onShowMessage = { messages += it },
                    onPublish = { postType, category, language, title, body, tagsRaw, notifyAllAuthors ->
                        published += listOf(postType, category, language, title, body, tagsRaw, notifyAllAuthors)
                    }
                )
            }
        }
        composeRule.waitForIdle()

        // No Gallery, Camera, Attach Photo button, or Photo Essay format chip
        composeRule.onNodeWithTag("pick_static_photo_button").assertDoesNotExist()
        composeRule.onNodeWithTag("format_chip_photo").assertDoesNotExist()
        composeRule.onNodeWithText("Attach Static Photo", substring = true, ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("Photo Essay", substring = true, ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("Gallery", substring = true, ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("Camera", substring = true, ignoreCase = true).assertDoesNotExist()

        // Only text-based literary formats exist
        composeRule.onNodeWithTag("compose_lazy_column").performScrollToKey("format_selector")
        composeRule.onNodeWithTag("format_chip_poetry").assertIsDisplayed()
        composeRule.onNodeWithTag("format_chip_story").assertIsDisplayed()
        composeRule.onNodeWithTag("format_chip_article").assertIsDisplayed()
        composeRule.onNodeWithTag("format_chip_text").assertIsDisplayed()

        // Cannot submit blank poem
        composeRule.onNodeWithTag("compose_lazy_column").performScrollToKey("publish_footer")
        composeRule.onNodeWithTag("publish_work_button").performClick()
        composeRule.waitForIdle()
        assertTrue(published.isEmpty())
        assertTrue(messages.any { it.contains("title", ignoreCase = true) })

        // Cannot submit poem with title but blank body
        composeRule.onNodeWithTag("compose_lazy_column").performScrollToKey("editor")
        composeRule.onNodeWithTag("compose_title_input").performTextInput("ମହାନଦୀ କବିତା")
        composeRule.onNodeWithTag("compose_lazy_column").performScrollToKey("publish_footer")
        composeRule.onNodeWithTag("publish_work_button").performClick()
        composeRule.waitForIdle()
        assertTrue(published.isEmpty())
        assertTrue(messages.any { it.contains("literary text", ignoreCase = true) })

        // Valid poetry submission works
        composeRule.onNodeWithTag("compose_lazy_column").performScrollToKey("editor")
        composeRule.onNodeWithTag("compose_body_input").performTextInput("ଶୀତ ସକାଳେ ନୀଳ ନଦୀ କୂଳେ।")
        composeRule.onNodeWithTag("compose_lazy_column").performScrollToKey("publish_footer")
        composeRule.onNodeWithTag("publish_work_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, published.size)
        assertEquals(PostType.POETRY.code, published.first()[0])

        // Switch to Story and Article and confirm they submit cleanly without images
        composeRule.onNodeWithTag("compose_lazy_column").performScrollToKey("format_selector")
        composeRule.onNodeWithTag("format_chip_story").performClick()
        composeRule.onNodeWithTag("compose_lazy_column").performScrollToKey("publish_footer")
        composeRule.onNodeWithTag("publish_work_button").performClick()
        composeRule.waitForIdle()
        assertEquals(2, published.size)
        assertEquals(PostType.STORY.code, published[1][0])

        composeRule.onNodeWithTag("compose_lazy_column").performScrollToKey("format_selector")
        composeRule.onNodeWithTag("format_chip_article").performClick()
        composeRule.onNodeWithTag("compose_lazy_column").performScrollToKey("publish_footer")
        composeRule.onNodeWithTag("publish_work_button").performClick()
        composeRule.waitForIdle()
        assertEquals(3, published.size)
        assertEquals(PostType.ARTICLE.code, published[2][0])
    }
}

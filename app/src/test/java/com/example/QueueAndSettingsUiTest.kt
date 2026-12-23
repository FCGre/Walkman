package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.example.model.AudioTrack
import com.example.ui.components.CyberSettingsButton
import com.example.ui.screens.QueueScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class QueueAndSettingsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleTrack(id: String, title: String, artist: String) = AudioTrack(
        id = id,
        title = title,
        artist = artist,
        album = "Midnight Tape",
        uri = "content://media/$id",
        durationMs = 215_000L,
        formatLabel = "FLAC",
        sampleRateHz = 96_000,
        bitDepth = 24,
        bitrateKbps = 2400,
        isLossless = true
    )

    @Test
    fun cyberSettingsButton_hasMinimum48dpTargetAndHandlesClick() {
        var clicked = false
        composeRule.setContent {
            CyberSettingsButton(
                onClick = { clicked = true },
                testTag = "deck_open_settings_button"
            )
        }

        composeRule.onNodeWithTag("deck_open_settings_button")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertTrue(clicked)
    }

    @Test
    fun queueScreen_showsWideTitleArtistAndOverflowMenuActionsWork() {
        val t0 = sampleTrack("t0", "Midnight Analog Echoes", "The Analog Syndicate")
        val t1 = sampleTrack("t1", "Neon Highway Run", "Kuro Soundsystem")
        var moved: Pair<Int, Int>? = null
        var removedIndex: Int? = null
        var editedTrackId: String? = null

        composeRule.setContent {
            Box(modifier = Modifier.width(360.dp)) {
                QueueScreen(
                    queue = listOf(t0, t1),
                    currentTrackId = "t0",
                    isPlaying = true,
                    shuffleEnabled = false,
                    repeatMode = Player.REPEAT_MODE_ALL,
                    onJumpToTrack = {},
                    onMoveQueueItem = { from, to -> moved = from to to },
                    onRemoveFromQueue = { removedIndex = it },
                    onEditTrackTags = { editedTrackId = it.id },
                    onToggleShuffle = {},
                    onCycleRepeat = {}
                )
            }
        }

        // Title and artist nodes are rendered separately and comfortably wide on 360dp phones
        composeRule.onNodeWithText("MIDNIGHT ANALOG ECHOES").assertIsDisplayed()
        composeRule.onNodeWithText("The Analog Syndicate").assertIsDisplayed()

        // Overflow menu preserves Move Down, Edit Tags, and Remove actions
        composeRule.onNodeWithTag("queue_item_menu_0").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("queue_down_0").assertIsDisplayed().performClick()
        assertEquals(0 to 1, moved)

        composeRule.onNodeWithTag("queue_item_menu_0").performClick()
        composeRule.onNodeWithTag("queue_edit_tags_0").assertIsDisplayed().performClick()
        assertEquals("t0", editedTrackId)

        composeRule.onNodeWithTag("queue_item_menu_0").performClick()
        composeRule.onNodeWithTag("queue_remove_0").assertIsDisplayed().performClick()
        assertEquals(0, removedIndex)
    }
}

package com.mustafashakir.peek

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.mustafashakir.peek.data.instagram.*
import com.mustafashakir.peek.data.media.MediaDownloadPolicy
import com.mustafashakir.peek.ui.instagram.*
import com.mustafashakir.peek.ui.theme.PeekTheme
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class VistaPlaybackTest {
    @get:Rule val ui = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val library = VideoLibrary(context, null)
    private val video by lazy {
        val file = File(context.cacheDir, "short-playback.mp4")
        InstrumentationRegistry.getInstrumentation().context.assets.open(file.name).use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        Uri.fromFile(file).toString()
    }
    private val date = 1700000000L
    private fun history() = runBlocking { library.rankingHistory() }
    private fun reels(auto: Boolean) {
        val clips = listOf("first", "second").map { name ->
            Profile(name, "", emptyList(), "42", true) to
                FeedItem(name, "", name, true, video, postedAtSeconds = date)
        }
        ui.setContent {
            PeekTheme {
                CompositionLocalProvider(LocalPlaybackLibrary provides library) {
                    InstagramReelsScreen(clips, 0, false, false, emptySet(), emptySet(), emptySet(),
                        {}, {}, {}, {}, {}, {}, {}, {}, {}, mediaPolicy = MediaDownloadPolicy(autoPlayReels = auto))
                }
            }
        }
    }

    @Test fun visibleReelStartsAndAdvancesOnEnd() {
        reels(true)
        ui.waitUntil(20000) { history().any { it.owner == "second" } }
        val rows = history()
        assertTrue(rows.any { it.owner == "first" && it.completed })
        ui.onAllNodesWithText(postedTime(date)).onFirst().assertExists()
    }

    @Test fun autoplayOffRequiresInteractionAndSupportsPause() {
        reels(false)
        ui.waitUntil(10000) { ui.onAllNodesWithText("Tap to stream Reel").fetchSemanticsNodes().isNotEmpty() }
        assertTrue(history().isEmpty())
        ui.onNodeWithText("Tap to stream Reel").performClick()
        ui.waitUntil(12000) { history().isNotEmpty() }
        ui.onNodeWithText("Pause").performClick()
        ui.onNodeWithText("Resume Reel").assertIsDisplayed().performClick()
        ui.waitUntil(10000) { history().any { it.completed } }
        assertFalse(history().any { it.owner == "second" })
    }

    @Test fun videoStoryRendersAndAdvances() {
        val seen = java.util.concurrent.CopyOnWriteArrayList<String>()
        val stories = listOf("a", "b").map { "author" to Story(it, "", video, postedAtSeconds = date) }
        ui.setContent {
            PeekTheme {
                CompositionLocalProvider(LocalPlaybackLibrary provides library) {
                    InstagramStoryViewer("author", null, stories, emptyMap(), true, false, {}, {}, { seen.add(it) }, {})
                }
            }
        }
        ui.waitUntil(18000) { "author/b" in seen }
        assertTrue("author/a" in seen)
        ui.onAllNodesWithText(postedTime(date)).onFirst().assertExists()
    }
}

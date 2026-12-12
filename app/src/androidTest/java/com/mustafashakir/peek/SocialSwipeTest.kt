package com.mustafashakir.peek

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.mustafashakir.peek.data.instagram.*
import com.mustafashakir.peek.ui.home.SocialHome
import org.junit.Rule
import org.junit.Test

class SocialSwipeTest {
    @get:Rule val compose = createComposeRule()
    private fun show(storyOwner: String? = null) {
        compose.setContent {
            SocialHome(emptyList(), storyOwner, storyOwner, null, {}, {},
                loadProfile = { name ->
                    val post = FeedItem(name.replace(".", ""), "", name, true, "https://example.invalid/video")
                    Profile(name, "", listOf(post), "1", true)
                },
                loadStories = { listOf(Story("1", "", ""), Story("2", "", "")) })
        }
    }

    @Test fun swipeBetweenStories() {
        show("nasa")
        compose.onNodeWithText("@nasa · 1 /", substring = true).assertIsDisplayed()
        compose.onNode(hasScrollAction()).performTouchInput { swipeLeft() }
        compose.onNodeWithText("@nasa · 2 /", substring = true).assertIsDisplayed()
    }

    @Test fun swipeBetweenReels() {
        show()
        compose.onNodeWithText("Reels").performClick()
        compose.onNodeWithText("@behold.social · Open reel").assertIsDisplayed()
        compose.onNode(hasScrollAction()).performTouchInput { swipeUp() }
        compose.onNodeWithText("@nasa · Open reel").assertIsDisplayed()
    }
}

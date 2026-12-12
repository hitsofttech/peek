package com.mustafashakir.peek

import com.mustafashakir.peek.ui.navigation.*
import org.junit.Assert.*
import org.junit.Test

class InstagramDestinationTest {
    @Test fun ownerQualifiedReelUsesCanonicalViewer() {
        assertEquals(ViewerKey("https://www.instagram.com/reel/123_A-/"),
            instagramDestination("https://instagram.com/nasa/reels/123_A-/?igsh=sample"))
    }

    @Test fun shareRedirectAndHighlightsOpenPublicPages() {
        for (path in listOf("share/reel/ABC", "stories/highlights/12345")) {
            val url = "https://www.instagram.com/$path/"
            assertEquals(PublicPageKey(url), instagramDestination(url))
        }
    }

    @Test fun onlyInstagramHttpsLinksOpen() {
        assertNull(instagramDestination("https://www.instagram.com.example.org/p/ABC/"))
        assertNull(instagramDestination("http://www.instagram.com/p/ABC/"))
        assertEquals(StoriesKey("nasa", "123"), instagramDestination("https://instagram.com/stories/NASA/123/"))
    }
}

package com.mustafashakir.peek

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.mustafashakir.peek.data.instagram.*
import com.mustafashakir.peek.domain.model.*
import com.mustafashakir.peek.ui.mapper.UiImageMapper
import com.mustafashakir.peek.ui.mapper.ViewerUiMapper
import com.mustafashakir.peek.ui.navigation.ViewerKey
import com.mustafashakir.peek.ui.navigation.socialDestination
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

/** Android-only controlled checks. No test entries are written to the installed Vista library. */
class VistaLibraryTest {
    private fun reel(name: String, code: String) =
        Profile(name, "", emptyList(), "42", true) to FeedItem(code, "", "", true, "")

    @Test fun followedFirstAndWatchedLastWithinEachGroup() {
        val candidates = listOf(reel("outside", "s1"), reel("a", "a1"), reel("b", "b1"),
            reel("a", "a2"), reel("outside", "s2"), reel("a", "a2")) + FeaturedReels.entries
        val history = listOf(ReelRanking.History("a", "a1", 50), ReelRanking.History("outside", "s1", 40))
        fun ranked(only: Boolean) = ReelRanking.rank(candidates, setOf("a", "b"), emptySet(),
            emptySet(), history, only).map { it.second.code }
        assertEquals(listOf("a2", "b1", "a1"), ranked(true))
        assertEquals(listOf("a2", "b1", "a1", "s2", "s1"), ranked(false).take(5))
    }

    @Test fun likesAndSavesChangeCreatorOrderAndRotationPreventsFlooding() {
        val candidates = listOf(reel("a", "a1"), reel("a", "a2"), reel("b", "b1"), reel("b", "b2"))
        fun ranked(likes: Set<String>, saves: Set<String>) = ReelRanking.rank(
            candidates, setOf("a", "b"), likes, saves, emptyList(), true).map { it.second.code }
        assertEquals(listOf("a1", "b1", "a2", "b2"), ranked(emptySet(), emptySet()))
        assertEquals(listOf("b1", "a1", "b2", "a2"), ranked(setOf("b1"), emptySet()))
        assertEquals(listOf("a1", "b1", "a2", "b2"), ranked(setOf("b1"), setOf("a2")))
    }

    @Test fun carouselLinksKeepOriginalPositionsAndReopenAfterRefresh() = runBlocking {
        val payload = JSONObject("""{
            "username":"creator","id":"123","edge_owner_to_timeline_media":{"edges":[{"node":{
            "shortcode":"AbC","edge_sidecar_to_children":{"edges":[
                {"node":{"is_video":false}},{"node":{"is_video":true}},
                {"node":{"is_video":false}},{"node":{"video_url":"https://example.invalid/4.mp4"}}
            ]}}}]}}""")
        val profile = requireNotNull(payload.timeline("creator")).first
        val library = VideoLibrary(ApplicationProvider.getApplicationContext<Context>(), null)
        try {
            repeat(3) { library.index(listOf(profile to profile.items.single())) }
            val links = library.videos(false, "creator").first().map { it.url }.sorted()
            assertEquals(listOf("https://www.instagram.com/p/AbC/?img_index=2",
                "https://www.instagram.com/p/AbC/?img_index=4"), links)
            val media = (1..4).map { i ->
                InstagramMediaItem("$i", "https://example.invalid/$i.jpg", "",
                    if (i % 2 == 0) listOf(InstagramVideoVariant(1, "https://example.invalid/$i.mp4")) else emptyList())
            }
            val meta = InstagramMetadata("123", "AbC", "AbC", 0, 0, 0, "42", "creator",
                null, null, false, emptyList(), media)
            val thumb = MediaLocation.Remote(media.first().imageUrl)
            for ((index, link) in links.withIndex()) {
                val destination = socialDestination(link) as ViewerKey
                val content = LinkContent(destination.url, "carousel", LinkSource.Instagram, LinkKind.Post,
                    thumb, Media(thumb, ""), Author("creator", ""), 0, emptyList(), meta)
                val mapped = ViewerUiMapper(UiImageMapper()).map(content)
                assertEquals(2 * index + 1, mapped.initialMediaIndex)
                assertNotNull(mapped.mediaItems[mapped.initialMediaIndex].videoUrl)
            }
            assertTrue(library.videos(true, null).first().isEmpty())
            library.watched("creator", links[1], "carousel", "")
            assertEquals(links[1], library.videos(true, null).first().single().url)
            library.clearHistory("creator")
            assertTrue(library.videos(true, null).first().isEmpty())
            assertEquals(2, library.videos(false, null).first().size)
        } finally {
            library.close()
        }
    }

    @Test fun validateFacebookLinksAndRejectForeignOrigins() {
        assertNotNull(socialDestination("https://m.facebook.com/NASA/"))
        assertNull(socialDestination("https://www.facebook.com.evil.invalid/NASA/"))
        assertNull(socialDestination("https://evil.invalid@www.facebook.com/NASA/"))
        assertNull(socialDestination("http://facebook.com/NASA/"))
    }

    @Test fun timelineParserIncludesClipsConnectionAndLibraryImportsDiscoveredReels() = runBlocking {
        val userJson = JSONObject("""{
            "username":"creator","id":"99",
            "edge_owner_to_timeline_media":{"edges":[{"node":{"shortcode":"PhotoPost1","is_video":false,"display_url":"https://cdn.example.invalid/p1.jpg"}}]},
            "xdt_api__v1__clips__user__connection_v2":{"edges":[{"node":{"media":{"code":"ClipReel2","product_type":"clips","display_url":"https://cdn.example.invalid/r2.jpg"}}}]}
        }""")
        val parsed = requireNotNull(userJson.timeline("creator")).first
        assertEquals(listOf("PhotoPost1", "ClipReel2"), parsed.items.map { it.code })
        assertFalse(parsed.items[0].reel)
        assertTrue(parsed.items[1].reel)

        val library = VideoLibrary(ApplicationProvider.getApplicationContext<Context>(), null)
        try {
            val count = library.importDiscoveredMedia(
                listOf(
                    DiscoveredMediaLink(
                        code = "DiscoveredReel1",
                        canonicalUrl = "https://www.instagram.com/reel/DiscoveredReel1/",
                        ownerHint = "nasa",
                        isReel = true,
                        title = "Artemis launch",
                        thumbnailUrl = "https://cdn.example.invalid/artemis.jpg",
                    ),
                ),
            )
            assertEquals(1, count)
            val cached = library.cached(setOf("nasa"), emptySet())
            assertEquals(1, cached.size)
            assertEquals("DiscoveredReel1", cached.single().second.code)
            assertTrue(cached.single().second.reel)
        } finally {
            library.close()
        }
    }
}

package com.mustafashakir.peek

import com.mustafashakir.peek.data.facebook.FacebookPublicFeed
import com.mustafashakir.peek.data.facebook.FacebookStarterSpec
import com.mustafashakir.peek.data.instagram.CarouselVideo
import com.mustafashakir.peek.data.instagram.FeaturedReels
import com.mustafashakir.peek.data.instagram.FeedItem
import com.mustafashakir.peek.data.instagram.FollowedStoryBuilder
import com.mustafashakir.peek.data.instagram.Profile
import com.mustafashakir.peek.data.instagram.PublicProfileEmbed
import com.mustafashakir.peek.data.instagram.ReelRanking
import com.mustafashakir.peek.data.instagram.Story
import com.mustafashakir.peek.data.media.DownloadMediaType
import com.mustafashakir.peek.data.media.DownloadScope
import com.mustafashakir.peek.data.media.MediaDownloadPolicy
import com.mustafashakir.peek.data.media.SelectiveDownloadRequest
import com.mustafashakir.peek.domain.model.RemoteMediaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SelectiveDownloadAndFacebookTest {
    private val sampleRequests = listOf(
        SelectiveDownloadRequest("r1", "https://example.invalid/reel.mp4", RemoteMediaKind.Video, DownloadMediaType.REEL),
        SelectiveDownloadRequest("s1", "https://example.invalid/story.jpg", RemoteMediaKind.Image, DownloadMediaType.STORY),
    )

    @Test
    fun selectivePolicyFiltersReelsAndStoriesStrictly() {
        val reelsOnly = MediaDownloadPolicy(scope = DownloadScope.SELECTED_REELS_ONLY)
        val (allowedReels, blockedStories) = reelsOnly.filterAllowed(sampleRequests)
        assertEquals(listOf("r1"), allowedReels.map { it.id })
        assertEquals(listOf("s1"), blockedStories.map { it.id })
        assertTrue(reelsOnly.allows(DownloadMediaType.REEL))
        assertFalse(reelsOnly.allows(DownloadMediaType.STORY))

        val storiesOnly = MediaDownloadPolicy(scope = DownloadScope.SELECTED_STORIES_ONLY)
        val (allowedStories, blockedReels) = storiesOnly.filterAllowed(sampleRequests)
        assertEquals(listOf("s1"), allowedStories.map { it.id })
        assertEquals(listOf("r1"), blockedReels.map { it.id })

        val disabled = MediaDownloadPolicy(scope = DownloadScope.DISABLED)
        assertTrue(disabled.filterAllowed(sampleRequests).first.isEmpty())
        assertNotNull(disabled.blockedReason(DownloadMediaType.REEL, isWifiConnected = true))

        val wifiOnly = MediaDownloadPolicy(
            scope = DownloadScope.SELECTED_REELS_AND_STORIES,
            wifiOnlyDownloads = true,
        )
        assertNotNull(wifiOnly.blockedReason(DownloadMediaType.REEL, isWifiConnected = false))
        assertNull(wifiOnly.blockedReason(DownloadMediaType.REEL, isWifiConnected = true))
    }

    @Test
    fun parsesPublicFacebookOpenGraphAndDetectsLoginWalls() {
        val publicHtml = """
            <html><head>
            <meta property="og:title" content="NASA - National Aeronautics and Space Administration | Facebook" />
            <meta property="og:description" content="Explore the universe &amp; discover our home planet." />
            <meta property="og:image" content="https://example.invalid/nasa.jpg" />
            <meta property="og:url" content="https://www.facebook.com/NASA/" />
            </head></html>
        """.trimIndent()
        val parsed = FacebookPublicFeed.parseFacebookOpenGraphHtml(publicHtml, "https://www.facebook.com/NASA/", 200)
        assertFalse(parsed.requiresLogin)
        assertEquals("NASA - National Aeronautics and Space Administration | Facebook", parsed.title)
        assertEquals("Explore the universe & discover our home planet.", parsed.description)
        assertEquals("https://example.invalid/nasa.jpg", parsed.imageUrl)

        val loginHtml = """<html><head><title>Log in or sign up to view</title></head></html>"""
        val gated = FacebookPublicFeed.parseFacebookOpenGraphHtml(loginHtml, "https://www.facebook.com/login/", 200)
        assertTrue(gated.requiresLogin)
        assertEquals("", gated.title)

        val errorShellHtml = """<html><head><title>Error Facebook</title></head></html>"""
        val errorShell = FacebookPublicFeed.parseFacebookOpenGraphHtml(errorShellHtml, "https://www.facebook.com/NASA/", 200)
        assertTrue(errorShell.requiresLogin)
        assertEquals("", errorShell.title)

        val http400 = FacebookPublicFeed.parseFacebookOpenGraphHtml(publicHtml, "https://www.facebook.com/NASA/", 400)
        assertTrue(http400.requiresLogin)
    }

    @Test
    fun parsesPublicRssAndAtomEntriesIntoFacebookPosts() {
        val spec = FacebookStarterSpec(
            handle = "NASA",
            displayName = "NASA",
            category = "Science",
            verified = true,
            description = "Space",
            avatarUrl = "https://example.invalid/avatar.png",
            coverUrl = "",
            rssFeedUrl = "https://www.nasa.gov/feeds/iotd-feed/",
            sourceBadge = "nasa.gov RSS",
        )
        val xml = """
            <rss><channel>
              <item>
                <title><![CDATA[Webb Captures Distant Galaxy]]></title>
                <link>https://www.nasa.gov/image-article/webb-galaxy/</link>
                <pubDate>Fri, 11 Dec 2026 14:00:00 +0000</pubDate>
                <description><![CDATA[<p>A sharp infrared view &amp; cosmic dust.</p>]]></description>
                <enclosure url="https://www.nasa.gov/wp-content/uploads/webb.jpg" type="image/jpeg" />
              </item>
            </channel></rss>
        """.trimIndent()
        val posts = FacebookPublicFeed.parseRssOrAtomXml(xml, spec, limit = 5)
        assertEquals(1, posts.size)
        val first = posts.single()
        assertEquals("NASA", first.pageName)
        assertEquals("11 Dec", first.publishedLabel)
        assertEquals("https://www.nasa.gov/wp-content/uploads/webb.jpg", first.imageUrl)
        assertTrue(first.body.contains("Webb Captures Distant Galaxy"))
        assertTrue(first.body.contains("infrared view & cosmic dust."))
    }

    @Test
    fun extractsFacebookPageHandlesSafely() {
        assertEquals("NASA", FacebookPublicFeed.extractHandle("https://www.facebook.com/NASA/"))
        assertEquals("EuropeanSpaceAgency", FacebookPublicFeed.extractHandle("https://m.facebook.com/EuropeanSpaceAgency"))
        assertEquals("NASA", FacebookPublicFeed.extractHandle("NASA"))
        assertNull(FacebookPublicFeed.extractHandle("https://www.facebook.com/login/"))
        assertNull(FacebookPublicFeed.extractHandle("https://evil.invalid/NASA/"))
    }

    @Test
    fun followingAccountFeedsReelsAndStoriesImmediately() {
        val nasa = Profile("nasa", "https://example.invalid/nasa.jpg", emptyList(), "1", true)
        val nasaPost = FeedItem(
            code = "NasaPost1",
            image = "https://example.invalid/n1.jpg",
            caption = "Mars rover clip",
            reel = false,
            video = "",
            children = listOf(CarouselVideo(2, "https://example.invalid/n1_vid.jpg", "https://example.invalid/n1.mp4")),
        )
        val expanded = nasaPost.expandReels(nasa)
        assertEquals(1, expanded.size)
        assertEquals("https://www.instagram.com/p/NasaPost1/?img_index=2", expanded.single().second.url)

        val candidates = expanded + FeaturedReels.entries
        val rankedFollowWiki = ReelRanking.rank(
            candidates = candidates,
            follows = setOf("wikipedia"),
            likes = emptySet(),
            saves = emptySet(),
            history = emptyList(),
            onlyFollowing = true,
        )
        assertEquals(listOf("wikipedia"), rankedFollowWiki.map { it.first.name })

        val effectiveStories = FollowedStoryBuilder.buildEffectiveStories(
            names = listOf("wikipedia", "nasa"),
            follows = setOf("wikipedia"),
            liveStories = emptyMap(),
            feed = listOf(nasa to nasaPost) + FeaturedReels.entries,
        )
        assertTrue(effectiveStories["wikipedia"].orEmpty().isNotEmpty())
        assertTrue(effectiveStories["wikipedia"]!!.first().isHighlight)
        assertTrue(effectiveStories["nasa"].isNullOrEmpty())

        // Live Instagram stories always take precedence over highlights
        val liveStory = Story("live_1", "https://example.invalid/live.jpg", "", 9999999999L)
        val withLive = FollowedStoryBuilder.buildEffectiveStories(
            names = listOf("wikipedia"),
            follows = setOf("wikipedia"),
            liveStories = mapOf("wikipedia" to listOf(liveStory)),
            feed = FeaturedReels.entries,
        )
        assertEquals(listOf("live_1"), withLive["wikipedia"]?.map { it.id })
        assertFalse(withLive["wikipedia"]!!.first().isHighlight)
    }

    @Test
    fun embedParserCapturesPrefixedReelUrls() {
        val html = """
            <a href="https://www.instagram.com/nasa/"><img src="https://example.invalid/avatar.jpg" /></a>
            <a href="https://www.instagram.com/nasa/reel/AbCd123/"><img src="https://example.invalid/r1.jpg" /></a>
            <a href="https://www.instagram.com/p/VidHint99/"><span class="videoSprite"></span><img src="https://example.invalid/r2.jpg" /></a>
        """.trimIndent()
        val parsed = PublicProfileEmbed.parse("nasa", html)
        assertNotNull(parsed)
        assertEquals(2, parsed!!.first.items.size)
        assertTrue(parsed.first.items.all { it.reel })
        assertEquals(listOf("AbCd123", "VidHint99"), parsed.first.items.map { it.code })
    }

    @Test
    fun mobileAndShortInstagramUrlsRouteToNativeScreens() {
        assertEquals(
            com.mustafashakir.peek.ui.navigation.ViewerKey("https://www.instagram.com/reel/AbC123/"),
            com.mustafashakir.peek.ui.navigation.instagramDestination("https://m.instagram.com/reel/AbC123/?igsh=xyz"),
        )
        assertEquals(
            com.mustafashakir.peek.ui.navigation.ViewerKey("https://www.instagram.com/p/XyZ789/"),
            com.mustafashakir.peek.ui.navigation.instagramDestination("https://instagr.am/p/XyZ789/"),
        )
        assertEquals(
            com.mustafashakir.peek.ui.navigation.AccountKey("nasa"),
            com.mustafashakir.peek.ui.navigation.instagramDestination("https://www.instagram.com/nasa/reels/"),
        )
    }
}

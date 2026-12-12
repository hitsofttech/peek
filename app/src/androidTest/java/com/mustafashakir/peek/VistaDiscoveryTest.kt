package com.mustafashakir.peek

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import android.app.job.JobScheduler
import com.mustafashakir.peek.data.discovery.DiscoveryFeed
import com.mustafashakir.peek.data.discovery.DesktopSearch
import com.mustafashakir.peek.data.discovery.SearchSite
import com.mustafashakir.peek.data.security.LocalKeys
import com.mustafashakir.peek.data.discovery.rankFacebook
import com.mustafashakir.peek.data.facebook.*
import com.mustafashakir.peek.data.instagram.*
import com.mustafashakir.peek.data.update.*
import com.mustafashakir.peek.ui.instagram.postedTime
import java.io.File
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class VistaDiscoveryTest {
    private val app = ApplicationProvider.getApplicationContext<Context>()

    @Test fun rankingUsesInterestsAndSkipsAndHonorsFollowing() {
        val now = System.currentTimeMillis()
        fun clip(name: String, caption: String) =
            Profile(name, "", emptyList(), "1", true) to FeedItem(name, "", caption, true, "")
        val clips = listOf(clip("other", "Baking and cooking"), clip("preferred", "Space exploration"), clip("abc", "Concert"))
        val watch = ReelRanking.History("one", "seen", now, "A rocket in space", 13000, true)
        fun first(history: ReelRanking.History, follows: Set<String> = emptySet()) =
            ReelRanking.rank(clips, follows, emptySet(), emptySet(), listOf(history), false).first().first.name
        assertEquals("preferred", first(watch))
        assertEquals("other", first(watch.copy(playedMs = 300, completed = false)))
        assertEquals("abc", first(watch, setOf("abc")))
    }

    @Test fun publicationDateSurvivesCacheAndHighlightConversion() = runBlocking {
        val payload = JSONObject("""{"username":"creator","id":"1","edge_owner_to_timeline_media":{"edges":[
            {"node":{"shortcode":"Clip1","is_video":true,"taken_at_timestamp":1700000000,"display_url":"https://example.invalid/1.jpg"}}
        ]}}""")
        val owner = requireNotNull(payload.timeline("creator")).first
        val lib = VideoLibrary(app, null)
        try {
            val clip = owner.items.single()
            lib.index(listOf(owner to clip, owner to clip.copy(postedAtSeconds = 0)))
            val rows = lib.cached(setOf("creator"), emptySet())
            val story = FollowedStoryBuilder.buildEffectiveStories(listOf("creator"), setOf("creator"),
                emptyMap(), rows).getValue("creator").single()
            assertEquals(1700000000L, story.postedAtSeconds)
            assertTrue(story.isVideo)
            assertEquals(clip.url, story.permalink("creator"))
            assertNotEquals(postedTime(0), postedTime(story.postedAtSeconds))
            assertEquals(postedTime(0), postedTime(Long.MAX_VALUE))
        } finally { lib.close() }
    }

    @Test fun schedulerAndSearchAllowlist() {
        if (DiscoveryFeed.enabled(app)) {
            val scheduler = app.getSystemService(JobScheduler::class.java)
            val job = requireNotNull(scheduler.getPendingJob(DiscoveryFeed.JOB_ID))
            assertTrue(job.isPeriodic && job.isPersisted)
        }
        val xml = "<rss><channel><title>Ignored</title><item><title>World Cup</title></item></channel></rss>"
        assertEquals(listOf("World Cup"), DiscoveryFeed.parseTrends(xml))
        val results = """{"links":[{"href":"https://www.instagram.com/reel/AbcDefGh12/"},
            {"href":"https://instagram.com.evil.invalid/reel/AbcDefGh12/"},
            {"href":"https://www.facebook.com/reel/123456/"},{"href":"https://facebook.com/login/"},
            {"href":"https://www.facebook.com.evil.invalid/reel/654321"}]}"""
        assertEquals(listOf("https://www.instagram.com/reel/AbcDefGh12/"), DesktopSearch.mediaLinks(results, false))
        assertEquals(listOf("https://www.facebook.com/reel/123456/"), DesktopSearch.mediaLinks(results, true))
    }

    @Test fun desktopWebViewRendersDynamicLinksAndRedirects() = runBlocking {
        val template = "https://search.example.org/find?term={query}"
        assertTrue(DesktopSearch.searchUrl(template, "sky & sea")!!.endsWith("sky+%26+sea"))
        assertNull(DesktopSearch.searchUrl("javascript:alert({query})", "abc"))
        assertNull(DesktopSearch.searchUrl("https://{query}.example.org/", "abc"))
        SearchSite.entries.filter { it != SearchSite.CUSTOM }.forEach { assertNotNull(DesktopSearch.searchUrl(it.template, "abc")) }
        val target = "https://www.instagram.com/reel/AbcDefGh12/"
        val bing = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(target.toByteArray())
        val html = """<html><head><meta name="viewport" content="width=device-width"></head>
            <body><a href="https://www.bing.com/ck/a?u=a1$bing">Bing</a>
            <a href="https://r.search.yahoo.com/a/RU=https%3A%2F%2Fwww.instagram.com%2Freel%2FYahoo1234%2F/RK=2">Yahoo</a>
            <a href="https://www.google.com/url?q=https%3A%2F%2Fwww.instagram.com%2Freel%2FGoogle1234%2F">Google</a>
            <a data-url="https://duckduckgo.com/l/?uddg=https%3A%2F%2Fwww.facebook.com%2Freel%2F98765%2F">DDG</a>
            <script>setTimeout(function(){var a=document.createElement('a');a.href='https://instagram.com/reel/Dynamic123/';document.body.appendChild(a)},150)</script>
            </body></html>"""
        val rendered = requireNotNull(DesktopSearch.render(app, "https://search.example.org/", html))
        assertTrue(JSONObject(rendered).getBoolean("desktop"))
        assertTrue("Expected a desktop viewport", JSONObject(rendered).getInt("width") >= 980)
        assertEquals(listOf("AbcDefGh12","Yahoo1234","Google1234","Dynamic123"),
            DesktopSearch.mediaLinks(rendered, false).map { it.trimEnd('/').substringAfterLast('/') })
        assertEquals(listOf("https://www.facebook.com/reel/98765/"), DesktopSearch.mediaLinks(rendered, true))

        // Challenge/blocked URLs must be rejected immediately without interaction, and
        // cancelling an in-flight render must release the browser mutex cleanly.
        assertTrue(DesktopSearch.isChallengeOrBlockedUrl("https://www.google.com/sorry/index?continue=abc"))
        assertTrue(DesktopSearch.isChallengeOrBlockedUrl("https://example.org/cdn-cgi/challenge-platform/h/b"))
        assertFalse(DesktopSearch.isChallengeOrBlockedUrl("https://search.brave.com/search?q=nasa"))
        val blockedHtml = """<html><head><title>429 Too Many Requests</title></head>
            <body>Our systems have detected unusual traffic from your computer network.</body></html>"""
        assertNull(DesktopSearch.render(app, "https://search.example.org/", blockedHtml))

        val cancelledJob = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
            DesktopSearch.render(app, "https://search.example.org/", html)
        }
        cancelledJob.cancel()
        cancelledJob.join()
        val afterCancel = DesktopSearch.render(app, "https://search.example.org/", html)
        assertNotNull(afterCancel)
    }

    @Test fun deviceKeyEncryptionAndRemovalAreLocal() {
        val secrets = LocalKeys(app, "vista_keys_test")
        val example = "dummy-fixture-token"
        try {
            secrets.put(example)
            assertEquals(example, secrets.get())
            assertFalse(app.getSharedPreferences("vista_keys_test", 0).all.values.contains(example))
        } finally {
            secrets.put("")
        }
        assertNull(secrets.get())
    }

    @Test fun facebookMediaAndFollowedRanking() = runBlocking {
        val url = "https://www.facebook.com/spaceagency/videos/123456/"
        val media = "https://video.xx.fbcdn.net/public.mp4"
        val html = """<meta property="og:title" content="Rocket"><meta property="og:video" content="$media">
            <meta property="article:published_time" content="2023-11-14T22:13:20Z">"""
        val meta = FacebookPublicFeed.parseFacebookOpenGraphHtml(html, url)
        assertEquals(media, meta.videoUrl)
        assertEquals(1700000000L, meta.publishedSeconds)
        assertTrue(FacebookPublicFeed.parseFacebookOpenGraphHtml(html, url, 403).videoUrl.isEmpty())
        val post = FacebookPublicPost("p1", "agency", "Agency", "", false, "", "Launch", "test", "", media, url, url, "public")
        val ordered = rankFacebook(app, listOf(post, post.copy(id = "p2", pageHandle = "preferred")),
            listOf("preferred"), emptyMap(), emptySet())
        assertEquals("p2", ordered.first().id)
    }

    @Test fun updateValidationRejectsSameVersionAndUnknownDigest() {
        val data = JSONObject("""{"tag_name":"v1.10.0","assets":[{"id":123,"name":"Vista-1.10.0.apk",
           "state":"uploaded","size":20000,"digest":"sha256:${"0".repeat(64)}"}]}""")
        assertNotNull(GithubUpdates.parse(data, "1.9.9"))
        assertNull(GithubUpdates.parse(data, "1.10.0"))
        assertNull(GithubUpdates.parse(data, "2.0.0"))
        data.getJSONArray("assets").getJSONObject(0).remove("digest")
        assertTrue(runCatching { GithubUpdates.parse(data, "1.9.9") }.exceptionOrNull() is UpdateError)
        val unchanged = File(app.applicationInfo.sourceDir)
        assertTrue(runCatching { GithubUpdates.validate(app, unchanged, "v" + GithubUpdates.current(app)) }
            .exceptionOrNull() is UpdateError)
    }
}

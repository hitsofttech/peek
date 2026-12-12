package com.mustafashakir.peek.data.instagram

import java.io.IOException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONException
import org.json.JSONObject

internal data class CarouselVideo(val position: Int, val image: String, val video: String)

internal data class FeedItem(
    val code: String,
    val image: String,
    val caption: String,
    val reel: Boolean,
    val video: String,
    val children: List<CarouselVideo> = emptyList(),
    val linkOverride: String = "",
    val postedAtSeconds: Long = 0L,
) {
    val url get() = linkOverride.ifBlank { "https://www.instagram.com/" + (if (reel) "reel/" else "p/") + code + "/" }

    fun expandReels(author: Profile): List<Pair<Profile, FeedItem>> {
        val result = mutableListOf<Pair<Profile, FeedItem>>()
        if (reel || video.isNotBlank()) {
            result += author to this
        }
        if (children.isNotEmpty()) {
            val basePostUrl = "https://www.instagram.com/p/$code/"
            children.forEach { child ->
                result += author to FeedItem(
                    code = "${code}_slide_${child.position}",
                    image = child.image.ifBlank { image },
                    caption = caption,
                    reel = true,
                    video = child.video,
                    linkOverride = "$basePostUrl?img_index=${child.position}",
                    postedAtSeconds = postedAtSeconds,
                )
            }
        }
        return result
    }
}

internal data class Story(
    val id: String,
    val image: String,
    val video: String,
    val expiresAtSeconds: Long = 0,
    val isHighlight: Boolean = false,
    val caption: String = "",
    val sourceUrl: String = "",
    val isVideo: Boolean = video.isNotBlank(),
    val postedAtSeconds: Long = 0L,
) {
    fun permalink(owner: String) = sourceUrl.ifBlank {
        if (isHighlight) "https://www.instagram.com/$owner/" else "https://www.instagram.com/stories/$owner/$id/"
    }
}

internal object FollowedStoryBuilder {
    /**
     * Prefers live 24h Instagram Stories whenever available. For followed accounts (or a focused
     * Story owner) where Meta restricts signed-out `reels_media`, surfaces recent public posts
     * and Reels from that account as clearly labeled public Story highlights.
     */
    fun buildEffectiveStories(
        names: List<String>,
        follows: Set<String>,
        liveStories: Map<String, List<Story>>,
        feed: List<Pair<Profile, FeedItem>>,
        focusOwner: String? = null,
        maxHighlightsPerAccount: Int = 8,
    ): Map<String, List<Story>> {
        val normalizedFollows = follows.map { it.lowercase() }.toSet()
        val normalizedFocus = focusOwner?.lowercase()
        val byOwner = feed.groupBy { it.first.name.lowercase() }
        val now = System.currentTimeMillis() / 1000
        return buildMap {
            for (name in names) {
                val key = name.lowercase()
                val live = liveStories[name].orEmpty().ifEmpty { liveStories[key].orEmpty() }
                    .filter { it.expiresAtSeconds <= 0 || it.expiresAtSeconds > now }
                if (live.isNotEmpty()) {
                    put(name, live)
                    continue
                }
                if (key in normalizedFollows || key == normalizedFocus) {
                    val publicItems = byOwner[key].orEmpty()
                        .sortedByDescending { it.second.postedAtSeconds }
                        .asSequence()
                        .flatMap { (author, post) ->
                            val expanded = post.expandReels(author)
                            if (expanded.isNotEmpty()) expanded else listOf(author to post)
                        }
                        .filter { (_, item) -> item.reel || item.image.isNotBlank() || item.video.isNotBlank() }
                        .distinctBy { (_, item) -> item.code }
                        .take(maxHighlightsPerAccount)
                        .toList()
                    if (publicItems.isNotEmpty()) {
                        put(
                            name,
                            publicItems.map { (_, item) ->
                                Story(
                                    id = "highlight_${item.code}",
                                    image = item.image,
                                    video = item.video,
                                    expiresAtSeconds = 0L,
                                    isHighlight = true,
                                    caption = item.caption,
                                    sourceUrl = item.url,
                                    isVideo = item.reel || item.video.isNotBlank(),
                                    postedAtSeconds = item.postedAtSeconds,
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}
internal data class Profile(val name: String, val avatar: String, val items: List<FeedItem>, val id: String, val accessible: Boolean, val message: String? = null, val privateAccount: Boolean = false)

internal object PublicFeed {
    val handle = Regex("[A-Za-z0-9._]{1,30}")
    val suggestions = listOf(PublishedFeed.account, "nasa", "natgeo", "instagram")
    private const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Safari/537.36"
    private val client = OkHttpClient.Builder().followRedirects(false)
        .callTimeout(18, TimeUnit.SECONDS).build()
    private val apiRetryAfterMs = AtomicLong()
    private class RateLimited : IOException("Instagram is limiting public requests. Try again later.")
    private class Restricted : IOException("Instagram did not make this content available without login.")

    private fun limit(header: String?): Nothing {
        val duration = header?.toLongOrNull()?.coerceIn(1, Long.MAX_VALUE / 2000)?.times(1000)
            ?: runCatching {
                ZonedDateTime.parse(header, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() - System.currentTimeMillis()
            }.getOrNull()?.coerceAtLeast(1000) ?: 60_000L
        val end = android.os.SystemClock.elapsedRealtime() + duration
        apiRetryAfterMs.updateAndGet { maxOf(it, end) }
        throw RateLimited()
    }

    private suspend fun request(path: String, html: Boolean = false, cursor: String? = null): String {
        if (!html && android.os.SystemClock.elapsedRealtime() < apiRetryAfterMs.get()) throw RateLimited()
        val url = "https://www.instagram.com/$path".toHttpUrl().newBuilder()
        if (cursor != null) url.addQueryParameter("max_id", cursor)
        val builder = Request.Builder()
            .url(url.build())
            .header("User-Agent", BROWSER_USER_AGENT)
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Sec-CH-UA", "\"Chromium\";v=\"135\", \"Not)A;Brand\";v=\"24\"")
            .header("Sec-CH-UA-Mobile", "?0")
            .header("Sec-CH-UA-Platform", "\"Windows\"")
            .header("Referer", "https://www.instagram.com/")
        if (html) {
            builder
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Sec-Fetch-Dest", "document")
                .header("Sec-Fetch-Mode", "navigate")
                .header("Sec-Fetch-Site", "none")
        } else {
            builder
                .header("X-IG-App-ID", "936619743392459")
                .header("Accept", "application/json")
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Sec-Fetch-Dest", "empty")
                .header("Sec-Fetch-Mode", "cors")
                .header("Sec-Fetch-Site", "same-origin")
        }
        return suspendCancellableCoroutine { continuation ->
            val call = client.newCall(builder.build())
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) = continuation.resumeWithException(e)
                override fun onResponse(call: Call, response: Response) {
                    try {
                        val body = response.use {
                            if (it.code == 429) {
                                if (html) throw RateLimited() else limit(it.header("Retry-After"))
                            }
                            if (it.isRedirect || it.code == 401 || it.code == 403) throw Restricted()
                            if (!it.isSuccessful) throw IOException("Instagram returned HTTP ${it.code}")
                            it.body?.string().orEmpty()
                        }
                        continuation.resume(body)
                    } catch (e: IOException) {
                        continuation.resumeWithException(e)
                    }
                }
            })
        }
    }

    private suspend fun json(path: String, cursor: String? = null): JSONObject {
        val result = JSONObject(request(path, cursor = cursor))
        val message = result.optString("message")
        if (message.contains("please wait", true) || message.contains("rate limit", true)) limit(null)
        if (result.optString("status") == "fail" || result.optBoolean("require_login")) throw Restricted()
        return result
    }

    suspend fun profile(name: String): Profile = sync(name) {}

    /** Emits the first profile and then only new/updated items per page. Returns the complete union. */
    suspend fun sync(name: String, includeOlder: Boolean = true, onPage: suspend (Profile) -> Unit): Profile = withContext(Dispatchers.IO) {
        if (!handle.matches(name) || name == "." || name == "..") {
            return@withContext unavailable(name, "Invalid Instagram username.")
        }
        val initial = try {
            if (name == PublishedFeed.account) PublishedFeed.profile() to false else firstPage(name)
        } catch (e: RateLimited) {
            return@withContext unavailable(name, e.message!!)
        } catch (e: Restricted) {
            return@withContext unavailable(name, e.message!!)
        } catch (_: IOException) {
            return@withContext unavailable(name, "Could not load this public profile. Check your connection and retry.")
        } catch (_: JSONException) {
            return@withContext unavailable(name, "Instagram did not return a public profile.")
        }
        val (profile, more) = initial
        if (profile.accessible) onPage(profile)
        if (!includeOlder || !more || !profile.accessible || !profile.id.matches(Regex("[0-9]+"))) return@withContext profile

        // Timeline cursors are opaque GraphQL cursors. Start the account feed at its own first
        // page, then pass back only its own max_id tokens. Overlapping pinned posts are normal.
        val all = profile.items.associateByTo(linkedMapOf()) { it.code }
        val visited = hashSetOf<String>()
        var cursor: String? = null
        var warning: String? = null
        while (true) {
            currentCoroutineContext().ensureActive()
            val page = try {
                json("api/v1/feed/user/${profile.id}/?count=33", cursor)
            } catch (e: IOException) {
                warning = if (e is RateLimited) e.message else "Instagram did not provide older posts."
                break
            } catch (_: JSONException) {
                warning = "Instagram did not provide older posts."
                break
            }
            val items = page.optJSONArray("items")
            if (items == null) {
                warning = "Instagram did not provide older posts."
                break
            }
            val updates = mutableListOf<FeedItem>()
            val previousSize = all.size
            for (i in 0 until items.length()) {
                val post = items.optJSONObject(i) ?: continue
                val author = post.optJSONObject("user")
                if (author?.optBoolean("is_private") == true) continue
                if (author != null && author.text("username").let { it.isNotBlank() && !it.equals(name, true) }) continue
                val item = post.asFeedItem() ?: continue
                val old = all[item.code]
                if (old == null || item.children.size > old.children.size || (old.video.isEmpty() && item.video.isNotEmpty()) ||
                    (old.postedAtSeconds == 0L && item.postedAtSeconds > 0)) {
                    val merged = if (old == null) item else item.copy(
                        video = item.video.ifBlank { old.video },
                        image = item.image.ifBlank { old.image },
                        children = item.children.ifEmpty { old.children },
                        postedAtSeconds = item.postedAtSeconds.takeIf { it > 0 } ?: old.postedAtSeconds,
                    )
                    all[item.code] = merged
                    updates += merged
                }
            }
            if (updates.isNotEmpty()) onPage(profile.copy(items = updates))
            val next = page.text("next_max_id")
            if (!page.optBoolean("more_available", next.isNotEmpty())) break
            if (next.isBlank() || !visited.add(next) || items.length() == 0 || (cursor != null && previousSize == all.size)) {
                warning = "Instagram stopped returning new posts."
                break
            }
            cursor = next
            delay(1000)
        }
        profile.copy(items = all.values.toList(), message = warning)
    }

    private suspend fun firstPage(name: String): Pair<Profile, Boolean> {
        var apiRateLimited: RateLimited? = null
        val user = try {
            json("api/v1/users/web_profile_info/?username=$name").optJSONObject("data")?.optJSONObject("user")
        } catch (e: RateLimited) {
            apiRateLimited = e
            null
        } catch (_: IOException) {
            null
        } catch (_: JSONException) {
            null
        }
        if (user != null && user.text("username").equals(name, true)) {
            if (user.optBoolean("is_private")) return unavailable(name, "This account is private.").copy(privateAccount = true) to false
            user.timeline(name)?.let { return it }
        }
        // Public profile embeds are explicitly published by their owners. Always attempt the
        // embed fallback even when the JSON API returns 429; never use cookies or login walls.
        val embed = try {
            PublicProfileEmbed.parse(name, request("$name/embed/", html = true))
        } catch (_: IOException) {
            null
        }
        if (embed != null) return embed
        apiRateLimited?.let { throw it }
        throw Restricted()
    }

    private fun unavailable(name: String, reason: String) = Profile(name, "", emptyList(), "", false, reason)

    suspend fun stories(id: String): List<Story> = withContext(Dispatchers.IO) {
        require(id.matches(Regex("[0-9]+")))
        val payload = json("api/v1/feed/reels_media/?reel_ids=$id")
        val reels = payload.optJSONObject("reels")
        val media = payload.optJSONArray("reels_media")
        val reel = reels?.optJSONObject(id) ?: media?.let { data ->
            (0 until data.length()).mapNotNull { data.optJSONObject(it) }.firstOrNull { it.text("id") == id }
        }
        if (reel == null && payload.optString("status") == "ok" &&
            (reels?.length() == 0 || media?.length() == 0)) return@withContext emptyList()
        val items = reel?.optJSONArray("items") ?: throw Restricted()
        val now = System.currentTimeMillis() / 1000
        val stories = mutableListOf<Story>()
        for (index in 0 until items.length()) {
            val item = items.getJSONObject(index)
            val takenAt = item.optLong("taken_at")
            val expires = item.optLong("expiring_at").takeIf { it > 0 }
                ?: takenAt.takeIf { it > 0 }?.plus(86400) ?: throw Restricted()
            if (expires <= now || takenAt > now) continue
            val key = item.text("pk").ifBlank { item.text("id").substringBefore('_') }
            val image = item.preview()
            val video = item.playable()
            if (key.isBlank() || (image.isEmpty() && video.isEmpty())) throw Restricted()
            stories += Story(key, image, video, expires,
                isVideo = item.optInt("media_type") == 2 || video.isNotBlank(),
                postedAtSeconds = takenAt)
        }
        stories.distinctBy { it.id }
    }
}

internal fun JSONObject.text(key: String) = if (isNull(key)) "" else optString(key)
private fun JSONObject.preview() = text("display_url").ifBlank {
    optJSONObject("image_versions2")?.optJSONArray("candidates")?.optJSONObject(0)?.text("url").orEmpty()
}.takeIf { it.startsWith("https://") }.orEmpty()
private fun JSONObject.playable() = text("video_url").ifBlank {
    optJSONArray("video_versions")?.optJSONObject(0)?.text("url").orEmpty()
}.takeIf { it.startsWith("https://") }.orEmpty()

private fun JSONObject.asFeedItem(): FeedItem? {
    val code = text("shortcode").ifBlank { text("code") }
    if (!Regex("[A-Za-z0-9_-]+").matches(code)) return null
    val caption = optJSONObject("caption")?.text("text") ?: optJSONObject("edge_media_to_caption")
        ?.optJSONArray("edges")?.optJSONObject(0)?.optJSONObject("node")?.text("text").orEmpty()
    val reel = text("product_type") == "clips" || optBoolean("is_video") || optInt("media_type") == 2
    val carousel = optJSONArray("carousel_media")
    val edges = optJSONObject("edge_sidecar_to_children")?.optJSONArray("edges")
    val count = carousel?.length() ?: edges?.length() ?: 0
    val children = (0 until count).mapNotNull { i ->
        val child = carousel?.optJSONObject(i) ?: edges?.optJSONObject(i)?.optJSONObject("node")
            ?: return@mapNotNull null
        val video = child.playable()
        if (video.isEmpty() && !child.optBoolean("is_video") && child.optInt("media_type") != 2)
            return@mapNotNull null
        CarouselVideo(i + 1, child.preview(), video)
    }
    return FeedItem(code, preview(), caption, reel && count == 0, if (count == 0) playable() else "", children,
        postedAtSeconds = optLong("taken_at").takeIf { it > 0 } ?: optLong("taken_at_timestamp"))
}

internal fun JSONObject.timeline(name: String): Pair<Profile, Boolean>? {
    if (optBoolean("is_private") || !text("username").equals(name, true)) return null
    val timeline = optJSONObject("edge_owner_to_timeline_media") ?: return null
    val edges = timeline.optJSONArray("edges") ?: return null
    val timelinePosts = (0 until edges.length()).mapNotNull { i ->
        edges.optJSONObject(i)?.optJSONObject("node")?.asFeedItem()
    }
    val felixEdges = optJSONObject("edge_felix_video_timeline")?.optJSONArray("edges")
    val felixPosts = if (felixEdges != null) {
        (0 until felixEdges.length()).mapNotNull { i ->
            felixEdges.optJSONObject(i)?.optJSONObject("node")?.asFeedItem()?.let { item ->
                if (item.children.isEmpty()) item.copy(reel = true) else item
            }
        }
    } else {
        emptyList()
    }
    val clipsEdges = (optJSONObject("edge_clips_timeline")
        ?: optJSONObject("xdt_api__v1__clips__user__connection_v2"))?.optJSONArray("edges")
    val clipsPosts = if (clipsEdges != null) {
        (0 until clipsEdges.length()).mapNotNull { i ->
            val edgeNode = clipsEdges.optJSONObject(i)?.optJSONObject("node")
            val mediaObj = edgeNode?.optJSONObject("media") ?: edgeNode
            mediaObj?.asFeedItem()?.let { item ->
                if (item.children.isEmpty()) item.copy(reel = true) else item
            }
        }
    } else {
        emptyList()
    }
    val posts = (timelinePosts + felixPosts + clipsPosts).distinctBy { it.code }
    if (posts.isEmpty() && (edges.length() > 0 || timeline.optInt("count") > 0)) return null
    val more = timeline.optJSONObject("page_info")?.optBoolean("has_next_page") ?: (timeline.optInt("count") > posts.size)
    return Profile(name, text("profile_pic_url"), posts, text("id").ifBlank { text("pk") }, true) to more
}

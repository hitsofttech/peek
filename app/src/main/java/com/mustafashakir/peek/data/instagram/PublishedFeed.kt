package com.mustafashakir.peek.data.instagram

import java.io.IOException
import java.net.URI
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/** The publisher's documented public feed, consumed without a viewer or service account. */
internal object PublishedFeed : InstagramPageLoader {
    const val account = "behold.social"
    override val resolverId = "publisher-feed"
    private const val endpoint = "https://feeds.behold.so/zFgp2Jbbk23Ovf1ZUOhq"
    private val client = OkHttpClient()
    private val postPath = Regex("/(p|reel)/([A-Za-z0-9_-]+)/?")
    @Volatile private var published: Map<String, ParsedInstagramMedia> = emptyMap()

    override fun supports(url: String) = published.containsKey(url.trimEnd('/'))
    override suspend fun resolve(url: String) = published[url.trimEnd('/')] ?: throw IOException("Post is no longer listed")

    suspend fun profile(): Profile = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(endpoint).build()
        val feed = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Published feed returned HTTP ${response.code}")
            JSONObject(response.body?.string().orEmpty())
        }
        val name = feed.getString("username")
        if (name != account) throw IOException("The published feed changed accounts")
        val avatar = feed.optString("profilePictureUrl")
        val posts = feed.getJSONArray("posts")
        val resolved = mutableMapOf<String, ParsedInstagramMedia>()
        val items = buildList {
            for (index in 0 until posts.length()) {
                val post = posts.getJSONObject(index)
                val uri = runCatching { URI(post.getString("permalink")) }.getOrNull() ?: continue
                if (uri.scheme != "https" || uri.host !in setOf("www.instagram.com", "instagram.com")) continue
                val route = postPath.matchEntire(uri.path) ?: continue
                val code = route.groupValues[2]
                val video = post.optString("mediaUrl").takeIf { post.optString("mediaType") == "VIDEO" }.orEmpty()
                val image = post.optJSONObject("sizes")?.optJSONObject("medium")?.optString("mediaUrl")
                    ?: if (video.isEmpty()) post.optString("mediaUrl") else post.optString("thumbnailUrl")
                if (!image.startsWith("https://")) continue
                val isReel = post.optBoolean("isReel") || route.groupValues[1] == "reel" || video.isNotBlank()
                val timestamp = runCatching { Instant.parse(post.optString("timestamp").replace("+0000", "Z")).epochSecond }.getOrDefault(0)
                val item = FeedItem(code, image, post.optString("caption"), isReel, video, postedAtSeconds = timestamp)
                add(item)
                resolved[item.url.trimEnd('/')] = ParsedInstagramMedia(
                    pk = post.getString("id"), code = code, caption = Caption(item.caption),
                    videoVersions = if (video.isEmpty()) emptyList() else listOf(VideoVersion(url = video)),
                    imageVersions = ImageVersions(listOf(ImageCandidate(image))),
                    takenAt = timestamp,
                    likeCount = post.optInt("likeCount"), commentCount = post.optInt("commentsCount"),
                    owner = Owner(username = name, profile_pic_url = avatar), comments = emptyList()
                )
            }
        }
        published = resolved
        Profile(name, avatar, items, "", true)
    }
}

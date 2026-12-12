package com.mustafashakir.peek.data.instagram

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

internal data class FeedItem(val code: String, val image: String, val caption: String, val reel: Boolean, val video: String) {
    val url get() = "https://www.instagram.com/" + (if (reel) "reel/" else "p/") + code + "/"
}
internal data class Story(val id: String, val image: String, val video: String)
internal data class Profile(val name: String, val avatar: String, val items: List<FeedItem>, val id: String, val accessible: Boolean, val message: String? = null)
internal object PublicFeed {
    val handle = Regex("[A-Za-z0-9._]{1,30}")
    val suggestions = listOf(PublishedFeed.account, "nasa", "natgeo", "instagram")
    private val client = OkHttpClient.Builder().followRedirects(false).build()
    @Volatile private var retryAfterMs = 0L
    private class RateLimited : IOException()

    private fun json(path: String): JSONObject {
        if (android.os.SystemClock.elapsedRealtime() < retryAfterMs) throw RateLimited()
        val request = Request.Builder().url("https://www.instagram.com/" + path)
            .header("X-IG-App-ID", "936619743392459").header("Accept", "application/json").build()
        return client.newCall(request).execute().use {
            if (it.code == 429) {
                val seconds = it.header("Retry-After")?.toLongOrNull()?.coerceIn(1, 86400) ?: 60
                retryAfterMs = android.os.SystemClock.elapsedRealtime() + seconds * 1000
                throw RateLimited()
            }
            if (!it.isSuccessful) throw IOException("Instagram returned HTTP ${it.code}")
            JSONObject(it.body?.string().orEmpty())
        }
    }
    suspend fun profile(name: String): Profile = withContext(Dispatchers.IO) {
        require(handle.matches(name))
        try {
            if (name == PublishedFeed.account) return@withContext PublishedFeed.profile()
            val user = json("api/v1/users/web_profile_info/?username=$name").getJSONObject("data").getJSONObject("user")
            val edges = user.optJSONObject("edge_owner_to_timeline_media")?.optJSONArray("edges") ?: JSONArray()
            val items = buildList {
                if (!user.optBoolean("is_private")) for (i in 0 until edges.length()) {
                    val post = edges.optJSONObject(i)?.optJSONObject("node") ?: continue
                    val code = post.optString("shortcode").takeIf { it.isNotBlank() } ?: continue
                    val caption = post.optJSONObject("edge_media_to_caption")?.optJSONArray("edges")?.optJSONObject(0)?.optJSONObject("node")?.optString("text").orEmpty()
                    add(FeedItem(code, post.optString("display_url"), caption, post.optString("product_type") == "clips" || post.optBoolean("is_video"), post.optString("video_url")))
                }
            }
            Profile(name, user.optString("profile_pic_url"), items, user.optString("id"), !user.optBoolean("is_private"))
        } catch (e: RateLimited) { unavailable(name, "Instagram is limiting public requests. Try again later.") }
        catch (e: IOException) { unavailable(name, "Could not load this public profile.") }
        catch (e: org.json.JSONException) { unavailable(name, "Instagram did not return a public profile.") }
    }
    private fun unavailable(name: String, reason: String) = Profile(name, "", emptyList(), "", false, reason)
    suspend fun stories(id: String): List<Story> = withContext(Dispatchers.IO) {
        require(id.matches(Regex("[0-9]+")))
        val reel = json("api/v1/feed/reels_media/?reel_ids=$id").optJSONObject("reels")?.optJSONObject(id)
        val items = reel?.optJSONArray("items") ?: JSONArray()
        List(items.length()) { index ->
            val item = items.getJSONObject(index)
            Story(item.optString("pk"), item.optJSONObject("image_versions2")?.optJSONArray("candidates")?.optJSONObject(0)?.optString("url").orEmpty(),
                item.optJSONArray("video_versions")?.optJSONObject(0)?.optString("url").orEmpty())
        }
    }
}

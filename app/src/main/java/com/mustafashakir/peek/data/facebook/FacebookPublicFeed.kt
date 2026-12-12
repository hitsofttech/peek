package com.mustafashakir.peek.data.facebook

import android.content.Context
import android.content.SharedPreferences
import com.mustafashakir.peek.data.instagram.FeaturedReels
import com.mustafashakir.peek.data.instagram.PublishedFeed
import java.io.IOException
import java.net.URI
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

internal enum class FacebookReaction(val key: String, val emoji: String, val label: String) {
    LIKE("LIKE", "👍", "Like"),
    LOVE("LOVE", "❤️", "Love"),
    CARE("CARE", "🤗", "Care"),
    HAHA("HAHA", "😆", "Haha"),
    WOW("WOW", "😮", "Wow"),
    SAD("SAD", "😢", "Sad"),
    ANGRY("ANGRY", "😡", "Angry");

    companion object {
        fun fromKey(key: String?): FacebookReaction? = entries.firstOrNull { it.key == key }
    }
}

internal data class FacebookPublicPageProfile(
    val handle: String,
    val displayName: String,
    val category: String,
    val verified: Boolean,
    val description: String,
    val avatarUrl: String,
    val coverUrl: String,
    val pageUrl: String,
    val sourceNote: String,
    val liveMetadataFetched: Boolean = false,
    val requiresLoginOnWeb: Boolean = false,
)

@kotlinx.serialization.Serializable
internal data class FacebookPublicPost(
    val id: String,
    val pageHandle: String,
    val pageName: String,
    val pageAvatarUrl: String,
    val verified: Boolean,
    val publishedLabel: String,
    val title: String,
    val body: String,
    val imageUrl: String,
    val videoUrl: String,
    val permalink: String,
    val facebookPageUrl: String,
    val sourceBadge: String,
    val publishedSeconds: Long = 0L,
) {
    val publicationTime: String
        get() = if (publishedSeconds > 0L) {
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                .withZone(ZoneId.systemDefault()).format(Instant.ofEpochSecond(publishedSeconds))
        } else "Publication time unavailable"
}

internal data class FacebookPublicMetadata(
    val title: String,
    val description: String,
    val imageUrl: String,
    val canonicalUrl: String,
    val requiresLogin: Boolean,
    val videoUrl: String = "",
    val publishedSeconds: Long = 0L,
    val hasPostMetadata: Boolean = false,
    val loginPrompt: Boolean = false,
    val postLinks: List<String> = emptyList(),
)

internal data class FacebookStarterSpec(
    val handle: String,
    val displayName: String,
    val category: String,
    val verified: Boolean,
    val description: String,
    val avatarUrl: String,
    val coverUrl: String,
    val rssFeedUrl: String?,
    val sourceBadge: String,
)

internal object FacebookPublicFeed {
    private const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    private const val VISTA_FEED_USER_AGENT = "Vista/1.2.1 (Android; https://github.com/hitsofttech/peek)"

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(22, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    val starterPages: List<FacebookStarterSpec> = listOf(
        FacebookStarterSpec(
            handle = "NASA",
            displayName = "NASA",
            category = "Science & Space Agency",
            verified = true,
            description = "Official public space exploration updates, missions, and Image of the Day dispatches.",
            avatarUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/e/e5/NASA_logo.svg/250px-NASA_logo.svg.png",
            coverUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/3/3f/HST-SM4.jpeg/960px-HST-SM4.jpeg",
            rssFeedUrl = "https://www.nasa.gov/feeds/iotd-feed/",
            sourceBadge = "nasa.gov RSS",
        ),
        FacebookStarterSpec(
            handle = "EuropeanSpaceAgency",
            displayName = "European Space Agency",
            category = "Space & Aerospace",
            verified = true,
            description = "Public mission news, Earth observation imagery, and launch updates from ESA.",
            avatarUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/8/80/ESA_logo.svg/250px-ESA_logo.svg.png",
            coverUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/6/6f/Earth_Eastern_Hemisphere.jpg/960px-Earth_Eastern_Hemisphere.jpg",
            rssFeedUrl = "https://www.esa.int/rssfeed/Our_Activities/Space_News",
            sourceBadge = "esa.int RSS",
        ),
        FacebookStarterSpec(
            handle = "wikipedia",
            displayName = "Wikimedia & Wikipedia",
            category = "Public Knowledge & Open Media",
            verified = true,
            description = "Creative Commons & CC0 featured videos and free knowledge media from Wikimedia Commons.",
            avatarUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/8/80/Wikipedia-logo-v2.svg/250px-Wikipedia-logo-v2.svg.png",
            coverUrl = "https://thumb.wikimedia.org/wikipedia/commons/thumb/e/ee/British_Airways_Flight_5390_by_Zac_Naoum_and_PunkeyDoodles8_for_the_Wikimedia_Foundation.webm/960px-British_Airways_Flight_5390_by_Zac_Naoum_and_PunkeyDoodles8_for_the_Wikimedia_Foundation.webm.jpg",
            rssFeedUrl = "https://commons.wikimedia.org/w/api.php?action=featuredfeed&feed=potd&feedformat=atom",
            sourceBadge = "Wikimedia Commons",
        ),
        FacebookStarterSpec(
            handle = "beholdsocial",
            displayName = "Behold Public Feed",
            category = "Published Media Showcase",
            verified = true,
            description = "Signed-out published public visual posts served via open JSON feed.",
            avatarUrl = "",
            coverUrl = "",
            rssFeedUrl = null,
            sourceBadge = "feeds.behold.so",
        ),
    )

    fun extractHandle(urlOrInput: String): String? {
        val trimmed = urlOrInput.trim()
        if (trimmed.isBlank()) return null
        val normalizedUrl = publicPageUrl(trimmed) ?: return null
        val uri = runCatching { URI(normalizedUrl) }.getOrNull() ?: return null
        val segments = uri.path.trim('/').split('/').filter { it.isNotBlank() }
        if (segments.isEmpty()) return null
        val first = segments.first()
        return when (first.lowercase()) {
            "pages" -> segments.getOrNull(1)
            "profile.php", "watch", "reel", "reels", "share", "groups", "login", "videos",
            "permalink.php", "story.php", "photo.php", "photo", "video.php", "posts" -> null
            else -> first
        }?.takeIf { it.matches(Regex("[A-Za-z0-9][A-Za-z0-9_.-]{0,99}")) }
    }

    fun starterProfile(handle: String): FacebookPublicPageProfile {
        val match = starterPages.firstOrNull { it.handle.equals(handle, ignoreCase = true) }
        if (match != null) {
            return FacebookPublicPageProfile(
                handle = match.handle,
                displayName = match.displayName,
                category = match.category,
                verified = match.verified,
                description = match.description,
                avatarUrl = match.avatarUrl,
                coverUrl = match.coverUrl,
                pageUrl = "https://www.facebook.com/${match.handle}/",
                sourceNote = "Public feed (${match.sourceBadge}) · facebook.com/${match.handle}",
            )
        }
        val clean = handle.trim().removePrefix("@")
        return FacebookPublicPageProfile(
            handle = clean,
            displayName = clean,
            category = "Public Facebook Page",
            verified = false,
            description = "Public page opened signed-out in Vista. Open the Web tab to inspect what Facebook serves without sign-in.",
            avatarUrl = "",
            coverUrl = "",
            pageUrl = "https://www.facebook.com/$clean/",
            sourceNote = "facebook.com/$clean (signed-out public lookup)",
        )
    }

    suspend fun loadPageProfile(handleOrUrl: String): FacebookPublicPageProfile = withContext(Dispatchers.IO) {
        val handle = extractHandle(handleOrUrl) ?: handleOrUrl.trim().removePrefix("@").ifBlank { "NASA" }
        val base = starterProfile(handle)
        val targetUrl = publicPageUrl(handleOrUrl) ?: base.pageUrl
        val meta = fetchFacebookPageMetadata(targetUrl)
        if (meta == null) {
            base.copy(pageUrl = targetUrl)
        } else {
            val usableTitle = meta.title
                .replace(Regex("\\s*[|\\-–]\\s*Facebook\\s*$", RegexOption.IGNORE_CASE), "")
                .trim()
                .takeIf { it.isNotBlank() && !it.equals("Facebook", ignoreCase = true) && !meta.requiresLogin }
            val usableDesc = meta.description.takeIf { it.isNotBlank() && !meta.requiresLogin }
            base.copy(
                displayName = usableTitle ?: base.displayName,
                description = usableDesc ?: base.description,
                avatarUrl = base.avatarUrl.ifBlank { if (!meta.requiresLogin) meta.imageUrl else "" },
                coverUrl = base.coverUrl.ifBlank { if (!meta.requiresLogin) meta.imageUrl else "" },
                pageUrl = meta.canonicalUrl.takeIf(::isFacebookPage) ?: targetUrl,
                liveMetadataFetched = !meta.requiresLogin && (usableTitle != null || usableDesc != null),
                requiresLoginOnWeb = meta.loginPrompt,
                sourceNote = when {
                    !meta.requiresLogin && usableTitle != null -> "Live public Open Graph from facebook.com"
                    meta.loginPrompt -> "Facebook requires sign-in on web · Showing available public feeds"
                    meta.requiresLogin -> "Facebook page unavailable · Showing available public feeds"
                    else -> base.sourceNote
                },
            )
        }
    }

    private val pageClient = client.newBuilder().followRedirects(false).build()

    suspend fun fetchFacebookPageMetadata(url: String): FacebookPublicMetadata? = withContext(Dispatchers.IO) {
        if (!isFacebookPage(url)) return@withContext null
        var request = Request.Builder()
            .url(url)
            .header("User-Agent", BROWSER_USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "en-US,en;q=0.9")
            .build()
        try {
            repeat(5) {
                pageClient.newCall(request).execute().use { response ->
                    if (response.isRedirect) {
                        val target = response.header("Location")?.let { request.url.resolve(it) }
                            ?: return@withContext null
                        if (!isFacebookPage(target.toString())) return@withContext null
                        request = request.newBuilder().url(target).build()
                    } else {
                        val html = response.peekBody(700_000L).string()
                        return@withContext parseFacebookOpenGraphHtml(html, request.url.toString(), response.code)
                    }
                }
            }
            null
        } catch (_: IOException) {
            null
        }
    }

    internal fun parseFacebookOpenGraphHtml(
        html: String,
        finalUrl: String,
        statusCode: Int = 200,
    ): FacebookPublicMetadata {
        val ogTitle = extractMetaContent(html, "og:title")
            ?: extractHtmlTagContent(html, "title")
            ?: ""
        val ogDesc = extractMetaContent(html, "og:description")
            ?: extractMetaContent(html, "description")
            ?: ""
        val ogImage = extractMetaContent(html, "og:image").orEmpty()
        val ogUrl = decodeHtmlEntities(extractMetaContent(html, "og:url").orEmpty()).ifBlank { finalUrl }
        val (ldTitle, ldDesc, ldImage) = extractJsonLdSummary(html)

        val resolvedTitle = decodeHtmlEntities(ogTitle.ifBlank { ldTitle }).trim()
        val resolvedDesc = decodeHtmlEntities(ogDesc.ifBlank { ldDesc }).trim()
        val resolvedImage = decodeHtmlEntities(ogImage.ifBlank { ldImage }).trim()

        val lowerUrl = finalUrl.lowercase()
        val lowerTitle = resolvedTitle.lowercase()
        val isErrorOrGateTitle = lowerTitle.isBlank() ||
            lowerTitle == "facebook" ||
            lowerTitle == "error" ||
            lowerTitle.startsWith("error ") ||
            lowerTitle.contains("error facebook") ||
            lowerTitle.contains("log in") ||
            lowerTitle.contains("login") ||
            lowerTitle.contains("sign up") ||
            lowerTitle.contains("something went wrong") ||
            lowerTitle.contains("page not found") ||
            lowerTitle.contains("content isn't available") ||
            lowerTitle.contains("unsupported browser") ||
            lowerTitle.contains("security check") ||
            lowerTitle.contains("temporarily blocked")
        val loginPrompt = statusCode == 401 || lowerUrl.contains("/login") ||
            lowerUrl.contains("/checkpoint") || lowerTitle.contains("log in") ||
            lowerTitle.contains("login") || lowerTitle.contains("sign up")
        val requiresLogin = statusCode >= 400 || loginPrompt || isErrorOrGateTitle

        val video = listOf("og:video:secure_url", "og:video:url", "og:video")
            .mapNotNull { extractMetaContent(html, it)?.let(::decodeHtmlEntities) }
            .firstOrNull { isPlayableVideo(it, extractMetaContent(html, "og:video:type")) }.orEmpty()
        val published = extractMetaContent(html, "article:published_time")
            ?: extractMetaContent(html, "video:release_date")
            ?: extractMetaContent(html, "og:published_time")
        val eligible = !requiresLogin && statusCode in 200..299 && isFacebookPage(finalUrl) && isFacebookPage(ogUrl)

        return FacebookPublicMetadata(
            title = if (requiresLogin) "" else resolvedTitle,
            description = if (requiresLogin) "" else resolvedDesc,
            imageUrl = if (requiresLogin) "" else resolvedImage,
            canonicalUrl = ogUrl,
            requiresLogin = requiresLogin,
            loginPrompt = loginPrompt,
            hasPostMetadata = eligible && !extractMetaContent(html, "og:title").isNullOrBlank() &&
                (!extractMetaContent(html, "og:description").isNullOrBlank() || ogImage.isNotBlank() || video.isNotBlank()),
            videoUrl = if (eligible) video else "",
            publishedSeconds = publishedSeconds(published.orEmpty()),
            postLinks = if (eligible && !isPostUrl(finalUrl)) pagePostLinks(html, finalUrl) else emptyList(),
        )
    }

    private fun publishedSeconds(value: String): Long {
        val raw = value.trim()
        raw.toLongOrNull()?.takeIf { it in 1L..253402300799L }?.let { return it }
        return runCatching { Instant.parse(raw).epochSecond }.getOrNull()
            ?: runCatching { ZonedDateTime.parse(raw, DateTimeFormatter.RFC_1123_DATE_TIME).toEpochSecond() }
                .getOrDefault(0L)
    }

    private fun isPlayableVideo(value: String, type: String?): Boolean {
        val uri = runCatching { URI(value) }.getOrNull() ?: return false
        val host = uri.host?.lowercase() ?: return false
        return uri.scheme == "https" && uri.userInfo == null && uri.port in setOf(-1, 443) &&
            (host.endsWith(".fbcdn.net") || host.endsWith(".facebook.com") || host == "facebook.com") &&
            (uri.path.endsWith(".mp4", true) || uri.path.endsWith(".webm", true) ||
                type in setOf("video/mp4", "video/webm"))
    }

    internal fun isPostUrl(url: String): Boolean {
        if (!isFacebookPage(url)) return false
        val uri = URI(url)
        val path = uri.path.trim('/').lowercase()
        return Regex("""(?:[^/]+/)?(?:posts|videos|reel|reels|share/[rvp])/[a-z0-9._-]+(?:/[0-9]+)?""").matches(path) ||
            (path in setOf("watch", "video.php", "story.php", "permalink.php", "photo", "photo.php") &&
                Regex("""(?:^|&)(?:v|story_fbid|fbid)=[a-zA-Z0-9]+(?:&|$)""").containsMatchIn(uri.query.orEmpty()))
    }

    private fun pagePostLinks(html: String, pageUrl: String): List<String> {
        val handle = extractHandle(pageUrl) ?: return emptyList()
        val base = URI(pageUrl)
        return Regex("""<a\b[^>]*?\bhref\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .findAll(html).mapNotNull { match ->
                val target = decodeHtmlEntities(match.groupValues[1])
                runCatching { base.resolve(target).toString() }.getOrNull()
            }.filter { isPostUrl(it) && handle.equals(extractHandle(it), true) }
            .distinctBy { URI(it).path }.take(4).toList()
    }

    internal suspend fun discoverPost(url: String): FacebookPublicPost? {
        if (!isFacebookPage(url)) return null
        val meta = fetchFacebookPageMetadata(url) ?: return null
        val link = meta.canonicalUrl
        if (!meta.hasPostMetadata || !isPostUrl(link)) return null
        val title = meta.title.removeSuffix(" | Facebook").trim()
        val image = meta.imageUrl.takeIf { it.startsWith("https://") }.orEmpty()
        if (title.isBlank() || (meta.description.isBlank() && image.isBlank() && meta.videoUrl.isBlank())) return null
        val handle = extractHandle(link) ?: extractHandle(url).orEmpty()
        val uri = URI(link)
        val stableId = uri.path.trim('/') + uri.query.orEmpty().split('&')
            .filter { it.substringBefore('=') in setOf("v", "story_fbid", "fbid", "id") }
            .sorted().joinToString("&", prefix = "?")
        return FacebookPublicPost(
            id = "fb_post_" + stableId.trimEnd('?'),
            pageHandle = handle,
            pageName = handle.ifBlank { title },
            pageAvatarUrl = "",
            verified = false,
            publishedLabel = "",
            title = title,
            body = meta.description.ifBlank { title },
            imageUrl = image,
            videoUrl = meta.videoUrl,
            permalink = link,
            facebookPageUrl = if (handle.isBlank()) link else "https://www.facebook.com/$handle/",
            sourceBadge = "facebook.com",
            publishedSeconds = meta.publishedSeconds,
        )
    }

    suspend fun loadPagePosts(handle: String): List<FacebookPublicPost> = coroutineScope {
        val url = publicPageUrl(handle) ?: return@coroutineScope emptyList()
        val metadata = fetchFacebookPageMetadata(url) ?: return@coroutineScope emptyList()
        metadata.postLinks.map { link -> async { discoverPost(link) } }.awaitAll().filterNotNull()
            .filter { handle.equals(it.pageHandle, true) }.distinctBy { it.id }
    }

    suspend fun loadPublicFeed(handles: List<String>): Pair<List<FacebookPublicPageProfile>, List<FacebookPublicPost>> =
        withContext(Dispatchers.IO) {
            val uniqueHandles = handles.ifEmpty { starterPages.map { it.handle } }.distinctBy { it.lowercase() }
            coroutineScope {
                val profilesDeferred = uniqueHandles.map { handle ->
                    async { starterProfile(handle) }
                }
                val postsDeferred = uniqueHandles.map { handle ->
                    async { loadPostsForHandle(handle) }
                }
                val profiles = profilesDeferred.awaitAll()
                val allPosts = postsDeferred.awaitAll().flatten()
                    .distinctBy { it.id }

                // Enrich page avatars/covers from live feed posts when starter URLs are blank
                val firstPostByHandle = allPosts.groupBy { it.pageHandle.lowercase() }
                val enrichedProfiles = profiles.map { profile ->
                    val bucket = firstPostByHandle[profile.handle.lowercase()].orEmpty()
                    val postCover = bucket.firstOrNull { it.imageUrl.isNotBlank() }?.imageUrl.orEmpty()
                    val postAvatar = bucket.firstOrNull { it.pageAvatarUrl.isNotBlank() }?.pageAvatarUrl.orEmpty()
                    profile.copy(
                        avatarUrl = profile.avatarUrl.ifBlank { postAvatar },
                        coverUrl = profile.coverUrl.ifBlank { postCover },
                    )
                }

                // Interleave posts across pages so the Facebook Feed feels fresh & varied
                val grouped = allPosts.groupBy { it.pageHandle.lowercase() }.values.toList()
                val maxLen = grouped.maxOfOrNull { it.size } ?: 0
                val interleaved = buildList {
                    for (i in 0 until maxLen) {
                        for (bucket in grouped) {
                            bucket.getOrNull(i)?.let(::add)
                        }
                    }
                }
                enrichedProfiles to interleaved
            }
        }

    fun licensedVideos(): List<FacebookPublicPost> {
        val spec = starterPages.first { it.handle == "wikipedia" }
        return FeaturedReels.entries.map { (creator, item) ->
            FacebookPublicPost(
                id = "wiki_vid_${item.code}",
                pageHandle = spec.handle,
                pageName = spec.displayName,
                pageAvatarUrl = spec.avatarUrl,
                verified = spec.verified,
                publishedLabel = "",
                publishedSeconds = item.postedAtSeconds,
                title = "@${creator.name} · Wikimedia Commons",
                body = item.caption,
                imageUrl = item.image,
                videoUrl = item.video,
                permalink = item.url,
                facebookPageUrl = "https://www.facebook.com/${spec.handle}/",
                sourceBadge = "Wikimedia Commons",
            )
        }
    }

    suspend fun loadPostsForHandle(handle: String): List<FacebookPublicPost> = withContext(Dispatchers.IO) {
        val spec = starterPages.firstOrNull { it.handle.equals(handle, ignoreCase = true) }
        val posts = mutableListOf<FacebookPublicPost>()

        if (spec != null) {
            when {
                spec.handle.equals("wikipedia", ignoreCase = true) -> {
                    // Licensed Wikimedia Commons public videos first (playable in Feed & Watch tab)
                    posts += licensedVideos()
                    spec.rssFeedUrl?.let { url ->
                        posts += fetchRssOrAtomPosts(url, spec, limit = 6)
                    }
                }

                spec.handle.equals("beholdsocial", ignoreCase = true) -> {
                    val published = runCatching { PublishedFeed.profile() }.getOrNull()
                    published?.items?.take(6)?.forEach { item ->
                        posts += FacebookPublicPost(
                            id = "behold_${item.code}",
                            pageHandle = spec.handle,
                            pageName = spec.displayName,
                            pageAvatarUrl = published.avatar.ifBlank { spec.avatarUrl },
                            verified = spec.verified,
                            publishedLabel = "",
                            publishedSeconds = item.postedAtSeconds,
                            title = "",
                            body = item.caption.ifBlank { "Published public showcase media" },
                            imageUrl = item.image,
                            videoUrl = item.video,
                            permalink = item.url,
                            facebookPageUrl = "https://www.facebook.com/${spec.handle}/",
                            sourceBadge = "feeds.behold.so",
                        )
                    }
                }

                spec.rssFeedUrl != null -> {
                    posts += fetchRssOrAtomPosts(spec.rssFeedUrl, spec, limit = 8)
                }
            }
        } else {
            // Custom user-entered Facebook page handle: fetch live Open Graph card if publicly returned
            val pageUrl = "https://www.facebook.com/$handle/"
            val meta = fetchFacebookPageMetadata(pageUrl)
            if (meta != null && !meta.requiresLogin && (meta.description.isNotBlank() || meta.imageUrl.isNotBlank())) {
                val pageTitle = meta.title
                    .replace(Regex("\\s*[|\\-–]\\s*Facebook\\s*$", RegexOption.IGNORE_CASE), "")
                    .ifBlank { handle }
                posts += FacebookPublicPost(
                    id = "fb_og_${handle.lowercase()}",
                    pageHandle = handle,
                    pageName = pageTitle,
                    pageAvatarUrl = meta.imageUrl,
                    verified = false,
                    publishedLabel = "Public preview",
                    title = pageTitle,
                    body = meta.description.ifBlank { "Public Facebook page metadata fetched without sign-in." },
                    imageUrl = meta.imageUrl,
                    videoUrl = "",
                    permalink = meta.canonicalUrl.takeIf(::isFacebookPage) ?: pageUrl,
                    facebookPageUrl = pageUrl,
                    sourceBadge = "facebook.com OG",
                )
            }
        }
        posts
    }

    private fun fetchRssOrAtomPosts(
        feedUrl: String,
        spec: FacebookStarterSpec,
        limit: Int,
    ): List<FacebookPublicPost> {
        val request = Request.Builder()
            .url(feedUrl)
            .header("User-Agent", VISTA_FEED_USER_AGENT)
            .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml;q=0.9")
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val xml = response.body?.string().orEmpty()
                parseRssOrAtomXml(xml, spec, limit)
            }
        } catch (_: IOException) {
            emptyList()
        }
    }

    internal fun parseRssOrAtomXml(
        xml: String,
        spec: FacebookStarterSpec,
        limit: Int = 8,
    ): List<FacebookPublicPost> {
        val itemRegex = Regex("<(?:item|entry)\\b[^>]*>(.*?)</(?:item|entry)>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val matches = itemRegex.findAll(xml).take(limit).toList()
        return matches.mapIndexedNotNull { idx, match ->
            val block = match.groupValues[1]
            val rawTitle = extractXmlTag(block, "title")
            val rawDesc = extractXmlTag(block, "description")
                .ifBlank { extractXmlTag(block, "summary") }
                .ifBlank { extractXmlTag(block, "content") }
            val link = extractXmlTag(block, "link")
                .ifBlank { extractAtomLinkHref(block) }
                .ifBlank { "https://www.facebook.com/${spec.handle}/" }
            val pubDate = extractXmlTag(block, "pubDate")
                .ifBlank { extractXmlTag(block, "published") }
            val imageUrl = extractFeedImageUrl(block, rawDesc)

            val cleanTitle = cleanHtmlText(rawTitle)
            val cleanBody = cleanHtmlText(rawDesc).take(460)
            if (cleanTitle.isBlank() && cleanBody.isBlank()) return@mapIndexedNotNull null

            val displayBody = when {
                cleanBody.isBlank() -> cleanTitle
                cleanTitle.isBlank() -> cleanBody
                cleanBody.startsWith(cleanTitle, ignoreCase = true) -> cleanBody
                else -> "$cleanTitle\n\n$cleanBody"
            }
            FacebookPublicPost(
                id = "${spec.handle.lowercase()}_${link.hashCode()}_$idx",
                pageHandle = spec.handle,
                pageName = spec.displayName,
                pageAvatarUrl = spec.avatarUrl,
                verified = spec.verified,
                publishedLabel = formatShortFeedDate(pubDate),
                publishedSeconds = publishedSeconds(pubDate),
                title = cleanTitle,
                body = displayBody,
                imageUrl = imageUrl,
                videoUrl = "",
                permalink = link,
                facebookPageUrl = "https://www.facebook.com/${spec.handle}/",
                sourceBadge = spec.sourceBadge,
            )
        }
    }

    private fun extractMetaContent(html: String, key: String): String? {
        val escaped = Regex.escape(key)
        val tag = Regex("""<meta\b[^>]*\b(?:property|name)\s*=\s*["']$escaped["'][^>]*>""", RegexOption.IGNORE_CASE)
            .find(html)?.value ?: return null
        return Regex("""\bcontent\s*=\s*(?:"([^"]*)"|'([^']*)')""", RegexOption.IGNORE_CASE)
            .find(tag)?.groupValues?.drop(1)?.firstOrNull { it.isNotBlank() }?.trim()
    }

    private fun extractHtmlTagContent(html: String, tag: String): String? =
        Regex("""<$tag\b[^>]*>(.*?)</$tag>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.getOrNull(1)?.trim()

    private fun extractJsonLdSummary(html: String): Triple<String, String, String> {
        val scriptRegex = Regex(
            """<script[^>]+type\s*=\s*["']application/ld\+json["'][^>]*>(.*?)</script>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
        scriptRegex.findAll(html).forEach { match ->
            val raw = match.groupValues[1].trim()
            val obj = runCatching { JSONObject(raw) }.getOrNull()
                ?: runCatching { JSONArray(raw).optJSONObject(0) }.getOrNull()
                ?: return@forEach
            val name = obj.optString("name").orEmpty()
            val desc = obj.optString("description").orEmpty()
            val image = when (val img = obj.opt("image")) {
                is String -> img
                is JSONObject -> img.optString("url")
                is JSONArray -> img.optString(0)
                else -> ""
            }
            if (name.isNotBlank() || desc.isNotBlank()) return Triple(name, desc, image)
        }
        return Triple("", "", "")
    }

    private fun extractXmlTag(block: String, tag: String): String {
        val match = Regex("""<$tag\b[^>]*>(.*?)</$tag>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .find(block)?.groupValues?.getOrNull(1).orEmpty()
        return match.replace(Regex("^\\s*<!\\[CDATA\\["), "").replace(Regex("]]>\\s*$"), "").trim()
    }

    private fun extractAtomLinkHref(block: String): String =
        Regex("""<link[^>]+href\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(block)?.groupValues?.getOrNull(1)?.trim().orEmpty()

    private fun extractFeedImageUrl(block: String, rawHtmlDescription: String): String {
        val candidates = listOf(
            Regex("""<enclosure[^>]+url\s*=\s*["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""<media:(?:content|thumbnail)[^>]+url\s*=\s*["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""<img[^>]+src\s*=\s*["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE),
        )
        for (regex in candidates) {
            val found = regex.find(block)?.groupValues?.getOrNull(1)
                ?: regex.find(decodeHtmlEntities(rawHtmlDescription))?.groupValues?.getOrNull(1)
            if (!found.isNullOrBlank()) {
                return decodeHtmlEntities(found)
            }
        }
        return ""
    }

    private fun cleanHtmlText(raw: String): String {
        val unescaped = decodeHtmlEntities(raw)
        return unescaped
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("</p\\s*>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]+>"), " ")
            .replace(Regex("[ \\t\\x0B\\f\\r]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    internal fun decodeHtmlEntities(input: String): String = input
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&#x27;", "'")
        .replace("&#x2F;", "/")
        .replace("&nbsp;", " ")

    private fun formatShortFeedDate(rawDate: String): String {
        val trimmed = rawDate.trim()
        if (trimmed.isBlank()) return "Public"
        // Extract crisp short date like "12 Dec" or "2026-12-12"
        val rfcMatch = Regex("""\b(\d{1,2}\s+[A-Za-z]{3})\b""").find(trimmed)
        if (rfcMatch != null) return rfcMatch.groupValues[1]
        val isoMatch = Regex("""^(\d{4}-\d{2}-\d{2})""").find(trimmed)
        if (isoMatch != null) return isoMatch.groupValues[1]
        return trimmed.take(12)
    }
}

internal object FacebookLocalStore {
    private const val PREFS_NAME = "vista_fb_state"
    private const val KEY_FOLLOWED = "followed_pages"
    private const val KEY_SAVED = "saved_posts"
    private const val KEY_REACTIONS = "post_reactions"

    fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun readFollowed(prefs: SharedPreferences): List<String> {
        val stored = prefs.getStringSet(KEY_FOLLOWED, null)
        return if (stored == null) {
            FacebookPublicFeed.starterPages.map { it.handle }
        } else {
            stored.toList().sortedBy { it.lowercase() }
        }
    }

    fun writeFollowed(context: Context, pages: Collection<String>) {
        prefs(context).edit().putStringSet(KEY_FOLLOWED, pages.toSet()).apply()
    }

    fun readSaved(prefs: SharedPreferences): Set<String> =
        prefs.getStringSet(KEY_SAVED, emptySet()).orEmpty().toSet()

    fun writeSaved(context: Context, saved: Set<String>) {
        prefs(context).edit().putStringSet(KEY_SAVED, saved).apply()
    }

    fun readReactions(prefs: SharedPreferences): Map<String, FacebookReaction> {
        val entries = prefs.getStringSet(KEY_REACTIONS, emptySet()).orEmpty()
        return buildMap {
            for (raw in entries) {
                val sep = raw.lastIndexOf("::")
                if (sep > 0) {
                    val postId = raw.substring(0, sep)
                    val reaction = FacebookReaction.fromKey(raw.substring(sep + 2))
                    if (reaction != null) put(postId, reaction)
                }
            }
        }
    }

    fun writeReactions(context: Context, reactions: Map<String, FacebookReaction>) {
        val serialized = reactions.entries.map { "${it.key}::${it.value.key}" }.toSet()
        prefs(context).edit().putStringSet(KEY_REACTIONS, serialized).apply()
    }
}

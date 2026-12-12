package com.mustafashakir.peek.data.instagram

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Signed-out Desktop-UA Chromium WebView profile & Reels extractor.
 *
 * Why this exists:
 * Bare HTTP calls to `api/v1/users/web_profile_info` or `/embed/` without JS execution frequently
 * receive HTTP 429 or an unhydrated client-side shell (`httpErrorPage`). Loading the public
 * desktop web route (`https://www.instagram.com/<username>/reels/` and `/<username>/`) inside a
 * standard signed-out Chromium WebView allows Instagram's public web bundle to hydrate its
 * Reels/posts grid and embedded Relay JSON scripts.
 *
 * Security & policy invariants:
 * - Strictly signed-out (`thirdPartyCookies = false`, no credentials or session spoofing).
 * - Never interacts with, submits, or bypasses login walls, rate-limit pages, or CAPTCHAs.
 * - Serialized with a mutex so at most one background WebView runs at a time.
 */
internal class DesktopWebProfileLoader(
    context: Context,
    private val perRouteTimeoutMillis: Long = DEFAULT_ROUTE_TIMEOUT_MILLIS,
    private val pollIntervalMillis: Long = DEFAULT_POLL_INTERVAL_MILLIS,
) {
    private val applicationContext = context.applicationContext
    private val mutex = Mutex()

    suspend fun loadProfile(username: String): Profile? {
        val clean = username.trim().removePrefix("@").lowercase()
        if (!PublicFeed.handle.matches(clean) || clean == "." || clean == "..") return null

        return mutex.withLock {
            val reelsUrl = "https://www.instagram.com/$clean/reels/"
            val fromReelsTab = loadSingleRoute(
                username = clean,
                targetUrl = reelsUrl,
                defaultReelRoute = true,
            )
            if (fromReelsTab != null && (fromReelsTab.items.isNotEmpty() || fromReelsTab.privateAccount)) {
                // Also try main profile briefly only if we found zero Reels or want to enrich,
                // otherwise return immediately so UI feels snappy.
                return@withLock fromReelsTab
            }

            val overviewUrl = "https://www.instagram.com/$clean/"
            val fromOverview = loadSingleRoute(
                username = clean,
                targetUrl = overviewUrl,
                defaultReelRoute = false,
            )
            when {
                fromOverview != null && fromOverview.items.isNotEmpty() -> fromOverview
                fromReelsTab != null -> fromReelsTab
                else -> fromOverview
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun loadSingleRoute(
        username: String,
        targetUrl: String,
        defaultReelRoute: Boolean,
    ): Profile? = withContext(Dispatchers.Main.immediate) {
        withTimeoutOrNull(perRouteTimeoutMillis) {
            suspendCancellableCoroutine { continuation ->
                val handler = Handler(Looper.getMainLooper())
                val webView = WebView(applicationContext)
                var pageFinished = false
                var evaluating = false
                var completed = false
                var pollCount = 0
                var scrollTicks = 0
                var bestProfile: Profile? = null

                fun cleanup() {
                    handler.removeCallbacksAndMessages(null)
                    runCatching {
                        webView.stopLoading()
                        webView.webViewClient = WebViewClient()
                        webView.loadUrl("about:blank")
                        webView.clearHistory()
                        webView.removeAllViews()
                        webView.destroy()
                    }
                }

                fun finish(result: Profile?) {
                    if (completed) return
                    completed = true
                    cleanup()
                    if (continuation.isActive) continuation.resume(result)
                }

                lateinit var poll: Runnable
                poll = Runnable {
                    if (completed || !pageFinished || evaluating) return@Runnable
                    evaluating = true
                    pollCount++
                    webView.evaluateJavascript(EXTRACT_PROFILE_SCRIPT) { rawResult ->
                        evaluating = false
                        if (completed) return@evaluateJavascript
                        val decoded = decodeJsString(rawResult)
                        val parsed = decoded?.let {
                            parseExtractedProfileJson(
                                username = username,
                                rawJson = it,
                                defaultReelRoute = defaultReelRoute,
                            )
                        }
                        if (parsed != null) {
                            bestProfile = mergeProfiles(bestProfile, parsed)
                        }

                        val currentBest = bestProfile
                        if (currentBest?.privateAccount == true) {
                            finish(currentBest)
                            return@evaluateJavascript
                        }

                        val loginRedirect = decoded?.contains("\"loginWall\":true") == true &&
                            (currentBest == null || currentBest.items.isEmpty())
                        if (loginRedirect && pollCount >= 2) {
                            finish(currentBest)
                            return@evaluateJavascript
                        }

                        if (currentBest != null && currentBest.items.isNotEmpty()) {
                            if (scrollTicks < MAX_SCROLL_TICKS) {
                                scrollTicks++
                                webView.evaluateJavascript(
                                    "(function(){ window.scrollBy(0, 1500); return true; })();",
                                    null,
                                )
                                handler.postDelayed(poll, SCROLL_HYDRATE_DELAY_MILLIS)
                            } else {
                                finish(currentBest)
                            }
                        } else if (pollCount >= MAX_EMPTY_POLLS) {
                            finish(currentBest)
                        } else {
                            handler.postDelayed(poll, pollIntervalMillis)
                        }
                    }
                }

                webView.settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    userAgentString = DESKTOP_CHROME_USER_AGENT
                    allowFileAccess = false
                    allowContentAccess = false
                    javaScriptCanOpenWindowsAutomatically = false
                    setSupportMultipleWindows(false)
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    cacheMode = WebSettings.LOAD_DEFAULT
                    loadsImagesAutomatically = false // Faster metadata & DOM link hydration!
                }
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(webView, false)

                webView.webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                        pageFinished = false
                    }

                    override fun onPageFinished(view: WebView, url: String) {
                        if (completed) return
                        val uri = runCatching { Uri.parse(url) }.getOrNull()
                        val path = uri?.path.orEmpty()
                        if (path.startsWith("/accounts/login") || path.startsWith("/challenge")) {
                            finish(bestProfile)
                            return
                        }
                        pageFinished = true
                        handler.removeCallbacks(poll)
                        handler.postDelayed(poll, INITIAL_HYDRATE_DELAY_MILLIS)
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView,
                        request: WebResourceRequest,
                    ): Boolean {
                        if (!request.isForMainFrame) return false
                        val reqUri = request.url
                        val scheme = reqUri.scheme.orEmpty().lowercase()
                        if (scheme != "https") return true
                        val host = reqUri.host.orEmpty().lowercase()
                        if (host !in ALLOWED_HOSTS) return true
                        val path = reqUri.path.orEmpty()
                        if (path.startsWith("/accounts/login") || path.startsWith("/challenge")) {
                            finish(bestProfile)
                            return true
                        }
                        return false
                    }

                    override fun onReceivedError(
                        view: WebView,
                        request: WebResourceRequest,
                        error: WebResourceError,
                    ) {
                        if (request.isForMainFrame) finish(bestProfile)
                    }

                    override fun onReceivedHttpError(
                        view: WebView,
                        request: WebResourceRequest,
                        errorResponse: WebResourceResponse,
                    ) {
                        if (request.isForMainFrame && errorResponse.statusCode >= 400) {
                            finish(bestProfile)
                        }
                    }

                    override fun onRenderProcessGone(
                        view: WebView,
                        detail: RenderProcessGoneDetail,
                    ): Boolean {
                        finish(bestProfile)
                        return true
                    }
                }

                continuation.invokeOnCancellation {
                    if (Looper.myLooper() == Looper.getMainLooper()) {
                        if (!completed) {
                            completed = true
                            cleanup()
                        }
                    } else {
                        handler.post {
                            if (!completed) {
                                completed = true
                                cleanup()
                            }
                        }
                    }
                }

                webView.loadUrl(targetUrl)
            }
        }
    }

    companion object {
        const val DESKTOP_CHROME_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
                "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Safari/537.36"

        private const val DEFAULT_ROUTE_TIMEOUT_MILLIS = 11_000L
        private const val DEFAULT_POLL_INTERVAL_MILLIS = 650L
        private const val INITIAL_HYDRATE_DELAY_MILLIS = 450L
        private const val SCROLL_HYDRATE_DELAY_MILLIS = 700L
        private const val MAX_SCROLL_TICKS = 2
        private const val MAX_EMPTY_POLLS = 9

        private val ALLOWED_HOSTS = setOf(
            "instagram.com",
            "www.instagram.com",
            "m.instagram.com",
            "instagr.am",
        )

        private val POST_PATH_REGEX =
            Regex("""^(?:([A-Za-z0-9._]{1,30})/)?(reel|reels|p|tv)/([A-Za-z0-9_-]{5,32})/?$""")
        private val SHORTCODE_REGEX = Regex("[A-Za-z0-9_-]{5,32}")

        private val EXTRACT_PROFILE_SCRIPT = """
            (function() {
                try {
                    var loc = window.location ? window.location.href : '';
                    var path = window.location ? window.location.pathname : '';
                    var ogImg = document.querySelector('meta[property="og:image"]');
                    var ogDesc = document.querySelector('meta[property="og:description"]');
                    var ogTitle = document.querySelector('meta[property="og:title"]');
                    var bodyText = (document.body && document.body.innerText) ? document.body.innerText.slice(0, 2500) : '';
                    var loginWall = path.indexOf('/accounts/login') === 0 || path.indexOf('/challenge') === 0;
                    var privatePage = /this account is private/i.test(bodyText);

                    var anchors = [];
                    var aNodes = document.querySelectorAll('a[href]');
                    for (var i = 0; i < aNodes.length && anchors.length < 160; i++) {
                        var a = aNodes[i];
                        var rawHref = a.getAttribute('href') || a.href || '';
                        if (!rawHref) continue;
                        if (!/\/(reel|reels|p|tv)\//i.test(rawHref)) continue;
                        var imgEl = a.querySelector('img');
                        var imgSrc = imgEl ? (imgEl.currentSrc || imgEl.getAttribute('src') || '') : '';
                        if (!imgSrc) {
                            var bgEl = a.querySelector('[style*="background-image"]');
                            if (bgEl) {
                                var m = (bgEl.getAttribute('style') || '').match(/url\(["']?(https:\/\/[^"')]+)["']?\)/i);
                                if (m) imgSrc = m[1];
                            }
                        }
                        var alt = imgEl ? (imgEl.getAttribute('alt') || '') : '';
                        var text = (a.getAttribute('aria-label') || a.innerText || '').trim().slice(0, 180);
                        var html = a.innerHTML || '';
                        var isVideoHint = /\/(reel|reels|tv)\//i.test(rawHref) ||
                            /reel|clip|video|play/i.test(html) ||
                            /reel|clip|video/i.test(text);
                        anchors.push({
                            datetime: a.querySelector('time[datetime]')?.getAttribute('datetime') || '',
                            href: rawHref,
                            img: imgSrc,
                            alt: alt.slice(0, 240),
                            text: text,
                            videoHint: isVideoHint
                        });
                    }

                    var scripts = [];
                    var sNodes = document.querySelectorAll('script[type="application/json"]');
                    for (var j = 0; j < sNodes.length && scripts.length < 10; j++) {
                        var content = sNodes[j].textContent || '';
                        if (!content || content.length > 900000) continue;
                        if (content.indexOf('shortcode') !== -1 ||
                            content.indexOf('edge_owner_to_timeline_media') !== -1 ||
                            content.indexOf('xdt_api__v1__clips') !== -1 ||
                            content.indexOf('video_versions') !== -1 ||
                            content.indexOf('"product_type":"clips"') !== -1) {
                            scripts.push(content);
                        }
                    }

                    return JSON.stringify({
                        href: loc,
                        title: document.title || '',
                        ogImage: ogImg ? (ogImg.getAttribute('content') || '') : '',
                        ogDesc: ogDesc ? (ogDesc.getAttribute('content') || '') : '',
                        ogTitle: ogTitle ? (ogTitle.getAttribute('content') || '') : '',
                        loginWall: loginWall,
                        privatePage: privatePage,
                        anchors: anchors,
                        scripts: scripts
                    });
                } catch (e) {
                    return JSON.stringify({ error: String(e) });
                }
            })();
        """.trimIndent()

        private val lenientJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        internal fun decodeJsString(encoded: String?): String? {
            if (encoded.isNullOrBlank() || encoded == "null") return null
            return runCatching {
                (lenientJson.parseToJsonElement(encoded) as? JsonPrimitive)?.contentOrNull
            }.getOrNull()
        }

        internal fun mergeProfiles(previous: Profile?, latest: Profile): Profile {
            if (previous == null) return latest
            if (latest.privateAccount) return latest
            val combined = linkedMapOf<String, FeedItem>()
            for (item in previous.items) combined[item.code] = item
            for (item in latest.items) {
                val old = combined[item.code]
                combined[item.code] = if (old == null) item else mergeFeedItem(old, item)
            }
            val mergedList = combined.values.toList()
            val reelsCount = mergedList.count { it.reel || it.video.isNotBlank() || it.children.isNotEmpty() }
            return Profile(
                name = latest.name,
                avatar = latest.avatar.ifBlank { previous.avatar },
                items = mergedList,
                id = latest.id.ifBlank { previous.id },
                accessible = previous.accessible || latest.accessible,
                message = if (mergedList.isNotEmpty()) {
                    "Found $reelsCount Reels · ${mergedList.size} public posts"
                } else {
                    latest.message ?: previous.message
                },
                privateAccount = latest.privateAccount,
            )
        }

        private fun mergeFeedItem(a: FeedItem, b: FeedItem): FeedItem = FeedItem(
            code = a.code,
            image = b.image.ifBlank { a.image },
            caption = b.caption.ifBlank { a.caption },
            reel = a.reel || b.reel,
            video = b.video.ifBlank { a.video },
            children = if (b.children.size > a.children.size) b.children else a.children,
            linkOverride = b.linkOverride.ifBlank { a.linkOverride },
            postedAtSeconds = b.postedAtSeconds.takeIf { it > 0 } ?: a.postedAtSeconds,
        )

        /**
         * Pure JVM-testable parser that converts the Desktop WebView JSON snapshot into a [Profile].
         */
        internal fun parseExtractedProfileJson(
            username: String,
            rawJson: String,
            defaultReelRoute: Boolean = true,
        ): Profile? {
            val cleanUser = username.trim().removePrefix("@").lowercase()
            val root = runCatching { lenientJson.parseToJsonElement(rawJson) as? JsonObject }.getOrNull()
                ?: return null
            if (root.containsKey("error")) return null

            val itemsByCode = linkedMapOf<String, FeedItem>()
            var resolvedAvatar = root.str("ogImage")
                .trim()
                .takeIf { it.startsWith("https://") && !it.contains("rsrc.php") && !it.contains("instagram_logo") }
                .orEmpty()
            var resolvedId = ""
            var isPrivate = root.bool("privatePage")

            // 1. Parse embedded Relay / Polaris JSON scripts first (richest metadata + video URLs)
            val scripts = root["scripts"] as? JsonArray
            if (scripts != null) {
                for (scriptEl in scripts) {
                    val scriptBody = (scriptEl as? JsonPrimitive)?.contentOrNull.orEmpty()
                    if (scriptBody.isBlank()) continue
                    val parsedTree = runCatching { lenientJson.parseToJsonElement(scriptBody) }.getOrNull() ?: continue
                    val collector = RelayCollector(cleanUser, defaultReelRoute)
                    collector.walk(parsedTree, 0)
                    if (collector.isPrivateOwner) isPrivate = true
                    if (collector.ownerAvatar.isNotBlank()) resolvedAvatar = collector.ownerAvatar
                    if (collector.ownerId.isNotBlank()) resolvedId = collector.ownerId
                    for (item in collector.items.values) {
                        val old = itemsByCode[item.code]
                        itemsByCode[item.code] = if (old == null) item else mergeFeedItem(old, item)
                    }
                }
            }

            // 2. Parse rendered DOM <a> post/reel cards
            val anchors = root["anchors"] as? JsonArray
            if (anchors != null) {
                for (anchorEl in anchors) {
                    val a = anchorEl as? JsonObject ?: continue
                    val rawHref = a.str("href").trim()
                    if (rawHref.isBlank()) continue
                    val path = extractCleanPath(rawHref) ?: continue
                    val match = POST_PATH_REGEX.matchEntire(path) ?: continue
                    val ownerPrefix = match.groupValues[1]
                    if (ownerPrefix.isNotBlank() && !ownerPrefix.equals(cleanUser, ignoreCase = true)) {
                        continue
                    }
                    val routeKind = match.groupValues[2].lowercase()
                    val code = match.groupValues[3]
                    val img = a.str("img").trim().replace("&amp;", "&")
                        .takeIf { it.startsWith("https://") }
                        .orEmpty()
                    val caption = a.str("alt").trim()
                        .ifBlank { a.str("text").trim() }
                    val isReel = defaultReelRoute ||
                        routeKind == "reel" ||
                        routeKind == "reels" ||
                        routeKind == "tv" ||
                        a.bool("videoHint")
                    val candidate = FeedItem(
                        code = code,
                        image = img,
                        caption = caption,
                        reel = isReel,
                        video = "",
                        postedAtSeconds = runCatching { java.time.Instant.parse(a.str("datetime")).epochSecond }.getOrDefault(0L),
                    )
                    val old = itemsByCode[code]
                    itemsByCode[code] = if (old == null) candidate else mergeFeedItem(old, candidate)
                }
            }

            if (isPrivate && itemsByCode.isEmpty()) {
                return Profile(
                    name = cleanUser,
                    avatar = resolvedAvatar,
                    items = emptyList(),
                    id = resolvedId,
                    accessible = false,
                    message = "This account is private.",
                    privateAccount = true,
                )
            }

            if (itemsByCode.isEmpty()) return null

            val finalItems = itemsByCode.values.toList()
            val reelsCount = finalItems.count { it.reel || it.video.isNotBlank() || it.children.isNotEmpty() }
            return Profile(
                name = cleanUser,
                avatar = resolvedAvatar,
                items = finalItems,
                id = resolvedId,
                accessible = true,
                message = "Found $reelsCount Reels · ${finalItems.size} public posts",
            )
        }

        private fun JsonObject.str(key: String): String {
            val prim = this[key] as? JsonPrimitive ?: return ""
            return if (prim.isString) prim.contentOrNull.orEmpty()
            else prim.contentOrNull?.takeUnless { it == "null" }.orEmpty()
        }

        private fun JsonObject.bool(key: String): Boolean =
            (this[key] as? JsonPrimitive)?.booleanOrNull ?: false

        private fun JsonObject.intVal(key: String): Int =
            (this[key] as? JsonPrimitive)?.intOrNull ?: 0

        private fun extractCleanPath(rawHref: String): String? {
            val withoutQuery = rawHref.substringBefore('?').substringBefore('#').trim()
            val path = when {
                withoutQuery.startsWith("https://", ignoreCase = true) ||
                    withoutQuery.startsWith("http://", ignoreCase = true) -> {
                    val hostAndRest = withoutQuery.substringAfter("://")
                    val host = hostAndRest.substringBefore('/').lowercase()
                    if (host !in ALLOWED_HOSTS) return null
                    hostAndRest.substringAfter('/', "")
                }
                withoutQuery.startsWith("/") -> withoutQuery.trimStart('/')
                else -> withoutQuery
            }
            return path.trim('/')
        }

        private class RelayCollector(
            private val targetUser: String,
            private val defaultReelRoute: Boolean,
        ) {
            val items = linkedMapOf<String, FeedItem>()
            var ownerAvatar: String = ""
            var ownerId: String = ""
            var isPrivateOwner: Boolean = false
            private var visitedNodes = 0

            fun walk(node: JsonElement?, depth: Int) {
                if (node == null || depth > 45 || visitedNodes++ > 18_000) return
                when (node) {
                    is JsonObject -> {
                        val nodeUser = node.str("username")
                        if (nodeUser.equals(targetUser, ignoreCase = true)) {
                            if (node.bool("is_private")) isPrivateOwner = true
                            val pic = node.str("profile_pic_url_hd").ifBlank { node.str("profile_pic_url") }
                            if (pic.startsWith("https://") && ownerAvatar.isBlank()) ownerAvatar = pic
                            val uid = node.str("id").ifBlank { node.str("pk") }
                            if (uid.matches(Regex("[0-9]+")) && ownerId.isBlank()) ownerId = uid
                        }

                        val mediaNode = (node["media"] as? JsonObject) ?: node
                        tryExtractMediaObject(mediaNode)

                        for (child in node.values) {
                            walk(child, depth + 1)
                        }
                    }

                    is JsonArray -> {
                        for (child in node) {
                            walk(child, depth + 1)
                        }
                    }

                    else -> Unit
                }
            }

            private fun tryExtractMediaObject(obj: JsonObject) {
                val code = obj.str("shortcode").ifBlank { obj.str("code") }
                if (!SHORTCODE_REGEX.matches(code)) return

                val ownerObj = (obj["user"] as? JsonObject) ?: (obj["owner"] as? JsonObject)
                val ownerUsername = ownerObj?.str("username").orEmpty()
                if (ownerUsername.isNotBlank() && !ownerUsername.equals(targetUser, ignoreCase = true)) {
                    return
                }
                if (ownerObj?.bool("is_private") == true) return

                val image = obj.str("display_url")
                    .ifBlank { obj.str("display_uri") }
                    .ifBlank { obj.str("thumbnail_src") }
                    .ifBlank {
                        (((obj["image_versions2"] as? JsonObject)
                            ?.get("candidates") as? JsonArray)
                            ?.firstOrNull() as? JsonObject)
                            ?.str("url")
                            .orEmpty()
                    }
                    .takeIf { it.startsWith("https://") }
                    .orEmpty()

                val video = obj.str("video_url")
                    .ifBlank {
                        ((obj["video_versions"] as? JsonArray)
                            ?.firstOrNull() as? JsonObject)
                            ?.str("url")
                            .orEmpty()
                    }
                    .takeIf { it.startsWith("https://") }
                    .orEmpty()

                val typeName = obj.str("__typename")
                val isVideoOrClips = defaultReelRoute ||
                    obj.str("product_type").equals("clips", ignoreCase = true) ||
                    obj.bool("is_video") ||
                    obj.intVal("media_type") == 2 ||
                    video.isNotBlank() ||
                    typeName.contains("Video", ignoreCase = true) ||
                    obj.containsKey("clips_metadata")

                val looksLikeMedia = image.isNotBlank() ||
                    video.isNotBlank() ||
                    obj.containsKey("media_type") ||
                    obj.containsKey("product_type") ||
                    obj.containsKey("image_versions2") ||
                    obj.containsKey("clips_metadata") ||
                    typeName.startsWith("Graph") ||
                    typeName.startsWith("XDT")
                if (!looksLikeMedia) return

                val caption = (obj["caption"] as? JsonObject)?.str("text")
                    ?: (((((obj["edge_media_to_caption"] as? JsonObject)
                        ?.get("edges") as? JsonArray)
                        ?.firstOrNull() as? JsonObject)
                        ?.get("node") as? JsonObject)
                        ?.str("text"))
                    ?: obj.str("accessibility_caption")

                val item = FeedItem(
                    code = code,
                    image = image,
                    caption = caption,
                    reel = isVideoOrClips,
                    video = video,
                    postedAtSeconds = obj.str("taken_at").toLongOrNull()?.takeIf { it > 0 }
                        ?: obj.str("taken_at_timestamp").toLongOrNull() ?: 0L,
                )
                val existing = items[code]
                items[code] = if (existing == null) item else mergeFeedItem(existing, item)
            }
        }
    }
}

package com.mustafashakir.peek.data.discovery

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.view.View
import android.webkit.*
import com.mustafashakir.peek.data.facebook.*
import com.mustafashakir.peek.data.instagram.*
import java.net.URI
import java.net.URLEncoder
import kotlin.coroutines.resume
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

internal enum class SearchSite(val label: String, val template: String) {
    GOOGLE("Google", "https://www.google.com/search?q={query}"),
    BRAVE("Brave", "https://search.brave.com/search?q={query}"),
    YAHOO("Yahoo", "https://search.yahoo.com/search?p={query}"),
    BING("Bing", "https://www.bing.com/search?q={query}"),
    DDG("DuckDuckGo", "https://duckduckgo.com/?q={query}"),
    CUSTOM("Custom", ""),
}

internal data class DesktopAccountSearchOutcome(
    val accounts: List<PublicSearchAccount>,
    val blockedOrFailed: Boolean,
    val siteLabel: String,
)

/** Same desktop Chromium settings and DOM collector for interactive, Explore and scheduled searches. */
internal object DesktopSearch {
    private val CHALLENGE_PATH_PATTERNS = listOf(
        "/sorry/",
        "/cdn-cgi/challenge",
        "/challenge/",
        "/captcha",
    )

    internal fun isChallengeOrBlockedUrl(rawUrl: String): Boolean {
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return false
        val path = uri.rawPath.orEmpty().lowercase()
        val query = uri.rawQuery.orEmpty().lowercase()
        return CHALLENGE_PATH_PATTERNS.any { path.contains(it) } ||
            query.contains("captcha") ||
            path.endsWith("/sorry")
    }
    private val browserSlot = Mutex()
    private fun prefs(context: Context) = context.getSharedPreferences("vista_discovery", 0)
    fun site(context: Context) = SearchSite.entries.find { it.name == prefs(context).getString("engine", null) }
        ?: SearchSite.BRAVE
    fun template(context: Context) = prefs(context).getString("template", "").orEmpty()

    fun searchUrl(template: String, query: String): String? {
        if (template.length > 2048 || template.split("{query}").size != 2 ||
            "{query}" in template.substringAfter("://").substringBefore('/')) return null
        val target = template.replace("{query}", URLEncoder.encode(query.trim().take(220), "UTF-8"))
        val uri = runCatching { URI(target) }.getOrNull() ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (uri.scheme != "https" || uri.userInfo != null || uri.port !in listOf(-1, 443) ||
            !host.contains('.') || host.endsWith(".local") || host.all { it.isDigit() || it == '.' }) return null
        return uri.toASCIIString()
    }

    fun select(context: Context, selected: SearchSite, custom: String): Boolean {
        if (selected == SearchSite.CUSTOM && searchUrl(custom.trim(), "check") == null) return false
        val edit = prefs(context).edit().putString("engine", selected.name)
        if (selected == SearchSite.CUSTOM) edit.putString("template", custom.trim())
        edit.apply()
        return true
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun configure(view: WebView) {
        view.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            userAgentString = DesktopWebProfileLoader.DESKTOP_CHROME_USER_AGENT
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            mediaPlaybackRequiresUserGesture = true
            setGeolocationEnabled(false)
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(view, false)
    }

    // Keep a desktop layout even for responsive pages that set width=device-width.
    const val VIEWPORT_JS = """
        (function() {
            var m = document.querySelector('meta[name="viewport"]');
            if (!m && document.head) {
                m = document.createElement('meta'); m.name = 'viewport'; document.head.appendChild(m);
            }
            if (m) m.content = 'width=1280, minimum-scale=0.1, maximum-scale=5, user-scalable=yes';
        })();
    """

    // No site-specific class names. Bound the bridge payload and collect only public result links.
    const val SCAN_JS = """
        (function() {
            var links = [], seen = new Set();
            function add(raw, text, img) {
                if (!raw || raw.length > 4096 || links.length >= 240) return;
                try {
                    var u = new URL(raw, document.baseURI);
                    if (!/^https?:$/.test(u.protocol) || u.username || u.password || seen.has(u.href)) return;
                    seen.add(u.href);
                    links.push({href:u.href, text:(text||'').replace(/\s+/g,' ').trim().slice(0,200),
                        img:img && img.startsWith('https://') ? img.slice(0,1200) : ''});
                } catch (e) {}
            }
            var nodes = document.querySelectorAll('a[href],area[href],[data-href],[data-url],[data-target-url],[role=link]');
            for (var i=0; i<nodes.length && i<1000 && links.length<240; i++) {
                var a = nodes[i], image = a.querySelector('img');
                var title = a.innerText || a.getAttribute('aria-label') || a.title || (image && image.alt);
                var src = image && (image.currentSrc || image.src);
                add(a.href, title, src);
                ['data-href','data-url','data-target-url'].forEach(function(k){add(a.getAttribute(k),title,src);});
            }
            var bodySample = document.body ? (document.body.innerText || '').slice(0, 900) : '';
            var blockedHint = links.length === 0 &&
                /unusual traffic|automated queries|verify you are human|too many requests|access denied/i.test((document.title || '') + ' ' + bodySample);
            return JSON.stringify({pageUrl:location.href, pageTitle:document.title, links:links,
                blocked:blockedHint, width:window.innerWidth, desktop:!/Android|Mobile/i.test(navigator.userAgent)});
        })();
    """

    private suspend fun WebView.eval(js: String): String? = suspendCancellableCoroutine { wait ->
        evaluateJavascript(js) { if (wait.isActive) wait.resume(DesktopWebProfileLoader.decodeJsString(it)) }
    }

    /** One cancellable off-screen browser, no JavaScript interface, retries or challenge interaction. */
    internal suspend fun render(context: Context, url: String, fixture: String? = null): String? =
        browserSlot.withLock {
            withContext(Dispatchers.Main.immediate) {
                val done = CompletableDeferred<Boolean>()
                val view = WebView(context.applicationContext)
                var gone = false
                try {
                    configure(view)
                    view.settings.loadsImagesAutomatically = false
                    view.measure(View.MeasureSpec.makeMeasureSpec(1280, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(900, View.MeasureSpec.EXACTLY))
                    view.layout(0, 0, 1280, 900)
                    view.webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest): Boolean {
                            if (!request.isForMainFrame) return false
                            val nextUrl = request.url.toString()
                            if (request.url.scheme != "https" || request.url.userInfo != null) return true
                            if (isChallengeOrBlockedUrl(nextUrl)) {
                                done.complete(false)
                                return true
                            }
                            return false
                        }
                        override fun onPageStarted(v: WebView, page: String, favicon: Bitmap?) {
                            if (isChallengeOrBlockedUrl(page)) {
                                v.stopLoading()
                                done.complete(false)
                            }
                        }
                        override fun onPageFinished(v: WebView, page: String) {
                            if (isChallengeOrBlockedUrl(page)) {
                                done.complete(false)
                            } else if (page.startsWith("https://")) {
                                done.complete(true)
                            }
                        }
                        override fun onReceivedError(v: WebView, request: WebResourceRequest, error: WebResourceError) {
                            if (request.isForMainFrame) done.complete(false)
                        }
                        override fun onReceivedHttpError(v: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                            if (request.isForMainFrame) done.complete(false)
                        }
                        override fun onRenderProcessGone(v: WebView, detail: RenderProcessGoneDetail): Boolean {
                            gone = true
                            done.complete(false)
                            return true
                        }
                    }
                    withTimeoutOrNull(14_000L) {
                        if (fixture != null) view.loadDataWithBaseURL(url, fixture, "text/html", "utf-8", null)
                        else view.loadUrl(url)
                        if (!done.await() || gone) return@withTimeoutOrNull null
                        view.eval(VIEWPORT_JS)
                        var latest: String? = null
                        repeat(3) {
                            delay(if (it == 0) 400 else 700)
                            if (gone) return@withTimeoutOrNull null
                            latest = view.eval(SCAN_JS)
                            val parsedObj = runCatching { JSONObject(latest.orEmpty()) }.getOrNull()
                            if (parsedObj?.optBoolean("blocked") == true) return@withTimeoutOrNull null
                            val count = parsedObj?.optJSONArray("links")?.length() ?: 0
                            if (count >= 8 && it > 0) return@withTimeoutOrNull latest
                        }
                        latest
                    }
                } finally {
                    if (!gone) {
                        view.stopLoading()
                        view.webViewClient = WebViewClient()
                    }
                    view.destroy()
                }
            }
        }

    private suspend fun results(context: Context, query: String): String? {
        val engine = site(context)
        val url = searchUrl(engine.template.ifEmpty { template(context) }, query) ?: return null
        return try {
            render(context, url)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun accountsOutcome(
        context: Context,
        query: String,
        limit: Int = 12,
    ): DesktopAccountSearchOutcome {
        val currentSite = site(context)
        val json = results(context, "site:instagram.com " + query.removePrefix("@"))
            ?: return DesktopAccountSearchOutcome(emptyList(), blockedOrFailed = true, siteLabel = currentSite.label)
        val parsed = withContext(Dispatchers.Default) {
            InstagramDiscoveryParser.parseDomScanJson(json).accounts.take(limit).map {
                PublicSearchAccount(
                    it.username,
                    it.title.ifBlank { "@${it.username}" },
                    "Instagram profile",
                    it.avatarUrl,
                    "${currentSite.label} desktop",
                )
            }
        }
        return DesktopAccountSearchOutcome(parsed, blockedOrFailed = false, siteLabel = currentSite.label)
    }

    suspend fun accounts(context: Context, query: String, limit: Int = 12): List<PublicSearchAccount> =
        accountsOutcome(context, query, limit).accounts

    internal fun mediaLinks(rendered: String, facebook: Boolean): List<String> {
        if (!facebook) return InstagramDiscoveryParser.parseDomScanJson(rendered).media
            .filter { it.isReel }.map { it.canonicalUrl }.distinct().take(8)
        val links = runCatching { JSONObject(rendered).getJSONArray("links") }.getOrNull() ?: return emptyList()
        return (0 until links.length()).mapNotNull { i ->
            val raw = links.optJSONObject(i)?.optString("href") ?: return@mapNotNull null
            SearchLinks.social(raw)?.toString()?.takeIf { FacebookPublicFeed.isPostUrl(it) }
        }.distinct().take(8)
    }

    suspend fun media(context: Context, term: String, facebook: Boolean): List<String> {
        val prefix = if (facebook) "site:facebook.com" else "site:instagram.com/reel/"
        val json = results(context, "$prefix $term reels") ?: return emptyList()
        return withContext(Dispatchers.Default) { mediaLinks(json, facebook) }
    }

    suspend fun facebook(context: Context, query: String): List<FacebookPublicPost> {
        val json = results(context, "site:facebook.com $query") ?: return emptyList()
        return withContext(Dispatchers.IO) {
            mediaLinks(json, true).take(6).chunked(3).flatMap { group ->
                group.map { link -> async { FacebookPublicFeed.discoverPost(link) } }.awaitAll().filterNotNull()
            }
        }
    }
}

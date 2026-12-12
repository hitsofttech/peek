package com.mustafashakir.peek.ui.navigation

import android.graphics.Bitmap
import android.view.ViewGroup
import android.widget.FrameLayout
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.mustafashakir.peek.PeekApplication
import com.mustafashakir.peek.data.instagram.DesktopWebProfileLoader
import com.mustafashakir.peek.data.instagram.DiscoveredMediaLink
import com.mustafashakir.peek.data.instagram.InstagramDiscoveryParser
import com.mustafashakir.peek.ui.theme.Inter
import com.mustafashakir.peek.ui.theme.LocalInstagramColors

/** Open a public Instagram page or resolve `/share/...` redirects into native Vista screens. */
@Composable
internal fun PublicPage(
    url: String,
    back: () -> Unit,
    open: (String) -> Unit,
    replace: (String) -> Unit = open,
) {
    val colors = LocalInstagramColors.current
    val context = LocalContext.current
    val library = (context.applicationContext as? PeekApplication)?.library
    var reloadNonce by remember { mutableIntStateOf(0) }
    var loading by remember(url, reloadNonce) { mutableStateOf(true) }
    var failed by remember(url, reloadNonce) { mutableStateOf(false) }
    var discoveredMedia by remember(url, reloadNonce) { mutableStateOf<List<DiscoveredMediaLink>>(emptyList()) }
    var autoIndexedCount by remember(url, reloadNonce) { mutableIntStateOf(0) }
    val isShareRedirect = remember(url) { url.contains("/share/", ignoreCase = true) }
    val ownerFromUrl = remember(url) {
        (instagramDestination(url) as? AccountKey)?.name
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = back)
                    .semantics { contentDescription = "Back" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = if (isShareRedirect) "Resolving Instagram link…" else "instagram.com",
                        color = colors.textPrimary,
                        style = TextStyle(fontFamily = Inter, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    )
                }
                Text(
                    text = url,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Inter, fontSize = 11.sp),
                )
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) { reloadNonce++ }
                    .semantics { contentDescription = "Reload page" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
        if (loading) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(2.5.dp),
                color = colors.accentBlue,
                trackColor = colors.surfaceVariant,
            )
        }
        if (failed) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Could not load this Instagram page without sign-in.",
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                    style = TextStyle(fontFamily = Inter, fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                )
                Spacer(Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.accentBlue)
                        .clickable(role = Role.Button) { reloadNonce++ }
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = "Retry",
                        color = colors.onAccentBlue,
                        style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        } else {
            key(url, reloadNonce) {
                var handedOff by remember { mutableStateOf(false) }

                fun tryHandOff(candidateUrl: String): Boolean {
                    if (handedOff) return true
                    val dest = instagramDestination(candidateUrl)
                    return when {
                        dest == null -> true // Block non-Instagram or custom-scheme app redirects safely
                        dest is PublicPageKey -> false
                        dest is HomeKey -> false
                        dest is AccountKey && !isShareRedirect -> false // Allow browsing profile & /reels/ tabs in WebView
                        else -> {
                            handedOff = true
                            if (isShareRedirect) replace(candidateUrl) else open(candidateUrl)
                            true
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds(),
                    factory = { ctx ->
                        val frame = FrameLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                        }
                        val wv = WebView(ctx).apply {
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            settings.userAgentString = if (isShareRedirect) {
                                settings.userAgentString.replace("; wv)", ")")
                            } else {
                                DesktopWebProfileLoader.DESKTOP_CHROME_USER_AGENT
                            }
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                    if (!request.isForMainFrame) return false
                                    val scheme = request.url.scheme.orEmpty().lowercase()
                                    if (scheme != "http" && scheme != "https") return true
                                    return tryHandOff(request.url.toString())
                                }

                                override fun onPageStarted(view: WebView, startedUrl: String, favicon: Bitmap?) {
                                    loading = true
                                    if (startedUrl != url && startedUrl.startsWith("https://")) {
                                        if (tryHandOff(startedUrl)) {
                                            view.stopLoading()
                                        }
                                    }
                                }

                                override fun onPageFinished(view: WebView, finishedUrl: String) {
                                    loading = false
                                    if (finishedUrl != url && finishedUrl.startsWith("https://")) {
                                        if (tryHandOff(finishedUrl)) return
                                    }
                                    if (!isShareRedirect) {
                                        view.evaluateJavascript(PUBLIC_PAGE_SCAN_SCRIPT) { encoded ->
                                            val raw = DesktopWebProfileLoader.decodeJsString(encoded)
                                                ?: return@evaluateJavascript
                                            val parsed = InstagramDiscoveryParser.parseDomScanJson(
                                                rawJson = raw,
                                                defaultOwner = ownerFromUrl,
                                            )
                                            if (parsed.media.isNotEmpty()) {
                                                discoveredMedia = (discoveredMedia + parsed.media).distinctBy { it.code }
                                                autoIndexedCount = library?.importDiscoveredMedia(
                                                    discoveredMedia,
                                                    fallbackOwner = ownerFromUrl,
                                                ) ?: discoveredMedia.size
                                            }
                                        }
                                    }
                                }

                                override fun onReceivedError(
                                    view: WebView,
                                    request: WebResourceRequest,
                                    error: WebResourceError,
                                ) {
                                    if (request.isForMainFrame && !handedOff) {
                                        loading = false
                                        failed = true
                                    }
                                }

                                override fun onReceivedHttpError(
                                    view: WebView,
                                    request: WebResourceRequest,
                                    response: WebResourceResponse,
                                ) {
                                    if (request.isForMainFrame && response.statusCode >= 400 && !handedOff) {
                                        loading = false
                                        failed = true
                                    }
                                }
                            }
                            loadUrl(url)
                        }
                        frame.addView(wv)
                        frame
                    },
                    onRelease = { frame ->
                        val child = frame.getChildAt(0) as? WebView
                        child?.stopLoading()
                        frame.removeAllViews()
                        child?.destroy()
                    },
                    update = {},
                )
                if (autoIndexedCount > 0) {
                    HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surfaceElevated)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Indexed $autoIndexedCount Reels/posts into Vista",
                            color = colors.textPrimary,
                            style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.accentBlue)
                                .clickable(role = Role.Button, onClick = back)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "View in Vista",
                                color = colors.onAccentBlue,
                                style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                            )
                        }
                    }
                }
                }
            }
        }
    }
}

private val PUBLIC_PAGE_SCAN_SCRIPT = """
    (function() {
        try {
            var links = [];
            var nodes = document.querySelectorAll('a[href]');
            for (var i = 0; i < nodes.length && links.length < 180; i++) {
                var a = nodes[i];
                var href = a.href || a.getAttribute('href') || '';
                if (!href) continue;
                var img = a.querySelector('img');
                links.push({
                    href: href,
                    text: ((img ? img.alt : '') || a.innerText || '').slice(0, 180),
                    img: img ? (img.currentSrc || img.src || '') : ''
                });
            }
            return JSON.stringify({ pageUrl: location.href, pageTitle: document.title, links: links });
        } catch (e) {
            return JSON.stringify({ pageUrl: '', links: [] });
        }
    })();
""".trimIndent()

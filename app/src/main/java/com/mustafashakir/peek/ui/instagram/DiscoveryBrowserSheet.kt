package com.mustafashakir.peek.ui.instagram

import android.annotation.SuppressLint
import android.content.ClipData
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.widget.FrameLayout
import com.mustafashakir.peek.data.discovery.DesktopSearch
import java.net.URI
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.layout.imePadding
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceError
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.mustafashakir.peek.PeekApplication
import com.mustafashakir.peek.data.instagram.DesktopWebProfileLoader
import com.mustafashakir.peek.data.instagram.DiscoveredAccountLink
import com.mustafashakir.peek.data.instagram.DiscoveredMediaLink
import com.mustafashakir.peek.data.instagram.DiscoveryScanResult
import com.mustafashakir.peek.data.instagram.InstagramDiscoveryParser
import com.mustafashakir.peek.data.instagram.PublicFeed
import com.mustafashakir.peek.ui.navigation.socialDestination
import com.mustafashakir.peek.ui.theme.Inter
import com.mustafashakir.peek.ui.theme.LocalInstagramColors
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.launch

internal enum class DiscoverySearchEngine(val label: String) {
    IG_DESKTOP("IG Desktop"),
    GOOGLE_REELS("Google Reels"),
    GOOGLE_ACCOUNTS("Google Accounts"),
    BING_REELS("Bing Reels"),
    BING_ACCOUNTS("Bing Accounts"),
    DDG_REELS("DDG Reels"),
    DDG_ACCOUNTS("DDG Accounts"),
    BRAVE("Brave"),
    YAHOO("Yahoo"),
    CUSTOM("Custom site"),
}

private enum class LinkTapBehavior(val label: String) {
    QUEUE_IN_VISTA("Tap → Queue"),
    OPEN_IN_VISTA("Tap → Open"),
    BROWSE_PAGE("Browse Page"),
}

private fun safeDesktopUrl(value: String): String? {
    val uri = runCatching { URI(value.trim()) }.getOrNull() ?: return null
    if (!uri.scheme.equals("https", true) || uri.host.isNullOrBlank() || uri.rawUserInfo != null ||
        uri.port !in -1..65535 || uri.port == 0) return null
    return uri.toASCIIString()
}

internal fun buildDiscoverySearchUrl(
    engine: DiscoverySearchEngine,
    rawQuery: String,
    ownerHint: String? = null,
    customTemplate: String = "",
): String {
    val trimmed = rawQuery.trim()
    if (trimmed.contains("://")) return safeDesktopUrl(trimmed).orEmpty()
    if (engine == DiscoverySearchEngine.CUSTOM) {
        val template = customTemplate.trim()
        if ("{query}" in template) {
            val authority = template.substringAfter("://").takeWhile { it !in "/?#" }
            if ("{query}" in authority || trimmed.isBlank()) return ""
        }
        val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name()).replace("+", "%20")
        return safeDesktopUrl(template.replace("{query}", encoded)).orEmpty()
    }
    val effectiveTopic = trimmed.ifBlank { ownerHint?.removePrefix("@").orEmpty() }.ifBlank { "nasa" }
    val cleanHandle = effectiveTopic.removePrefix("@").trim().lowercase()
    val enc = { text: String -> URLEncoder.encode(text, StandardCharsets.UTF_8.name()) }

    return when (engine) {
        DiscoverySearchEngine.BRAVE ->
            "https://search.brave.com/search?q=${enc("site:instagram.com $effectiveTopic")}"
        DiscoverySearchEngine.YAHOO ->
            "https://search.yahoo.com/search?p=${enc("site:instagram.com $effectiveTopic")}"
        DiscoverySearchEngine.CUSTOM -> error("Custom URL was already handled")
        DiscoverySearchEngine.DDG_REELS ->
            "https://duckduckgo.com/?q=${enc("site:instagram.com reel $effectiveTopic")}"
        DiscoverySearchEngine.DDG_ACCOUNTS ->
            "https://duckduckgo.com/?q=${enc("site:instagram.com $effectiveTopic")}"
        DiscoverySearchEngine.GOOGLE_REELS ->
            "https://www.google.com/search?q=${enc("site:instagram.com/reel $effectiveTopic")}"
        DiscoverySearchEngine.GOOGLE_ACCOUNTS ->
            "https://www.google.com/search?q=${enc("site:instagram.com $effectiveTopic")}"
        DiscoverySearchEngine.BING_REELS ->
            "https://www.bing.com/search?q=${enc("site:instagram.com/reel $effectiveTopic")}"
        DiscoverySearchEngine.BING_ACCOUNTS ->
            "https://www.bing.com/search?q=${enc("site:instagram.com $effectiveTopic")}"
        DiscoverySearchEngine.IG_DESKTOP -> {
            if (PublicFeed.handle.matches(cleanHandle)) {
                "https://www.instagram.com/$cleanHandle/reels/"
            } else {
                "https://www.google.com/search?q=${enc("site:instagram.com $effectiveTopic")}"
            }
        }
    }
}

/**
 * Interactive in-app Web Search & Desktop Reel Finder Browser.
 *
 * Lets the user browse Google Search, DuckDuckGo, or Instagram Desktop Web while automatically
 * scanning the visible DOM for public Instagram `@accounts` and `/reel/` links so they can be
 * imported, queued, followed, or opened in Vista with 1 tap.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun DiscoveryBrowserDialog(
    initialQuery: String,
    ownerHint: String? = null,
    initialEngine: DiscoverySearchEngine = DiscoverySearchEngine.DDG_REELS,
    follows: Set<String>,
    onDismiss: () -> Unit,
    onOpenInVista: (String) -> Unit,
    onToggleFollow: (String) -> Unit,
    onImportedCount: (Int) -> Unit = {},
) {
    val colors = LocalInstagramColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val library = (context.applicationContext as? PeekApplication)?.library

    val focus = LocalFocusManager.current
    val initialTemplate = initialQuery.contains("://") &&
        (initialQuery.contains("{query}") || initialEngine == DiscoverySearchEngine.CUSTOM)
    var activeEngine by rememberSaveable {
        mutableStateOf(if (initialTemplate) DiscoverySearchEngine.CUSTOM else initialEngine)
    }
    var searchInput by rememberSaveable {
        mutableStateOf(if (initialTemplate) "" else initialQuery.ifBlank { ownerHint.orEmpty() })
    }
    var customTemplate by rememberSaveable {
        mutableStateOf(if (initialTemplate) initialQuery else DesktopSearch.template(context))
    }
    var tapBehavior by rememberSaveable {
        mutableStateOf(
            if (initialEngine == DiscoverySearchEngine.IG_DESKTOP) LinkTapBehavior.BROWSE_PAGE
            else LinkTapBehavior.QUEUE_IN_VISTA,
        )
    }
    var targetUrl by rememberSaveable {
        mutableStateOf(buildDiscoverySearchUrl(activeEngine, searchInput, ownerHint, customTemplate))
    }
    var currentBrowserUrl by remember { mutableStateOf(targetUrl) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var loadingProgress by remember { mutableIntStateOf(15) }
    var isLoading by remember { mutableStateOf(targetUrl.isNotBlank()) }
    var pageEpoch by remember { mutableIntStateOf(0) }
    var addressExpanded by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }

    var scanResult by remember { mutableStateOf(DiscoveryScanResult(emptyList(), emptyList())) }
    var importedCodes by remember { mutableStateOf(emptySet<String>()) }
    var dockExpanded by rememberSaveable { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun importMediaItems(items: List<DiscoveredMediaLink>, showToast: Boolean = true): Int {
        if (items.isEmpty()) return 0
        val count = library?.importDiscoveredMedia(items, fallbackOwner = ownerHint) ?: 0
        importedCodes = importedCodes + items.map { it.code }
        if (count > 0) {
            onImportedCount(count)
            if (showToast) {
                Toast.makeText(
                    context,
                    "Added $count Reel/post link(s) to Vista library",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
        return count
    }

    fun runDomScan(view: WebView?) {
        val wv = view ?: webViewRef ?: return
        if (wv !== webViewRef || targetUrl.isBlank()) return
        val epoch = pageEpoch
        val url = wv.url ?: return
        if (url != currentBrowserUrl) return
        wv.evaluateJavascript(DesktopSearch.SCAN_JS) { encoded ->
            if (epoch != pageEpoch || webViewRef !== wv || wv.url != url || currentBrowserUrl != url) return@evaluateJavascript
            val raw = DesktopWebProfileLoader.decodeJsString(encoded) ?: return@evaluateJavascript
            val source = runCatching { org.json.JSONObject(raw).optString("pageUrl") }.getOrNull()
            if (source != url) return@evaluateJavascript
            val parsed = runCatching {
                InstagramDiscoveryParser.parseDomScanJson(raw, defaultOwner = ownerHint)
            }.getOrNull() ?: return@evaluateJavascript
            // Merge with previously found items on the current session page so scrolling accumulates Reels!
            val mergedAccounts = (scanResult.accounts + parsed.accounts)
                .distinctBy { it.username.lowercase() }
            val mergedMedia = (scanResult.media + parsed.media)
                .distinctBy { it.code }
            scanResult = DiscoveryScanResult(mergedAccounts, mergedMedia)
        }
    }

    fun resetPage(url: String) {
        pageEpoch++
        currentBrowserUrl = url
        loadError = null
        loadingProgress = 0
        isLoading = url.isNotEmpty()
        scanResult = DiscoveryScanResult(emptyList(), emptyList())
    }

    fun navigateToEngine(engine: DiscoverySearchEngine, queryText: String = searchInput) {
        if (queryText.contains("://") && queryText.contains("{query}")) {
            activeEngine = DiscoverySearchEngine.CUSTOM
            customTemplate = queryText
            searchInput = ""
            return
        }
        activeEngine = engine
        val url = buildDiscoverySearchUrl(engine, queryText, ownerHint, customTemplate)
        if (url.isEmpty()) {
            Toast.makeText(context, "Use an HTTPS address. Templates with {query} need a search term.", Toast.LENGTH_SHORT).show()
            return
        }
        if (engine == DiscoverySearchEngine.IG_DESKTOP) tapBehavior = LinkTapBehavior.BROWSE_PAGE
        focus.clearFocus()
        resetPage(url)
        webViewRef = null
        targetUrl = url
        reloadNonce++
    }

    fun importClipboardLinks() {
        scope.launch {
            val clipData: ClipData? = clipboard.getClipEntry()?.clipData
            val text = buildString {
                if (clipData != null) {
                    for (i in 0 until clipData.itemCount) {
                        append(clipData.getItemAt(i)?.coerceToText(context)?.toString().orEmpty())
                        append('\n')
                    }
                }
            }
            val extracted = InstagramDiscoveryParser.extractAllFromFreeText(text, defaultOwner = ownerHint)
            if (extracted.isEmpty) {
                Toast.makeText(context, "No Instagram link found on clipboard", Toast.LENGTH_SHORT).show()
                return@launch
            }
            if (extracted.media.isNotEmpty()) {
                importMediaItems(extracted.media, showToast = true)
            }
            if (extracted.media.isEmpty() && extracted.accounts.size == 1) {
                val handle = extracted.accounts.first().username
                onDismiss()
                onOpenInVista("https://www.instagram.com/$handle/")
            } else {
                val mergedAcc = (scanResult.accounts + extracted.accounts).distinctBy { it.username }
                val mergedMed = (scanResult.media + extracted.media).distinctBy { it.code }
                scanResult = DiscoveryScanResult(mergedAcc, mergedMed)
                dockExpanded = true
            }
        }
    }

    fun addCurrentPageToVista() {
        val classified = InstagramDiscoveryParser.classifySingleUrl(
            rawUrl = currentBrowserUrl,
            defaultOwner = ownerHint,
        )
        when {
            classified.media.isNotEmpty() -> {
                importMediaItems(classified.media, showToast = true)
            }
            classified.accounts.isNotEmpty() -> {
                val acc = classified.accounts.first().username
                onDismiss()
                onOpenInVista("https://www.instagram.com/$acc/")
            }
            socialDestination(currentBrowserUrl) != null -> {
                onDismiss()
                onOpenInVista(currentBrowserUrl)
            }
            scanResult.media.isNotEmpty() -> {
                importMediaItems(scanResult.media, showToast = true)
            }
            else -> {
                runDomScan(webViewRef)
                Toast.makeText(
                    context,
                    "Scanned page — tap any found Reel or Account below to add",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    BackHandler {
        val view = webViewRef
        if (view?.canGoBack() == true) view.goBack() else onDismiss()
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colors.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .statusBarsPadding()
                .navigationBarsPadding().imePadding(),
        ) {
                // Top Search / URL Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = onDismiss)
                            .semantics { contentDescription = "Close discovery browser" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            tint = colors.textPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceVariant)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TravelExplore,
                            contentDescription = null,
                            tint = colors.accentBlue,
                            modifier = Modifier.size(17.dp),
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (searchInput.isEmpty()) {
                                Text(
                                    text = "Search creator, topic, or URL…",
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp),
                                )
                            }
                            BasicTextField(
                                value = searchInput,
                                onValueChange = { searchInput = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontFamily = Inter,
                                    fontSize = 13.5.sp,
                                    color = colors.textPrimary,
                                ),
                                cursorBrush = SolidColor(colors.accentBlue),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = { navigateToEngine(activeEngine) },
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (searchInput.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear query",
                                tint = colors.textSecondary,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable(role = Role.Button) { searchInput = "" },
                            )
                        }
                    }

                    Text(
                        "Go",
                        color = colors.accentBlue,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp))
                            .clickable(role = Role.Button) { navigateToEngine(activeEngine) }
                            .padding(9.dp),
                    )

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button) {
                                if (isLoading) {
                                    webViewRef?.stopLoading()
                                    isLoading = false
                                } else {
                                    webViewRef?.reload() ?: navigateToEngine(activeEngine)
                                }
                            }
                            .semantics {
                                contentDescription = if (isLoading) "Cancel loading" else "Reload discovery page"
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = colors.textPrimary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }

                // Engine Switcher & Tap Automation Mode Row
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(DiscoverySearchEngine.entries) { engine ->
                        val selected = engine == activeEngine
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) colors.textPrimary else colors.surfaceVariant)
                                .clickable(role = Role.Button) {
                                    if (engine == DiscoverySearchEngine.CUSTOM) {
                                        activeEngine = engine
                                        if (searchInput.contains("://")) {
                                            customTemplate = searchInput
                                            searchInput = ""
                                        }
                                    } else navigateToEngine(engine)
                                }
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = engine.label,
                                color = if (selected) colors.background else colors.textPrimary,
                                style = TextStyle(fontFamily = Inter, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                            )
                        }
                    }
                }

                if (activeEngine == DiscoverySearchEngine.CUSTOM) {
                    BasicTextField(
                        value = customTemplate,
                        onValueChange = { customTemplate = it },
                        singleLine = true,
                        textStyle = TextStyle(fontFamily = Inter, fontSize = 13.sp, color = colors.textPrimary),
                        cursorBrush = SolidColor(colors.accentBlue),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { navigateToEngine(activeEngine) }),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(8.dp)).background(colors.surfaceVariant).padding(10.dp)
                            .semantics { contentDescription = "HTTPS search URL or template with {query}" },
                        decorationBox = { field ->
                            if (customTemplate.isBlank()) Text(
                                "https://example.org/search?q={query}", color = colors.textSecondary, fontSize = 13.sp,
                            )
                            field()
                        },
                    )
                }
                if (currentBrowserUrl.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { addressExpanded = !addressExpanded }
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.DesktopWindows, "Desktop browser", tint = colors.accentBlue, modifier = Modifier.size(16.dp))
                        Text("Desktop", color = colors.accentBlue, fontSize = 12.sp)
                        Text(currentBrowserUrl, color = colors.textSecondary, fontSize = 12.sp,
                            maxLines = if (addressExpanded) 4 else 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                // Secondary Automation Controls Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // Cycle Tap Behavior
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(colors.accentBlueContainer)
                            .clickable(role = Role.Button) {
                                val all = LinkTapBehavior.entries
                                tapBehavior = all[(all.indexOf(tapBehavior) + 1) % all.size]
                            }
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = tapBehavior.label,
                            color = colors.accentBlue,
                            style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(colors.surfaceVariant)
                            .clickable(role = Role.Button, onClick = ::addCurrentPageToVista)
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = "+ Add Current Page",
                            color = colors.textPrimary,
                            style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(colors.surfaceVariant)
                            .clickable(role = Role.Button, onClick = ::importClipboardLinks)
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = null,
                                tint = colors.textPrimary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "Paste & Add",
                                color = colors.textPrimary,
                                style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                            )
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(colors.surfaceVariant)
                            .clickable(role = Role.Button) { runDomScan(webViewRef) }
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = "Scan",
                            color = colors.textPrimary,
                            style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                        )
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                if (isLoading) {
                    LinearProgressIndicator(
                        progress = { (loadingProgress / 100f).coerceIn(0.05f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(2.5.dp),
                        color = colors.accentBlue,
                        trackColor = colors.surfaceVariant,
                    )
                }

                // Main Interactive WebView (wrapped in FrameLayout + clipToBounds so Desktop 100vh pages never overflow)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds(),
                ) {
                    if (targetUrl.isBlank()) {
                        Text(
                            text = if (activeEngine == DiscoverySearchEngine.CUSTOM)
                                "Enter an HTTPS page or a template with {query}. Use the top field for your search term, then tap Go."
                            else "Enter an HTTPS address or a search term.",
                            modifier = Modifier.align(Alignment.Center).padding(28.dp),
                            color = colors.textSecondary, fontSize = 14.sp,
                        )
                    } else key(targetUrl, reloadNonce) {
                        val mainHandler = remember { Handler(Looper.getMainLooper()) }
                        DisposableEffect(Unit) {
                            onDispose {
                                mainHandler.removeCallbacksAndMessages(null)
                            }
                        }

                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                val container = FrameLayout(ctx).apply {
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
                                    webViewRef = this
                                    DesktopSearch.configure(this)
                                    fun scheduleScan(delay: Long, token: String) {
                                        val epoch = pageEpoch
                                        mainHandler.postAtTime(
                                            { if (epoch == pageEpoch && this === webViewRef) runDomScan(this) },
                                            token, android.os.SystemClock.uptimeMillis() + delay,
                                        )
                                    }

                                    setOnScrollChangeListener { _, _, _, _, _ ->
                                        mainHandler.removeCallbacksAndMessages("scroll_scan")
                                        scheduleScan(750L, "scroll_scan")
                                    }

                                    webChromeClient = object : WebChromeClient() {
                                        override fun onProgressChanged(view: WebView, newProgress: Int) {
                                            if (view !== webViewRef) return
                                            loadingProgress = newProgress
                                            if (newProgress >= 95) isLoading = false
                                        }
                                    }

                                    webViewClient = object : WebViewClient() {
                                        override fun shouldOverrideUrlLoading(
                                            view: WebView,
                                            request: WebResourceRequest,
                                        ): Boolean {
                                            if (!request.isForMainFrame) return false
                                            val raw = request.url.toString()
                                            if (view !== webViewRef || safeDesktopUrl(raw) == null) return true
                                            if (!request.hasGesture()) return false
                                            val unwrappedIg = InstagramDiscoveryParser.unwrapInstagramUrl(raw)
                                            if (unwrappedIg != null && tapBehavior != LinkTapBehavior.BROWSE_PAGE) {
                                                val single = InstagramDiscoveryParser.classifySingleUrl(
                                                    rawUrl = unwrappedIg,
                                                    defaultOwner = ownerHint,
                                                )
                                                if (single.media.isNotEmpty()) {
                                                    importMediaItems(single.media, showToast = true)
                                                    if (tapBehavior == LinkTapBehavior.OPEN_IN_VISTA) {
                                                        onDismiss()
                                                        onOpenInVista(single.media.first().canonicalUrl)
                                                    }
                                                    return true
                                                }
                                                if (single.accounts.isNotEmpty()) {
                                                    val handle = single.accounts.first().username
                                                    if (tapBehavior == LinkTapBehavior.OPEN_IN_VISTA) {
                                                        onDismiss()
                                                        onOpenInVista("https://www.instagram.com/$handle/")
                                                    } else {
                                                        dockExpanded = true
                                                        val mergedAcc = (scanResult.accounts + single.accounts)
                                                            .distinctBy { it.username }
                                                        scanResult = scanResult.copy(accounts = mergedAcc)
                                                    }
                                                    return true
                                                }
                                            }
                                            return false
                                        }

                                        override fun onPageStarted(
                                            view: WebView,
                                            url: String,
                                            favicon: Bitmap?,
                                        ) {
                                            if (view !== webViewRef) return
                                            mainHandler.removeCallbacksAndMessages(null)
                                            resetPage(url)
                                        }

                                        override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                                            if (view !== webViewRef || url == currentBrowserUrl || view.url != url) return
                                            mainHandler.removeCallbacksAndMessages(null)
                                            resetPage(url)
                                            isLoading = view.progress < 95
                                            scheduleScan(700L, "history")
                                            scheduleScan(2300L, "history")
                                        }

                                        override fun onPageFinished(view: WebView, url: String) {
                                            if (view !== webViewRef || view.url != url || currentBrowserUrl != url) return
                                            isLoading = false
                                            if (loadError != null) return
                                            view.evaluateJavascript(DesktopSearch.VIEWPORT_JS, null)
                                            runDomScan(view)
                                            for (wait in listOf(1200L, 2800L, 4800L)) scheduleScan(wait, "page")
                                        }

                                        override fun onReceivedError(
                                            view: WebView, request: WebResourceRequest, error: WebResourceError,
                                        ) {
                                            if (!request.isForMainFrame || view !== webViewRef || request.url.toString() != currentBrowserUrl) return
                                            pageEpoch++
                                            isLoading = false
                                            loadError = "Could not load this page. Tap to retry."
                                        }

                                        override fun onReceivedHttpError(
                                            view: WebView,
                                            request: WebResourceRequest,
                                            errorResponse: WebResourceResponse,
                                        ) {
                                            if (!request.isForMainFrame || view !== webViewRef || errorResponse.statusCode < 400) return
                                            pageEpoch++
                                            isLoading = false
                                            loadError = "Page returned HTTP ${errorResponse.statusCode}. Tap to retry or choose another search site."
                                        }
                                    }
                                    loadUrl(targetUrl)
                                }
                                container.addView(wv)
                                container
                            },
                            onRelease = { frame ->
                                val child = frame.getChildAt(0) as? WebView
                                if (webViewRef === child) {
                                    webViewRef = null
                                    pageEpoch++
                                }
                                mainHandler.removeCallbacksAndMessages(null)
                                child?.setOnScrollChangeListener(null)
                                child?.stopLoading()
                                frame.removeAllViews()
                                child?.destroy()
                            },
                        )
                    }
                    loadError?.let { message ->
                        Text(message, color = colors.textPrimary, modifier = Modifier.align(Alignment.Center)
                            .background(colors.surfaceVariant).clickable { webViewRef?.reload() }.padding(16.dp))
                    }
                }

                // Bottom Smart Discovery & 1-Tap Import Dock
                DiscoveryAutomationDock(
                    scanResult = scanResult,
                    importedCodes = importedCodes,
                    follows = follows,
                    expanded = dockExpanded,
                    onToggleExpand = { dockExpanded = !dockExpanded },
                    onImportAllMedia = {
                        importMediaItems(scanResult.media, showToast = true)
                    },
                    onImportSingleMedia = { item ->
                        importMediaItems(listOf(item), showToast = true)
                    },
                    onPlayMedia = { item ->
                        importMediaItems(listOf(item), showToast = false)
                        onDismiss()
                        onOpenInVista(item.canonicalUrl)
                    },
                    onOpenAccount = { acc ->
                        onDismiss()
                        onOpenInVista("https://www.instagram.com/${acc.username}/")
                    },
                    onToggleFollow = onToggleFollow,
                )
            }
        }
}

@Composable
private fun DiscoveryAutomationDock(
    scanResult: DiscoveryScanResult,
    importedCodes: Set<String>,
    follows: Set<String>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onImportAllMedia: () -> Unit,
    onImportSingleMedia: (DiscoveredMediaLink) -> Unit,
    onPlayMedia: (DiscoveredMediaLink) -> Unit,
    onOpenAccount: (DiscoveredAccountLink) -> Unit,
    onToggleFollow: (String) -> Unit,
) {
    val colors = LocalInstagramColors.current
    val mediaCount = scanResult.media.size
    val accountCount = scanResult.accounts.size

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceElevated)
            .border(0.5.dp, colors.divider),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onToggleExpand)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (scanResult.isEmpty) {
                        "Auto-scanner active · Scroll results or tap any link"
                    } else {
                        "Detected $mediaCount Reels/Posts · $accountCount Accounts"
                    },
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                )
                Text(
                    text = if (scanResult.isEmpty) {
                        "Finds public @accounts and /reel/ links automatically on page"
                    } else {
                        "Tap to inspect individual items or import all into Vista"
                    },
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Inter, fontSize = 11.sp),
                )
            }

            if (mediaCount > 0) {
                val allImported = scanResult.media.all { it.code in importedCodes }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (allImported) colors.surfaceVariant else colors.accentBlue)
                        .clickable(role = Role.Button, onClick = onImportAllMedia)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = if (allImported) Icons.Rounded.DownloadDone else Icons.Rounded.Add,
                            contentDescription = null,
                            tint = if (allImported) colors.textPrimary else colors.onAccentBlue,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = if (allImported) "Imported ($mediaCount)" else "Import All ($mediaCount)",
                            color = if (allImported) colors.textPrimary else colors.onAccentBlue,
                            style = TextStyle(fontFamily = Inter, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
            }

            if (!scanResult.isEmpty) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                    contentDescription = if (expanded) "Collapse detected links" else "Expand detected links",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        // Quick horizontal chips for detected @accounts even when collapsed!
        if (!expanded && scanResult.accounts.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(scanResult.accounts, key = { "chip_acc_${it.username}" }) { acc ->
                    val isFollowing = acc.username in follows
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.surfaceVariant)
                            .padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "@${acc.username}",
                            color = colors.textPrimary,
                            style = TextStyle(fontFamily = Inter, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.clickable(role = Role.Button) { onOpenAccount(acc) },
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isFollowing) colors.background else colors.accentBlue)
                                .clickable(role = Role.Button) { onToggleFollow(acc.username) }
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = if (isFollowing) "Following" else "+ Follow",
                                color = if (isFollowing) colors.textPrimary else colors.onAccentBlue,
                                style = TextStyle(fontFamily = Inter, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold),
                            )
                        }
                    }
                }
            }
        }

        // Expanded Drawer showing every discovered Account & Reel list item
        if (expanded && !scanResult.isEmpty) {
            HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 250.dp),
                contentPadding = PaddingValues(vertical = 6.dp),
            ) {
                if (scanResult.accounts.isNotEmpty()) {
                    item(key = "dock_acc_header") {
                        Text(
                            text = "Discovered Accounts (${scanResult.accounts.size})",
                            color = colors.textSecondary,
                            style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                    items(scanResult.accounts, key = { "dock_acc_${it.username}" }) { acc ->
                        val isFollowing = acc.username in follows
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button) { onOpenAccount(acc) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            StoryAvatar(
                                name = acc.username,
                                avatarUrl = acc.avatarUrl.ifBlank { null },
                                size = 34.dp,
                                ringStyle = AvatarRingStyle.SUBTLE,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "@${acc.username}",
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                                )
                                if (acc.title.isNotBlank()) {
                                    Text(
                                        text = acc.title,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = TextStyle(fontFamily = Inter, fontSize = 11.sp),
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (isFollowing) colors.surfaceVariant else colors.accentBlue)
                                    .clickable(role = Role.Button) { onToggleFollow(acc.username) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = if (isFollowing) "Following" else "Follow",
                                    color = if (isFollowing) colors.textPrimary else colors.onAccentBlue,
                                    style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(colors.surfaceVariant)
                                    .clickable(role = Role.Button) { onOpenAccount(acc) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = "Open",
                                    color = colors.textPrimary,
                                    style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                )
                            }
                        }
                    }
                }

                if (scanResult.media.isNotEmpty()) {
                    item(key = "dock_med_header") {
                        Text(
                            text = "Discovered Reels & Posts (${scanResult.media.size})",
                            color = colors.textSecondary,
                            style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                    items(scanResult.media, key = { "dock_med_${it.code}" }) { item ->
                        val added = item.code in importedCodes
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button) { onPlayMedia(item) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.accentBlueContainer)
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = if (item.isReel) "REEL" else "POST",
                                    color = colors.accentBlue,
                                    style = TextStyle(fontFamily = Inter, fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title.ifBlank {
                                        (item.ownerHint?.let { "@$it · " }.orEmpty()) + item.code
                                    },
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                                )
                                Text(
                                    text = item.canonicalUrl,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(fontFamily = Inter, fontSize = 10.5.sp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (added) colors.surfaceVariant else colors.accentBlueContainer)
                                    .clickable(role = Role.Button) { onImportSingleMedia(item) }
                                    .padding(horizontal = 9.dp, vertical = 5.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = if (added) Icons.Rounded.Check else Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = if (added) colors.textPrimary else colors.accentBlue,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = if (added) "Added" else "Add",
                                        color = if (added) colors.textPrimary else colors.accentBlue,
                                        style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(colors.accentBlue)
                                    .clickable(role = Role.Button) { onPlayMedia(item) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Open Reel",
                                    tint = colors.onAccentBlue,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}


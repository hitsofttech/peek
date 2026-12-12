package com.mustafashakir.peek.ui.facebook

import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.OndemandVideo
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil3.compose.AsyncImage
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.mustafashakir.peek.data.discovery.DiscoveryFeed
import com.mustafashakir.peek.data.discovery.DesktopSearch
import com.mustafashakir.peek.data.discovery.rankFacebook
import com.mustafashakir.peek.data.facebook.FacebookLocalStore
import com.mustafashakir.peek.data.facebook.FacebookPublicFeed
import com.mustafashakir.peek.data.facebook.FacebookPublicPageProfile
import com.mustafashakir.peek.data.facebook.FacebookPublicPost
import com.mustafashakir.peek.data.facebook.FacebookReaction
import com.mustafashakir.peek.data.facebook.isFacebookPage
import com.mustafashakir.peek.data.facebook.publicPageUrl
import com.mustafashakir.peek.data.media.DownloadMediaType
import com.mustafashakir.peek.ui.instagram.ReelMediaSurface
import com.mustafashakir.peek.ui.instagram.rememberMediaDownloadPolicy
import com.mustafashakir.peek.ui.instagram.rememberSelectiveMediaDownloader
import com.mustafashakir.peek.ui.theme.Inter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private enum class FacebookTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    FEED("Feed", Icons.Rounded.Home, Icons.Outlined.Home),
    PAGES("Pages", Icons.Rounded.Flag, Icons.Outlined.Flag),
    WATCH("Watch", Icons.Rounded.OndemandVideo, Icons.Outlined.OndemandVideo),
    WEB("Web", Icons.Rounded.Public, Icons.Outlined.Public),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FacebookPublicPage(initial: String, back: () -> Unit) {
    val palette = rememberFacebookPalette()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val (mediaPolicy, _) = rememberMediaDownloadPolicy()
    val selectiveDownloader = rememberSelectiveMediaDownloader(mediaPolicy)

    val fbPrefs = remember(context) { FacebookLocalStore.prefs(context) }
    var followedHandles by remember { mutableStateOf(FacebookLocalStore.readFollowed(fbPrefs)) }
    var savedPostIds by remember { mutableStateOf(FacebookLocalStore.readSaved(fbPrefs)) }
    var reactions by remember { mutableStateOf(FacebookLocalStore.readReactions(fbPrefs)) }

    val initialSpecificUrl = remember(initial) {
        initial.takeUnless { it == "https://www.facebook.com/" || it == "https://facebook.com/" }
    }
    val initialHandle = remember(initialSpecificUrl) {
        initialSpecificUrl?.let { FacebookPublicFeed.extractHandle(it) }
    }

    var activeTab by rememberSaveable(initial) {
        mutableStateOf(
            when {
                initialSpecificUrl != null && (initialHandle == null || FacebookPublicFeed.isPostUrl(initialSpecificUrl)) -> FacebookTab.WEB
                initialHandle != null -> FacebookTab.PAGES
                else -> FacebookTab.FEED
            },
        )
    }
    var selectedPageHandle by rememberSaveable(initial) { mutableStateOf(initialHandle.takeIf { activeTab == FacebookTab.PAGES }) }
    var profileOrigin by rememberSaveable { mutableStateOf(FacebookTab.FEED) }
    var webOrigin by rememberSaveable { mutableStateOf(FacebookTab.FEED) }
    var watchOrigin by rememberSaveable { mutableStateOf(FacebookTab.FEED) }
    var watchStart by rememberSaveable { mutableStateOf<String?>(null) }
    var explicitPlay by rememberSaveable { mutableStateOf<String?>(null) }
    var directRequest by rememberSaveable(initial) { mutableStateOf(initialSpecificUrl?.takeIf(FacebookPublicFeed::isPostUrl)) }
    val feedState = rememberLazyListState()
    var webPageUrl by rememberSaveable(initial) {
        mutableStateOf(initialSpecificUrl ?: "https://www.facebook.com/NASA/")
    }
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var input by rememberSaveable(initial) { mutableStateOf(initialSpecificUrl.orEmpty()) }
    var desktopRequest by remember(initial) { mutableStateOf<FacebookDesktopRequest?>(null) }
    var resultsOrigin by remember(initial) { mutableStateOf<FacebookTab?>(null) }
    var resultDestination by remember(initial) { mutableStateOf<FacebookTab?>(null) }
    val keyword = input.trim()
    val looksLikeLink = keyword.contains("://") || keyword.startsWith("www.", true) ||
        keyword.startsWith("facebook.com/", true) || keyword.startsWith("m.facebook.com/", true)
    var invalidInput by remember { mutableStateOf(false) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var webReloadNonce by remember { mutableIntStateOf(0) }

    var pages by remember { mutableStateOf(FacebookPublicFeed.starterPages.map { FacebookPublicFeed.starterProfile(it.handle) }) }
    var posts by remember { mutableStateOf<List<FacebookPublicPost>>(emptyList()) }
    val discovered by DiscoveryFeed.facebook.collectAsStateWithLifecycle()
    var loaded by remember { mutableStateOf(FacebookPublicFeed.licensedVideos()) }
    var publicPosts by remember { mutableStateOf<List<FacebookPublicPost>>(emptyList()) }
    var watchItems by remember { mutableStateOf<List<FacebookPublicPost>>(emptyList()) }
    var isLoadingFeed by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }

    var activePageProfile by remember { mutableStateOf<FacebookPublicPageProfile?>(null) }
    var activePagePosts by remember { mutableStateOf<List<FacebookPublicPost>>(emptyList()) }
    var isLoadingPage by remember { mutableStateOf(false) }

    var detailPost by remember { mutableStateOf<FacebookPublicPost?>(null) }
    var showInfoSheet by remember { mutableStateOf(false) }

    fun toggleFollow(handle: String) {
        val exists = followedHandles.any { it.equals(handle, ignoreCase = true) }
        val updated = if (exists) {
            followedHandles.filterNot { it.equals(handle, ignoreCase = true) }
        } else {
            (followedHandles + handle).distinctBy { it.lowercase() }
        }
        followedHandles = updated
        FacebookLocalStore.writeFollowed(context, updated)
        Toast.makeText(
            context,
            if (exists) "Unfollowed $handle locally" else "Following $handle locally",
            Toast.LENGTH_SHORT,
        ).show()
    }

    fun setReaction(postId: String, reaction: FacebookReaction?) {
        val updated = if (reaction == null) reactions - postId else reactions + (postId to reaction)
        reactions = updated
        FacebookLocalStore.writeReactions(context, updated)
    }

    fun toggleSave(postId: String) {
        val saving = postId !in savedPostIds
        savedPostIds = if (saving) savedPostIds + postId else savedPostIds - postId
        FacebookLocalStore.writeSaved(context, savedPostIds)
        Toast.makeText(context, if (saving) "Saved locally" else "Removed from saved", Toast.LENGTH_SHORT).show()
    }

    fun shareLink(url: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Share link")) }
    }

    fun openExternalBrowser(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    fun openPageProfile(handle: String, exactUrl: String? = null) {
        if (handle.isBlank()) return
        if (activeTab == FacebookTab.WATCH && watchOrigin == FacebookTab.PAGES) watchOrigin = FacebookTab.FEED
        profileOrigin = activeTab
        selectedPageHandle = handle
        webPageUrl = exactUrl ?: "https://www.facebook.com/$handle/"
        activeTab = FacebookTab.PAGES
    }

    fun openInWebTab(url: String) {
        val normalized = publicPageUrl(url) ?: return
        if (activeTab == FacebookTab.WATCH && watchOrigin == FacebookTab.WEB) watchOrigin = FacebookTab.FEED
        if (activeTab != FacebookTab.WEB) webOrigin = activeTab
        directRequest = null
        webPageUrl = normalized
        input = normalized
        activeTab = FacebookTab.WEB
        webReloadNonce++
    }

    fun openSearch() {
        resultDestination = null
        searchExpanded = true
        if (isFacebookPage(input)) input = desktopRequest?.query.orEmpty()
        invalidInput = false
    }

    fun playVideo(post: FacebookPublicPost) {
        if (activeTab != FacebookTab.WATCH) watchOrigin = activeTab
        if (watchOrigin == FacebookTab.PAGES && profileOrigin == FacebookTab.WATCH) profileOrigin = FacebookTab.FEED
        watchStart = post.id
        explicitPlay = post.id
        val related = desktopRequest?.posts.orEmpty().takeIf { results -> results.any { it.id == post.id } }.orEmpty()
        watchItems = (listOf(post) + (related + posts).filter { it.videoUrl.isNotBlank() }).distinctBy { it.id }
        activeTab = FacebookTab.WATCH
    }

    fun submitInput() {
        val url = if (looksLikeLink && !keyword.contains("://")) {
            "https://$keyword".takeIf(::isFacebookPage)
        } else publicPageUrl(input)
        invalidInput = url == null
        if (url != null) {
            focusManager.clearFocus()
            keyboardController?.hide()
            searchExpanded = false
            desktopRequest = null
            webPageUrl = url
            val handle = FacebookPublicFeed.extractHandle(url)
            if (FacebookPublicFeed.isPostUrl(url)) {
                openInWebTab(url)
                directRequest = url
            } else if (handle != null && activeTab != FacebookTab.WEB) {
                openPageProfile(handle, url)
            } else {
                openInWebTab(url)
            }
        }
    }

    fun searchDesktop() {
        if (keyword.isBlank()) return
        if (looksLikeLink) {
            submitInput()
            return
        }
        focusManager.clearFocus()
        keyboardController?.hide()
        directRequest = null
        invalidInput = false
        searchExpanded = true
        resultDestination = null
        desktopRequest = FacebookDesktopRequest(keyword)
    }

    // Each request owns its result state. An old callback cannot publish into a newer request.
    LaunchedEffect(desktopRequest) {
        val request = desktopRequest ?: return@LaunchedEffect
        try {
            request.posts = DesktopSearch.facebook(context, request.query)
                .filter { isFacebookPage(it.permalink) }
                .distinctBy { it.permalink }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            request.failed = true
        } finally {
            request.loading = false
        }
    }

    LaunchedEffect(directRequest, activeTab) {
        val url = directRequest ?: return@LaunchedEffect
        if (activeTab != FacebookTab.WEB) {
            directRequest = null
            return@LaunchedEffect
        }
        val post = FacebookPublicFeed.discoverPost(url)
        if (url != directRequest || activeTab != FacebookTab.WEB) return@LaunchedEffect
        directRequest = null
        if (post != null) {
            publicPosts = (listOf(post) + publicPosts).distinctBy { it.id }
            if (post.videoUrl.isNotBlank()) {
                playVideo(post)
                explicitPlay = null
                watchOrigin = if (webOrigin == FacebookTab.WATCH) FacebookTab.FEED else webOrigin
            } else detailPost = post
        }
    }

    LaunchedEffect(loaded, discovered, publicPosts, followedHandles, reloadNonce, activeTab == FacebookTab.FEED) {
        val candidates = (publicPosts + discovered + loaded).distinctBy { it.id }
        val ranked = rankFacebook(context, candidates, followedHandles, reactions, savedPostIds)
        posts = ranked
        val videos = ranked.filter { it.videoUrl.isNotBlank() }
        watchItems = if (activeTab == FacebookTab.WATCH || selectedPageHandle != null && profileOrigin == FacebookTab.WATCH) {
            (watchItems + videos).distinctBy { it.id }
        } else videos
    }

    LaunchedEffect(followedHandles, reloadNonce) {
        followedHandles.chunked(3).forEach { batch ->
            batch.map { handle ->
                launch {
                    val fresh = FacebookPublicFeed.loadPagePosts(handle)
                    if (fresh.isNotEmpty()) publicPosts = (fresh + publicPosts).distinctBy { it.id }
                }
            }.forEach { it.join() }
        }
    }

    LaunchedEffect(followedHandles, reloadNonce) {
        if (posts.isEmpty()) isLoadingFeed = true
        val handlesToFetch = (followedHandles + FacebookPublicFeed.starterPages.map { it.handle })
            .distinctBy { it.lowercase() }
        val (loadedPages, loadedPosts) = FacebookPublicFeed.loadPublicFeed(handlesToFetch)
        pages = loadedPages
        if (loadedPosts.isNotEmpty()) loaded = loadedPosts
        isLoadingFeed = false
        isRefreshing = false
    }

    LaunchedEffect(selectedPageHandle, reloadNonce) {
        val handle = selectedPageHandle
        if (handle == null) {
            activePageProfile = null
            activePagePosts = emptyList()
            isLoadingPage = false
            return@LaunchedEffect
        }
        isLoadingPage = true
        activePagePosts = emptyList()
        activePageProfile = FacebookPublicFeed.starterProfile(handle)
        val publicJob = launch {
            val fresh = FacebookPublicFeed.loadPagePosts(handle)
            if (fresh.isNotEmpty()) publicPosts = (fresh + publicPosts).distinctBy { it.id }
        }
        val profileJob = launch {
            activePageProfile = FacebookPublicFeed.loadPageProfile(webPageUrl.takeIf {
                FacebookPublicFeed.extractHandle(it).equals(handle, ignoreCase = true)
            } ?: handle)
        }
        val postsJob = launch {
            activePagePosts = FacebookPublicFeed.loadPostsForHandle(handle)
        }
        profileJob.join()
        postsJob.join()
        publicJob.join()
        isLoadingPage = false
    }

    val handleBack: () -> Unit = {
        when {
            showInfoSheet -> showInfoSheet = false
            detailPost != null -> detailPost = null
            searchExpanded -> {
                searchExpanded = false
                focusManager.clearFocus()
                keyboardController?.hide()
            }
            desktopRequest != null && activeTab == resultDestination -> {
                activeTab = resultsOrigin ?: FacebookTab.FEED
                resultDestination = null
                input = desktopRequest?.query.orEmpty()
                searchExpanded = true
            }
            activeTab == FacebookTab.WEB -> activeTab = webOrigin
            activeTab == FacebookTab.PAGES && selectedPageHandle != null -> {
                selectedPageHandle = null
                activeTab = profileOrigin
            }
            activeTab == FacebookTab.WATCH -> {
                activeTab = watchOrigin
                watchOrigin = FacebookTab.FEED
                if (activeTab == FacebookTab.PAGES && profileOrigin == FacebookTab.WATCH) profileOrigin = FacebookTab.FEED
            }
            activeTab != FacebookTab.FEED -> activeTab = FacebookTab.FEED
            feedState.canScrollBackward -> { scope.launch { feedState.animateScrollToItem(0) } }
            else -> back()
        }
    }
    BackHandler(onBack = handleBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        // Authentic Facebook Android Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surface)
                .height(54.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = handleBack)
                    .semantics { contentDescription = "Back" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = "facebook",
                color = palette.wordmarkColor,
                style = TextStyle(
                    fontFamily = Inter,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-1.1).sp,
                ),
            )
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(palette.blueTintBg)
                    .clickable(role = Role.Button, onClick = back)
                    .padding(horizontal = 6.dp, vertical = 9.dp),
            ) {
                Text(
                    text = "Instagram",
                    color = palette.metaBlue,
                    style = TextStyle(fontFamily = Inter, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                )
            }
            Spacer(Modifier.weight(1f))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FacebookCircleAction(
                    icon = Icons.Rounded.Search,
                    contentDescription = "Search Facebook public page",
                    palette = palette,
                    active = searchExpanded,
                    onClick = { if (searchExpanded) searchExpanded = false else openSearch() },
                )
                FacebookCircleAction(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Refresh public Facebook feed",
                    palette = palette,
                    onClick = {
                        isRefreshing = true
                        reloadNonce++
                        if (activeTab == FacebookTab.WEB) webReloadNonce++
                    },
                )
                FacebookCircleAction(
                    icon = Icons.Outlined.Info,
                    contentDescription = "Facebook public data info",
                    palette = palette,
                    onClick = { showInfoSheet = true },
                )
            }
        }

        // Expandable Facebook Page / URL Search Bar
        AnimatedVisibility(visible = searchExpanded || activeTab == FacebookTab.WEB) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(palette.pillBg)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (input.isEmpty()) {
                                Text(
                                    text = "Keywords, page or Facebook link",
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp),
                                )
                            }
                            BasicTextField(
                                value = input,
                                onValueChange = {
                                    desktopRequest = null
                                    directRequest = null
                                    input = it
                                    invalidInput = false
                                },
                                singleLine = true,
                                textStyle = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, color = palette.textPrimary),
                                cursorBrush = SolidColor(palette.metaBlue),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { searchDesktop() }),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (input.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(palette.textSecondary.copy(alpha = 0.25f))
                                    .clickable(role = Role.Button) {
                                        input = ""
                                        desktopRequest = null
                                        directRequest = null
                                        invalidInput = false
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear",
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(if (input.isNotBlank()) palette.metaBlue else palette.pillBg)
                            .clickable(enabled = keyword.isNotBlank(), role = Role.Button, onClick = ::searchDesktop)
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (looksLikeLink) "Open" else "Search",
                            color = if (input.isNotBlank()) Color.White else palette.textSecondary,
                            style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
                if (!looksLikeLink) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Desktop web search", color = palette.textSecondary, fontSize = 12.sp)
                        if (publicPageUrl(keyword) != null) {
                            Text(
                                "Open page",
                                color = palette.metaBlue,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                modifier = Modifier.clickable(role = Role.Button, onClick = ::submitInput)
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
                if (invalidInput) {
                    Text(
                        text = "Enter a valid page handle or HTTPS facebook.com link.",
                        color = palette.reactionLove,
                        style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp),
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }
        }

        // Authentic Facebook Android 4-Tab Top Navigation Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surface)
                .height(46.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FacebookTab.entries.forEach { tab ->
                val selected = activeTab == tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                        ) {
                            searchExpanded = false
                            resultDestination = null
                            if (tab == FacebookTab.WEB) webOrigin = FacebookTab.FEED
                            if (tab == FacebookTab.WATCH && activeTab != tab) {
                                watchOrigin = FacebookTab.FEED
                                explicitPlay = null
                                watchItems = posts.filter { it.videoUrl.isNotBlank() }
                            }
                            activeTab = tab
                            if (tab == FacebookTab.WEB && input.isBlank()) {
                                input = webPageUrl
                            }
                            if (tab != FacebookTab.PAGES) selectedPageHandle = null
                        }
                        .semantics { contentDescription = tab.label },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = null,
                            tint = if (selected) palette.metaBlue else palette.textSecondary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth(0.76f)
                                .height(2.8.dp)
                                .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                                .background(palette.metaBlue),
                        )
                    }
                }
            }
        }
        HorizontalDivider(thickness = 0.6.dp, color = palette.divider)

        // Active Tab Body
        Box(modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            val request = desktopRequest
            if (searchExpanded && request != null && request.query == keyword) {
                FacebookDesktopResults(
                    request = request,
                    palette = palette,
                    onRetry = ::searchDesktop,
                    onOpen = { post ->
                        searchExpanded = false
                        resultsOrigin = activeTab
                        resultDestination = FacebookTab.WEB
                        openInWebTab(post.permalink)
                    },
                    onPlay = { post ->
                        searchExpanded = false
                        resultsOrigin = activeTab
                        resultDestination = FacebookTab.WATCH
                        playVideo(post)
                    },
                )
            } else when (activeTab) {
                FacebookTab.FEED -> {
                    PullToRefreshBox(
                        isRefreshing = isRefreshing,
                        onRefresh = {
                            isRefreshing = true
                            reloadNonce++
                        },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        LazyColumn(
                            state = feedState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            // Composer-style Public Page Opener Bar
                            item(key = "fb_composer_bar") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(palette.surface)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    FacebookAvatar(
                                        name = "Vista",
                                        avatarUrl = null,
                                        size = 38.dp,
                                        palette = palette,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(38.dp)
                                            .clip(CircleShape)
                                            .border(0.8.dp, palette.divider, CircleShape)
                                            .clickable(role = Role.Button, onClick = ::openSearch)
                                            .padding(horizontal = 14.dp),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        Text(
                                            text = "Search Facebook posts, pages or links…",
                                            color = palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp),
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(palette.blueTintBg)
                                            .clickable(role = Role.Button) {
                                                openInWebTab(webPageUrl)
                                            }
                                            .semantics { contentDescription = "Open public Facebook web" },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Public,
                                            contentDescription = null,
                                            tint = palette.metaBlue,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }

                            // Authentic Rectangular Facebook Stories / Public Pages Carousel
                            item(key = "fb_stories_carousel") {
                                FacebookStoriesCarousel(
                                    pages = pages,
                                    palette = palette,
                                    onOpenPage = { openPageProfile(it.handle, it.pageUrl) },
                                    onOpenSearch = ::openSearch,
                                )
                            }

                            if (isLoadingFeed && posts.isEmpty()) {
                                items(3, key = { "fb_skel_$it" }) {
                                    FacebookPostSkeleton(palette)
                                }
                            } else if (posts.isEmpty()) {
                                item(key = "fb_empty_feed") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(palette.surface)
                                            .padding(horizontal = 24.dp, vertical = 32.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = "No public feed items loaded yet",
                                            color = palette.textPrimary,
                                            style = TextStyle(fontFamily = Inter, fontSize = 15.5.sp, fontWeight = FontWeight.Bold),
                                        )
                                        Text(
                                            text = "Pull to refresh public feeds, or open any page directly in the Web tab.",
                                            color = palette.textSecondary,
                                            textAlign = TextAlign.Center,
                                            style = TextStyle(fontFamily = Inter, fontSize = 13.sp, lineHeight = 18.sp),
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(palette.metaBlue)
                                                .clickable(role = Role.Button) { reloadNonce++ }
                                                .padding(horizontal = 18.dp, vertical = 9.dp),
                                        ) {
                                            Text(
                                                text = "Reload public feed",
                                                color = Color.White,
                                                style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(posts, key = { it.id }) { post ->
                                    val following = followedHandles.any { it.equals(post.pageHandle, ignoreCase = true) }
                                    FacebookPostCard(
                                        post = post,
                                        palette = palette,
                                        isFollowing = following,
                                        reaction = reactions[post.id],
                                        isSaved = post.id in savedPostIds,
                                        onOpenPage = {
                                            if (post.pageHandle.isBlank()) openInWebTab(post.permalink)
                                            else openPageProfile(post.pageHandle, post.facebookPageUrl)
                                        },
                                        onToggleFollow = { toggleFollow(post.pageHandle) },
                                        onSetReaction = { rx -> setReaction(post.id, rx) },
                                        onToggleSave = { toggleSave(post.id) },
                                        onOpenDetails = { detailPost = post },
                                        onPlay = { playVideo(post) },
                                        onOpenWeb = { openInWebTab(post.permalink.takeIf(::isFacebookPage) ?: post.facebookPageUrl) },
                                        onShare = { shareLink(post.permalink.ifBlank { post.facebookPageUrl }) },
                                        onDownloadVideo = if (post.videoUrl.isNotBlank()) {
                                            {
                                                scope.launch {
                                                    selectiveDownloader.downloadDirectMedia(
                                                        id = "fb_${post.id}",
                                                        url = post.videoUrl,
                                                        isVideo = true,
                                                        type = DownloadMediaType.REEL,
                                                    )
                                                }
                                            }
                                        } else {
                                            null
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                FacebookTab.PAGES -> {
                    val activeHandle = selectedPageHandle
                    if (activeHandle != null) {
                        FacebookPageProfileView(
                            profile = activePageProfile ?: FacebookPublicFeed.starterProfile(activeHandle),
                            posts = (posts.filter { it.pageHandle.equals(activeHandle, true) } + activePagePosts).distinctBy { it.id },
                            isLoading = isLoadingPage,
                            isFollowing = followedHandles.any { it.equals(activeHandle, ignoreCase = true) },
                            reactions = reactions,
                            savedPostIds = savedPostIds,
                            palette = palette,
                            onBackToDirectory = { selectedPageHandle = null },
                            onToggleFollow = { toggleFollow(activeHandle) },
                            onOpenWeb = { url -> openInWebTab(url) },
                            onShare = ::shareLink,
                            onSetReaction = ::setReaction,
                            onToggleSave = ::toggleSave,
                            onOpenDetails = { detailPost = it },
                            onPlay = ::playVideo,
                            onDownloadVideo = { post ->
                                scope.launch {
                                    selectiveDownloader.downloadDirectMedia(
                                        id = "fb_${post.id}",
                                        url = post.videoUrl,
                                        isVideo = true,
                                        type = DownloadMediaType.REEL,
                                    )
                                }
                            },
                        )
                    } else {
                        FacebookPagesDirectoryView(
                            pages = pages,
                            followedHandles = followedHandles,
                            palette = palette,
                            onOpenPage = { openPageProfile(it.handle, it.pageUrl) },
                            onOpenWeb = { openInWebTab(it.pageUrl) },
                            onToggleFollow = ::toggleFollow,
                            onOpenSearch = ::openSearch,
                        )
                    }
                }

                FacebookTab.WATCH -> {
                    FacebookWatchTabView(
                        videoPosts = watchItems,
                        startId = watchStart,
                        explicitPlay = explicitPlay,
                        onPage = { watchStart = it },
                        obscured = searchExpanded || detailPost != null || showInfoSheet,
                        isLoading = isLoadingFeed,
                        autoPlayEnabled = mediaPolicy.autoPlayReels,
                        palette = palette,
                        reactions = reactions,
                        onOpenPage = {
                            if (it.pageHandle.isBlank()) openInWebTab(it.permalink)
                            else openPageProfile(it.pageHandle, it.facebookPageUrl)
                        },
                        onSetReaction = ::setReaction,
                        onShare = { shareLink(it.permalink.ifBlank { it.facebookPageUrl }) },
                        onDownload = { post ->
                            scope.launch {
                                selectiveDownloader.downloadDirectMedia(
                                    id = "fb_watch_${post.id}",
                                    url = post.videoUrl,
                                    isVideo = true,
                                    type = DownloadMediaType.REEL,
                                )
                            }
                        },
                    )
                }

                FacebookTab.WEB -> {
                    FacebookSafeWebViewTab(
                        url = webPageUrl,
                        reload = webReloadNonce,
                        palette = palette,
                        onRetry = { webReloadNonce++ },
                        onOpenExternal = { openExternalBrowser(webPageUrl) },
                        onBackToFeed = { activeTab = FacebookTab.FEED },
                    )
                }
            }
        }
    }

    // Post Details Modal Sheet
    detailPost?.let { post ->
        ModalBottomSheet(
            onDismissRequest = { detailPost = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = palette.surface,
            contentColor = palette.textPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FacebookAvatar(
                        name = post.pageName,
                        avatarUrl = post.pageAvatarUrl,
                        size = 42.dp,
                        palette = palette,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = post.pageName,
                                color = palette.textPrimary,
                                style = TextStyle(fontFamily = Inter, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                            )
                            if (post.verified) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = palette.metaBlue,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                        Text(
                            text = "${post.publicationTime} · ${post.sourceBadge}",
                            color = palette.textSecondary,
                            style = TextStyle(fontFamily = Inter, fontSize = 12.sp),
                        )
                    }
                }
                if (post.videoUrl.isNotBlank()) {
                    Text(
                        "Play video",
                        color = palette.metaBlue,
                        modifier = Modifier.clickable(role = Role.Button) {
                            detailPost = null
                            playVideo(post)
                        }.padding(12.dp),
                    )
                } else if (post.imageUrl.isNotBlank()) {
                    AsyncImage(
                        model = post.imageUrl,
                        contentDescription = post.title,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.4f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.pillBg),
                        contentScale = ContentScale.Crop,
                    )
                }
                Text(
                    text = post.body,
                    color = palette.textPrimary,
                    style = TextStyle(fontFamily = Inter, fontSize = 14.sp, lineHeight = 20.sp),
                )
                HorizontalDivider(thickness = 0.6.dp, color = palette.divider)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.metaBlue)
                            .clickable(role = Role.Button) {
                                detailPost = null
                                openInWebTab(post.permalink.takeIf(::isFacebookPage) ?: post.facebookPageUrl)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Open on FB Web",
                            color = Color.White,
                            style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.pillBg)
                            .clickable(role = Role.Button) {
                                detailPost = null
                                openExternalBrowser(post.permalink.ifBlank { post.facebookPageUrl })
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Open source",
                            color = palette.textPrimary,
                            style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    // Public Data Transparency Sheet
    if (showInfoSheet) {
        ModalBottomSheet(
            onDismissRequest = { showInfoSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = palette.surface,
            contentColor = palette.textPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = palette.metaBlue,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        text = "Public Facebook Mode & Privacy",
                        color = palette.textPrimary,
                        style = TextStyle(fontFamily = Inter, fontSize = 17.sp, fontWeight = FontWeight.Bold),
                    )
                }
                Text(
                    text = "• Works strictly with public data — no Facebook account login or credentials are sent or stored.\n" +
                        "• Feed & Watch load verified public RSS/Atom and Wikimedia Commons feeds (NASA, ESA, Wikimedia, Behold), plus public Open Graph metadata when served by facebook.com.\n" +
                        "• The Web tab loads HTTPS facebook.com pages with third-party cookies disabled. If Facebook requires sign-in for a page, Vista reports it honestly without bypassing access controls.\n" +
                        "• Local follows, reactions, and saved bookmarks stay 100% on your device.",
                    color = palette.textSecondary,
                    style = TextStyle(fontFamily = Inter, fontSize = 13.sp, lineHeight = 19.sp),
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun FacebookCircleAction(
    icon: ImageVector,
    contentDescription: String,
    palette: FacebookPalette,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (active) palette.blueTintBg else palette.pillBg)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) palette.metaBlue else palette.textPrimary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun FacebookPagesDirectoryView(
    pages: List<FacebookPublicPageProfile>,
    followedHandles: List<String>,
    palette: FacebookPalette,
    onOpenPage: (FacebookPublicPageProfile) -> Unit,
    onOpenWeb: (FacebookPublicPageProfile) -> Unit,
    onToggleFollow: (String) -> Unit,
    onOpenSearch: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "pages_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Public Pages",
                        color = palette.textPrimary,
                        style = TextStyle(fontFamily = Inter, fontSize = 18.sp, fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "Follow locally or search any facebook.com page",
                        color = palette.textSecondary,
                        style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp),
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.blueTintBg)
                        .clickable(role = Role.Button, onClick = onOpenSearch)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = palette.metaBlue, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Add page",
                        color = palette.metaBlue,
                        style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }

        items(pages, key = { "page_dir_${it.handle}" }) { page ->
            val following = followedHandles.any { it.equals(page.handle, ignoreCase = true) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .clickable(role = Role.Button) { onOpenPage(page) }
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FacebookAvatar(
                        name = page.displayName,
                        avatarUrl = page.avatarUrl,
                        size = 54.dp,
                        palette = palette,
                        ringBlue = following,
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = page.displayName,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(fontFamily = Inter, fontSize = 15.5.sp, fontWeight = FontWeight.Bold),
                            )
                            if (page.verified) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = palette.metaBlue,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                        Text(
                            text = page.category,
                            color = palette.textSecondary,
                            style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                        )
                        Text(
                            text = page.description,
                            color = palette.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp, lineHeight = 17.sp),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (following) palette.pillBg else palette.metaBlue)
                            .clickable(role = Role.Button) { onToggleFollow(page.handle) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (following) "Following" else "Follow",
                            color = if (following) palette.textPrimary else Color.White,
                            style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.pillBg)
                            .clickable(role = Role.Button) { onOpenWeb(page) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Open Web",
                            color = palette.textPrimary,
                            style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FacebookPageProfileView(
    profile: FacebookPublicPageProfile,
    posts: List<FacebookPublicPost>,
    isLoading: Boolean,
    isFollowing: Boolean,
    reactions: Map<String, FacebookReaction>,
    savedPostIds: Set<String>,
    palette: FacebookPalette,
    onBackToDirectory: () -> Unit,
    onToggleFollow: () -> Unit,
    onOpenWeb: (String) -> Unit,
    onShare: (String) -> Unit,
    onSetReaction: (String, FacebookReaction?) -> Unit,
    onToggleSave: (String) -> Unit,
    onOpenDetails: (FacebookPublicPost) -> Unit,
    onPlay: (FacebookPublicPost) -> Unit,
    onDownloadVideo: (FacebookPublicPost) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Authentic Facebook Android Page Profile Header (Cover + Overlapping Circular Avatar)
        item(key = "fb_page_header_${profile.handle}") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface),
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(206.dp)) {
                    // Cover Banner
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .background(
                                Brush.linearGradient(listOf(palette.metaBlue, Color(0xFF0052CC))),
                            ),
                    ) {
                        if (profile.coverUrl.isNotBlank()) {
                            AsyncImage(
                                model = profile.coverUrl,
                                contentDescription = "${profile.displayName} cover photo",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.52f))
                                .clickable(role = Role.Button, onClick = onBackToDirectory)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "← All pages",
                                color = Color.White,
                                style = TextStyle(fontFamily = Inter, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                            )
                        }
                    }

                    // Overlapping Left-Aligned Circular Avatar with Crisp Border
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 14.dp)
                            .size(96.dp)
                            .clip(CircleShape)
                            .background(palette.surface)
                            .padding(4.dp),
                    ) {
                        FacebookAvatar(
                            name = profile.displayName,
                            avatarUrl = profile.avatarUrl,
                            size = 88.dp,
                            palette = palette,
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = profile.displayName,
                            color = palette.textPrimary,
                            style = TextStyle(fontFamily = Inter, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold),
                        )
                        if (profile.verified) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Verified",
                                tint = palette.metaBlue,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Text(
                        text = profile.category,
                        color = palette.textSecondary,
                        style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    )
                    Text(
                        text = profile.description,
                        color = palette.textPrimary,
                        style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, lineHeight = 19.sp),
                    )
                    Text(
                        text = profile.sourceNote,
                        color = palette.metaBlue,
                        style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                    )

                    Spacer(Modifier.height(4.dp))
                    // Facebook Action Row: Follow + Open Web + Share
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isFollowing) palette.pillBg else palette.metaBlue)
                                .clickable(role = Role.Button, onClick = onToggleFollow),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            if (isFollowing) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                            }
                            Text(
                                text = if (isFollowing) "Following" else "Follow",
                                color = if (isFollowing) palette.textPrimary else Color.White,
                                style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                            )
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.pillBg)
                                .clickable(role = Role.Button) { onOpenWeb(profile.pageUrl) },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Open Web",
                                color = palette.textPrimary,
                                style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.pillBg)
                                .clickable(role = Role.Button) { onShare(profile.pageUrl) }
                                .semantics { contentDescription = "Share page" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        if (isLoading) {
            item(key = "fb_page_loading") {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(2.5.dp),
                    color = palette.metaBlue,
                    trackColor = palette.pillBg,
                )
            }
        }

        if (posts.isEmpty() && !isLoading) {
            item(key = "fb_page_empty_posts") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.surface)
                        .padding(horizontal = 20.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = if (profile.requiresLoginOnWeb) {
                            "Facebook restricts unauthenticated posts for ${profile.displayName}"
                        } else {
                            "No public RSS or Open Graph posts available"
                        },
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center,
                        style = TextStyle(fontFamily = Inter, fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "Open the safe in-app Facebook Web tab to view what Facebook serves publicly for this page.",
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center,
                        style = TextStyle(fontFamily = Inter, fontSize = 13.sp, lineHeight = 18.sp),
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.metaBlue)
                            .clickable(role = Role.Button) { onOpenWeb(profile.pageUrl) }
                            .padding(horizontal = 18.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = "Open in Web tab",
                            color = Color.White,
                            style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
            }
        } else {
            items(posts, key = { "page_post_${it.id}" }) { post ->
                FacebookPostCard(
                    post = post,
                    palette = palette,
                    isFollowing = isFollowing,
                    reaction = reactions[post.id],
                    isSaved = post.id in savedPostIds,
                    onOpenPage = { onOpenWeb(profile.pageUrl) },
                    onToggleFollow = onToggleFollow,
                    onSetReaction = { rx -> onSetReaction(post.id, rx) },
                    onToggleSave = { onToggleSave(post.id) },
                    onOpenDetails = { onOpenDetails(post) },
                    onPlay = { onPlay(post) },
                    onOpenWeb = { onOpenWeb(post.permalink.takeIf(::isFacebookPage) ?: profile.pageUrl) },
                    onShare = { onShare(post.permalink.ifBlank { profile.pageUrl }) },
                    onDownloadVideo = if (post.videoUrl.isNotBlank()) {
                        { onDownloadVideo(post) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@Composable
private fun FacebookWatchTabView(
    videoPosts: List<FacebookPublicPost>,
    startId: String?,
    explicitPlay: String?,
    onPage: (String) -> Unit,
    obscured: Boolean,
    isLoading: Boolean,
    autoPlayEnabled: Boolean,
    palette: FacebookPalette,
    reactions: Map<String, FacebookReaction>,
    onOpenPage: (FacebookPublicPost) -> Unit,
    onSetReaction: (String, FacebookReaction?) -> Unit,
    onShare: (FacebookPublicPost) -> Unit,
    onDownload: (FacebookPublicPost) -> Unit,
) {
    if (videoPosts.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize().padding(28.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (isLoading) "Looking for public videos…" else "No playable public videos available.",
                color = palette.textSecondary,
                textAlign = TextAlign.Center,
                style = TextStyle(fontFamily = Inter, fontSize = 14.sp),
            )
        }
        return
    }

    val pager = rememberPagerState(
        initialPage = videoPosts.indexOfFirst { it.id == startId }.coerceAtLeast(0),
        pageCount = { videoPosts.size },
    )
    val scope = rememberCoroutineScope()
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val selected = videoPosts.getOrNull(pager.settledPage)?.id
    LaunchedEffect(selected) { selected?.let(onPage) }
    var manualPlay by remember(selected) { mutableStateOf(selected == explicitPlay) }
    var paused by remember(selected, autoPlayEnabled) { mutableStateOf(false) }
    VerticalPager(
        state = pager,
        modifier = Modifier.fillMaxSize(),
        key = { videoPosts[it].id },
    ) { index ->
            val post = videoPosts[index]
            val active = post.id == selected && (autoPlayEnabled || manualPlay)
            val playing = active && !paused && !obscured && lifecycle == Lifecycle.State.RESUMED
            var failed by remember(post.videoUrl) { mutableStateOf(false) }
            var attempt by remember(post.videoUrl) { mutableIntStateOf(0) }
            val reaction = reactions[post.id]
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.surface),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { onOpenPage(post) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FacebookAvatar(name = post.pageName, avatarUrl = post.pageAvatarUrl, size = 38.dp, palette = palette)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = post.pageName,
                            color = palette.textPrimary,
                            style = TextStyle(fontFamily = Inter, fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "${post.publicationTime} · ${post.sourceBadge}",
                            color = palette.textSecondary,
                            style = TextStyle(fontFamily = Inter, fontSize = 12.sp),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.blueTintBg)
                            .clickable(role = Role.Button) { onDownload(post) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, tint = palette.metaBlue, modifier = Modifier.size(15.dp))
                        Text(
                            text = "Download",
                            color = palette.metaBlue,
                            style = TextStyle(fontFamily = Inter, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
                Text(
                    text = post.body,
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, lineHeight = 18.5.sp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(Color.Black)
                        .clickable(role = Role.Button) {
                            paused = playing && !failed
                            if (failed) {
                                attempt++
                                failed = false
                            }
                            manualPlay = true
                        }
                        .semantics {
                            contentDescription = when {
                                failed -> "Retry video"
                                playing -> "Pause video"
                                else -> "Play video"
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    key(attempt) {
                        ReelMediaSurface(
                            owner = post.pageHandle.ifBlank { post.pageName },
                            url = post.permalink,
                            title = post.body,
                            image = post.imageUrl,
                            video = post.videoUrl,
                            active = active,
                            paused = !playing,
                            onFailure = { failed = true },
                            onEnd = if (autoPlayEnabled && videoPosts.size > 1) {
                                {
                                    if (playing && !pager.isScrollInProgress) {
                                        scope.launch {
                                            if (index == videoPosts.lastIndex) pager.scrollToPage(0)
                                            else pager.animateScrollToPage(index + 1)
                                        }
                                    }
                                }
                            } else null,
                            muted = false,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    if (failed) {
                        Text("Retry video", color = Color.White, modifier = Modifier.background(Color.Black).padding(12.dp))
                    } else if (!playing) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.6f))
                                .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play video", tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (reaction != null) "${reaction.emoji} ${reaction.label} · Local" else "👍 Like locally",
                        color = if (reaction != null) palette.metaBlue else palette.textSecondary,
                        style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.clickable(role = Role.Button) {
                            onSetReaction(post.id, if (reaction == null) FacebookReaction.LIKE else null)
                        },
                    )
                    Text("${index + 1} / ${videoPosts.size}", color = palette.textSecondary, fontSize = 13.sp)
                    Text(
                        text = "Share",
                        color = palette.textSecondary,
                        style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.clickable(role = Role.Button) { onShare(post) },
                    )
                }
            }
    }
}

@Composable
private fun FacebookSafeWebViewTab(
    url: String,
    reload: Int,
    palette: FacebookPalette,
    onRetry: () -> Unit,
    onOpenExternal: () -> Unit,
    onBackToFeed: () -> Unit,
) {
    key(url, reload) {
        var loading by remember { mutableStateOf(true) }
        var failed by remember { mutableStateOf(false) }
        var restricted by remember { mutableStateOf(false) }

        Column(modifier = Modifier.fillMaxSize().background(palette.surface)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.canvas)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = null,
                    tint = palette.metaBlue,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = url.removePrefix("https://"),
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Browser",
                    color = palette.metaBlue,
                    style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(role = Role.Button, onClick = onOpenExternal)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            HorizontalDivider(thickness = 0.5.dp, color = palette.divider)
            if (loading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(2.5.dp),
                    color = palette.metaBlue,
                    trackColor = palette.pillBg,
                )
            }
            if (failed) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(palette.blueTintBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = palette.metaBlue,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (restricted) {
                            "Facebook restricted or gated this page without sign-in."
                        } else {
                            "Could not load the public Facebook web page."
                        },
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center,
                        style = TextStyle(fontFamily = Inter, fontSize = 15.5.sp, fontWeight = FontWeight.Bold),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Facebook controls what loads inside signed-out WebViews. You can keep reading public feeds in Vista or open this page in your browser.",
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center,
                        style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp, lineHeight = 18.sp),
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.metaBlue)
                                .clickable(role = Role.Button, onClick = onBackToFeed)
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                        ) {
                            Text(
                                text = "Public Feed",
                                color = Color.White,
                                style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.pillBg)
                                .clickable(role = Role.Button, onClick = onRetry)
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                        ) {
                            Text(
                                text = "Retry",
                                color = palette.textPrimary,
                                style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                            )
                        }
                    }
                }
            } else {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        WebView(context).apply {
                            DesktopSearch.configure(this)
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView,
                                    request: WebResourceRequest,
                                ): Boolean {
                                    if (!request.isForMainFrame) return false
                                    val scheme = request.url.scheme.orEmpty().lowercase()
                                    if (scheme != "http" && scheme != "https") {
                                        return true
                                    }
                                    val target = request.url.toString()
                                    val external = !isFacebookPage(target)
                                    val path = request.url.path.orEmpty()
                                    val login = !external && (path.startsWith("/login") || path.startsWith("/checkpoint"))
                                    if (login || (external && !request.hasGesture())) {
                                        restricted = login
                                        loading = false
                                        failed = true
                                    }
                                    return external || login
                                }

                                override fun onPageFinished(view: WebView, finishedUrl: String) {
                                    loading = false
                                    if (!isFacebookPage(finishedUrl)) {
                                        failed = true
                                        return
                                    }
                                    val lowerTitle = view.title.orEmpty().trim().lowercase()
                                    val login = finishedUrl.lowercase().contains("/login") ||
                                        finishedUrl.lowercase().contains("/checkpoint") ||
                                        lowerTitle.contains("log in") || lowerTitle.contains("sign up")
                                    if (login || lowerTitle == "error" || lowerTitle.contains("error facebook")) {
                                        restricted = login
                                        failed = true
                                        return
                                    }
                                    view.evaluateJavascript(DesktopSearch.VIEWPORT_JS, null)
                                    view.postDelayed(
                                        {
                                            if (!view.isAttachedToWindow || view.url != finishedUrl) return@postDelayed
                                            view.evaluateJavascript(
                                                "(function(){var t=(document.title||'').toLowerCase();var b=(document.body&&document.body.innerText?document.body.innerText.trim().length:0);return t+'|'+b;})()",
                                            ) { raw ->
                                                val clean = raw.orEmpty().trim('"')
                                                val parts = clean.split('|')
                                                val title = parts.getOrNull(0).orEmpty()
                                                val bodyLen = parts.lastOrNull()?.toIntOrNull() ?: 1
                                                if (bodyLen == 0 || title.contains("error facebook") || title == "error") {
                                                    restricted = false
                                                    failed = true
                                                }
                                            }
                                        },
                                        700,
                                    )
                                }

                                override fun onReceivedError(
                                    view: WebView,
                                    request: WebResourceRequest,
                                    error: WebResourceError,
                                ) {
                                    if (request.isForMainFrame) {
                                        loading = false
                                        failed = true
                                    }
                                }

                                override fun onReceivedHttpError(
                                    view: WebView,
                                    request: WebResourceRequest,
                                    response: WebResourceResponse,
                                ) {
                                    if (request.isForMainFrame && response.statusCode >= 400) {
                                        restricted = response.statusCode == 401
                                        loading = false
                                        failed = true
                                    }
                                }
                            }
                            if (isFacebookPage(url)) {
                                val desktop = Uri.parse(url).buildUpon().encodedAuthority("www.facebook.com").build().toString()
                                if (isFacebookPage(desktop)) loadUrl(desktop)
                            }
                        }
                    },
                    onRelease = {
                        it.stopLoading()
                        it.destroy()
                    },
                    update = {},
                )
            }
        }
    }
}

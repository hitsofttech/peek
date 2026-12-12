package com.mustafashakir.peek.ui.home

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mustafashakir.peek.data.instagram.DiscoveryScanResult
import com.mustafashakir.peek.data.instagram.FeaturedReels
import com.mustafashakir.peek.data.instagram.CarouselVideo
import com.mustafashakir.peek.data.instagram.FeedItem
import com.mustafashakir.peek.data.instagram.FollowedStoryBuilder
import com.mustafashakir.peek.data.instagram.InstagramDiscoveryParser
import com.mustafashakir.peek.data.instagram.Profile
import com.mustafashakir.peek.data.instagram.PublicFeed
import com.mustafashakir.peek.data.instagram.Story
import com.mustafashakir.peek.domain.model.InstagramMetadata
import com.mustafashakir.peek.domain.model.LinkKind
import com.mustafashakir.peek.domain.model.MediaLocation
import com.mustafashakir.peek.domain.model.RecentContent
import com.mustafashakir.peek.domain.usecase.ExtractUrlFromTextUseCase
import com.mustafashakir.peek.data.media.DownloadMediaType
import com.mustafashakir.peek.ui.instagram.ActivityBottomSheet
import com.mustafashakir.peek.ui.instagram.DirectLinksBottomSheet
import com.mustafashakir.peek.ui.instagram.DiscoveryBrowserDialog
import com.mustafashakir.peek.ui.instagram.DiscoverySearchEngine
import com.mustafashakir.peek.ui.instagram.FeedFilter
import com.mustafashakir.peek.ui.instagram.InstaTab
import com.mustafashakir.peek.ui.instagram.InstagramBottomNavBar
import com.mustafashakir.peek.ui.instagram.InstagramExploreScreen
import com.mustafashakir.peek.ui.instagram.InstagramHomeFeed
import com.mustafashakir.peek.ui.instagram.InstagramProfileScreen
import com.mustafashakir.peek.ui.instagram.InstagramReelsScreen
import com.mustafashakir.peek.ui.instagram.InstagramStoryViewer
import com.mustafashakir.peek.ui.instagram.PeekLinkBottomSheet
import com.mustafashakir.peek.ui.instagram.PostOptionsBottomSheet
import com.mustafashakir.peek.ui.instagram.SettingsBottomSheet
import com.mustafashakir.peek.ui.instagram.rememberMediaDownloadPolicy
import com.mustafashakir.peek.ui.instagram.rememberSelectiveMediaDownloader
import com.mustafashakir.peek.ui.settings.ServiceSettings
import com.mustafashakir.peek.ui.settings.SettingsSection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mustafashakir.peek.ui.navigation.DirectLinkStatus
import com.mustafashakir.peek.ui.navigation.checkDirectInstagramLinkStatus
import com.mustafashakir.peek.ui.theme.Inter
import com.mustafashakir.peek.ui.theme.LocalInstagramColors
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import java.io.IOException

@Composable
internal fun SocialHome(
    recents: List<RecentContent>,
    profile: String?,
    storyOwner: String?,
    storyId: String?,
    open: (String) -> Unit,
    back: () -> Unit,
    loadProfile: (suspend (String) -> Profile)? = null,
    onVideos: (String?) -> Unit = {},
    onPublicPage: (String) -> Unit = {},
    loadStories: suspend (String) -> List<Story> = PublicFeed::stories,
) {
    val context = LocalContext.current
    val library = (context.applicationContext as? com.mustafashakir.peek.PeekApplication)?.library
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val colors = LocalInstagramColors.current
    val (mediaPolicy, updateMediaPolicy) = rememberMediaDownloadPolicy()
    val selectiveDownloader = rememberSelectiveMediaDownloader(mediaPolicy)

    val followStore = remember { context.getSharedPreferences("local_following", 0) }
    var follows by remember {
        mutableStateOf(
            followStore.getStringSet("accounts", emptySet()).orEmpty()
                .map { it.trim().removePrefix("@").lowercase() }
                .filter { it.isNotBlank() }
                .toSet(),
        )
    }
    var followEpoch by remember { mutableIntStateOf(0) }
    DisposableEffect(followStore) {
        val observer = android.content.SharedPreferences.OnSharedPreferenceChangeListener { prefs, changed ->
            if (changed == "accounts") {
                follows = prefs.getStringSet(changed, emptySet()).orEmpty()
                    .map { it.trim().removePrefix("@").lowercase() }
                    .filter { it.isNotBlank() }
                    .toSet()
            }
        }
        followStore.registerOnSharedPreferenceChangeListener(observer)
        onDispose { followStore.unregisterOnSharedPreferenceChangeListener(observer) }
    }

    val uiStore = remember { context.getSharedPreferences("vista_ui_state", 0) }
    var likedCodes by remember {
        mutableStateOf(uiStore.getStringSet("liked_codes", emptySet()).orEmpty().toSet())
    }
    var savedCodes by remember {
        mutableStateOf(uiStore.getStringSet("saved_codes", emptySet()).orEmpty().toSet())
    }
    var seenStories by remember {
        mutableStateOf(uiStore.getStringSet("seen_stories", emptySet()).orEmpty().toSet())
    }
    var autoDetectClipboard by remember {
        mutableStateOf(uiStore.getBoolean("auto_detect_clipboard", false))
    }
    var detectedClipboardBanner by remember { mutableStateOf<DiscoveryScanResult?>(null) }
    var dismissedClipboardHash by rememberSaveable { mutableIntStateOf(0) }

    DisposableEffect(uiStore) {
        val observer = android.content.SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
            when (key) {
                "liked_codes" -> likedCodes = prefs.getStringSet(key, emptySet()).orEmpty().toSet()
                "saved_codes" -> savedCodes = prefs.getStringSet(key, emptySet()).orEmpty().toSet()
                "seen_stories" -> seenStories = prefs.getStringSet(key, emptySet()).orEmpty().toSet()
                "auto_detect_clipboard" -> autoDetectClipboard = prefs.getBoolean(key, false)
            }
        }
        uiStore.registerOnSharedPreferenceChangeListener(observer)
        onDispose { uiStore.unregisterOnSharedPreferenceChangeListener(observer) }
    }

    fun setAutoDetectClipboardEnabled(enabled: Boolean) {
        autoDetectClipboard = enabled
        uiStore.edit().putBoolean("auto_detect_clipboard", enabled).apply()
        if (!enabled) detectedClipboardBanner = null
    }

    fun toggleFollow(account: String) {
        val normalized = account.trim().removePrefix("@").lowercase()
        if (normalized.isBlank()) return
        val nowFollowing = normalized !in follows
        follows = if (nowFollowing) follows + normalized else follows - normalized
        followStore.edit().putStringSet("accounts", follows).apply()
        if (nowFollowing) {
            followEpoch++
            Toast.makeText(context, "Following @$normalized · Added to Reels & Stories", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Unfollowed @$normalized", Toast.LENGTH_SHORT).show()
        }
    }

    fun toggleLike(code: String) {
        likedCodes = if (code in likedCodes) likedCodes - code else likedCodes + code
        uiStore.edit().putStringSet("liked_codes", likedCodes).apply()
    }

    fun ensureLiked(code: String) {
        if (code !in likedCodes) {
            likedCodes = likedCodes + code
            uiStore.edit().putStringSet("liked_codes", likedCodes).apply()
        }
    }

    fun toggleSave(code: String) {
        val saving = code !in savedCodes
        savedCodes = if (saving) savedCodes + code else savedCodes - code
        uiStore.edit().putStringSet("saved_codes", savedCodes).apply()
        Toast.makeText(context, if (saving) "Saved locally" else "Removed from saved", Toast.LENGTH_SHORT).show()
    }

    fun markStorySeen(owner: String) {
        if (owner !in seenStories) {
            seenStories = (seenStories.toList().takeLast(999) + owner).toSet()
            uiStore.edit().putStringSet("seen_stories", seenStories).apply()
        }
    }

    fun shareUrl(url: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
        }
        runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share via")) }
    }

    fun copyLink(url: String) {
        scope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Instagram link", url)))
            Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
        }
    }

    val openLinkSettings: (() -> Unit)? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        {
            val settings = Intent(
                Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS,
                Uri.parse("package:" + context.packageName),
            )
            runCatching { context.startActivity(settings) }
        }
    } else {
        null
    }
    var directLinkStatus by remember { mutableStateOf(checkDirectInstagramLinkStatus(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context, autoDetectClipboard) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                directLinkStatus = checkDirectInstagramLinkStatus(context)
                if (autoDetectClipboard) {
                    scope.launch {
                        val data = clipboard.getClipEntry()?.clipData
                        val raw = buildString {
                            if (data != null) {
                                for (i in 0 until data.itemCount) {
                                    append(data.getItemAt(i)?.coerceToText(context)?.toString().orEmpty())
                                    append('\n')
                                }
                            }
                        }.trim()
                        val sig = raw.hashCode()
                        if (raw.isNotBlank() && sig != dismissedClipboardHash) {
                            val found = InstagramDiscoveryParser.extractAllFromFreeText(raw)
                            if (!found.isEmpty) {
                                detectedClipboardBanner = found
                            }
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val directLinksEnabled = directLinkStatus == DirectLinkStatus.ENABLED || directLinkStatus == DirectLinkStatus.NOT_REQUIRED

    var pasteError by remember { mutableStateOf(false) }
    var activeTab by rememberSaveable { mutableStateOf(InstaTab.HOME) }
    var feedFilter by rememberSaveable {
        mutableStateOf(if (follows.isEmpty()) FeedFilter.FOR_YOU else FeedFilter.FOLLOWING)
    }
    LaunchedEffect(follows.isEmpty()) {
        if (follows.isEmpty() && feedFilter == FeedFilter.FOLLOWING) feedFilter = FeedFilter.FOR_YOU
    }
    var exploreQuery by rememberSaveable { mutableStateOf("") }
    var generation by remember { mutableIntStateOf(0) }
    var isRefreshing by remember { mutableStateOf(false) }

    var showPeekSheet by remember { mutableStateOf(false) }
    var showActivitySheet by remember { mutableStateOf(false) }
    var showDirectLinksSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var activeServiceSection by rememberSaveable { mutableStateOf<SettingsSection?>(null) }
    var optionsPost by remember { mutableStateOf<Pair<Profile, FeedItem>?>(null) }
    val anyOverlayOpen = showSettingsSheet || activeServiceSection != null || optionsPost != null ||
        showPeekSheet || showActivitySheet || showDirectLinksSheet
    var discoveryLaunch by remember {
        mutableStateOf<Triple<DiscoverySearchEngine, String, String?>?>(null)
    }

    val homeListState = rememberLazyListState()

    fun pasteFromClipboard() {
        scope.launch {
            val data = clipboard.getClipEntry()?.clipData
            val raw = data?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)
            val multi = InstagramDiscoveryParser.extractAllFromFreeText(raw?.toString().orEmpty(), defaultOwner = profile)
            if (multi.media.size > 1) {
                val count = library?.importDiscoveredMedia(multi.media, fallbackOwner = profile) ?: 0
                pasteError = false
                Toast.makeText(context, "Imported $count Reels/posts from clipboard", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val link = ExtractUrlFromTextUseCase()(raw)
            val unwrapped = link?.let { InstagramDiscoveryParser.unwrapInstagramUrl(it) ?: it }
            pasteError = unwrapped == null || com.mustafashakir.peek.ui.navigation.socialDestination(unwrapped) == null
            if (!pasteError && unwrapped != null) {
                if (multi.media.isNotEmpty()) {
                    library?.importDiscoveredMedia(multi.media, fallbackOwner = profile)
                }
                open(unwrapped)
            }
        }
    }

    fun triggerRefresh() {
        isRefreshing = true
        generation++

    }

    val names = when {
        storyOwner != null -> (listOf(storyOwner) + follows.sorted() + PublicFeed.suggestions).distinct()
        profile != null -> listOf(profile)
        else -> (follows.sorted() + PublicFeed.suggestions).distinct()
    }
    val indexedOwnersFlow = remember(library) { library?.observeIndexedOwners() }
    val indexedOwners by (indexedOwnersFlow?.collectAsStateWithLifecycle(initialValue = emptyList())
        ?: remember { mutableStateOf(emptyList()) })
    val activeScans by (library?.activeDesktopScans?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(emptySet()) })

    val cachedOwners = remember(profile, names, indexedOwners) {
        profile?.let { setOf(it.lowercase()) }
            ?: (names + indexedOwners).map { it.lowercase() }.toSet()
    }
    val cachedMarks = remember(profile, savedCodes, likedCodes) {
        if (profile == null) savedCodes + likedCodes else emptySet()
    }
    val indexedFlow = remember(library, cachedOwners, cachedMarks) {
        library?.observeCached(cachedOwners, cachedMarks)
    }
    val indexed by (indexedFlow?.collectAsStateWithLifecycle(initialValue = emptyList())
        ?: remember { mutableStateOf(emptyList()) })
    val profiles = remember(names) { mutableStateMapOf<String, Profile>() }
    val stories = remember(names) { mutableStateMapOf<String, List<Story>>() }
    val failedStories = remember(names, generation) { mutableStateListOf<String>() }

    LaunchedEffect(names, follows, generation) {
        val preference = if (follows.size > 1 && storyOwner == null && profile == null)
            library?.rankingHistory().orEmpty().take(80).groupingBy { it.owner }.eachCount()
        else emptyMap()
        val fetchOrder = if (preference.isEmpty()) names else names.sortedByDescending {
            if (it in follows) preference[it] ?: 0 else -1
        }
        fetchOrder.chunked(3).forEach { group ->
            coroutineScope {
                group.forEach { name ->
                    launch {
                        val user = when {
                            loadProfile != null -> loadProfile(name)
                            library == null -> PublicFeed.profile(name)
                            else -> {
                                val updates = library.sync(name, generation > 0, name == profile || name in follows)
                                    .filterNotNull()
                                this@LaunchedEffect.launch {
                                    updates.collect { profiles[name] = it }
                                }
                                updates.first()
                            }
                        }
                        profiles[name] = user
                        stories.remove(name)
                        if (user.accessible && user.id.matches(Regex("[0-9]+"))) {
                            try {
                                stories[name] = loadStories(user.id)
                            } catch (_: IOException) {
                                failedStories.add(name)
                            } catch (_: org.json.JSONException) {
                                failedStories.add(name)
                            }
                        } else {
                            failedStories.add(name)
                        }
                    }
                }
            }
        }
        isRefreshing = false
    }

    LaunchedEffect(stories.toMap()) {
        val nextExpiry = stories.values.flatten().map { it.expiresAtSeconds }.filter { it > 0 }.minOrNull()
            ?: return@LaunchedEffect
        kotlinx.coroutines.delay((nextExpiry * 1000 - System.currentTimeMillis()).coerceAtLeast(1))
        val now = System.currentTimeMillis() / 1000
        stories.keys.toList().forEach { name ->
            stories[name] = stories[name].orEmpty().filter { it.expiresAtSeconds == 0L || it.expiresAtSeconds > now }
        }
    }

    val accounts = names.mapNotNull { profiles[it] }
    val isLoadingProfiles = accounts.size < names.size
    val liveFeed = (0 until (accounts.maxOfOrNull { it.items.size } ?: 0)).flatMap { i ->
        accounts.mapNotNull { a -> a.items.getOrNull(i)?.let { a to it } }
    }
    val cached = recents.mapNotNull { recent ->
        val content = recent.content ?: return@mapNotNull null
        val meta = content.sourceMetadata as? InstagramMetadata ?: return@mapNotNull null
        if (profile != null && !profile.equals(meta.authorUsername, true)) return@mapNotNull null
        val picture = (content.thumbnail as? MediaLocation.Remote)?.url.orEmpty()
        val post = FeedItem(
            meta.code,
            picture,
            content.title,
            content.kind == LinkKind.Video,
            if (meta.mediaItems.size > 1) "" else meta.videoVariants.firstOrNull()?.url.orEmpty(),
            if (meta.mediaItems.size > 1) meta.mediaItems.mapIndexedNotNull { i, item ->
                item.videoVariants.firstOrNull()?.let { CarouselVideo(i + 1, item.imageUrl, it.url) }
            } else emptyList(),
            postedAtSeconds = meta.takenAtEpochSeconds,
        )
        Profile(meta.authorUsername, meta.authorProfilePictureUrl.orEmpty(), emptyList(), meta.authorId, true) to post
    }
    val cachedCodes = remember(cached) { cached.map { it.second.code }.toSet() }
    val featured = FeaturedReels.entries.filter { profile == null || profile == it.first.name }
    LaunchedEffect(cached, featured) {
        library?.index(cached + featured)
    }
    val known = indexed.filterNot { profiles[it.first.name]?.privateAccount == true }
    val feed = (liveFeed + cached + known + featured)
        .filterNot { profiles[it.first.name]?.privateAccount == true }
        .distinctBy { it.second.code }
        .sortedByDescending { it.first.name in follows }
    val resolvedProfiles = buildMap<String, Profile> {
        (known + cached).forEach { (author, _) ->
            if (author.avatar.isNotBlank()) put(author.name, author)
        }
        profiles.forEach { (key, value) ->
            val fallbackAvatar = get(key)?.avatar.orEmpty()
            put(key, if (value.avatar.isBlank() && fallbackAvatar.isNotBlank()) value.copy(avatar = fallbackAvatar) else value)
        }
    }
    val reels = remember(feed) {
        feed.flatMap { (author, post) -> post.expandReels(author) }
            .distinctBy { it.second.code }
    }
    val savedPosts = remember(feed, savedCodes) { feed.filter { it.second.code in savedCodes } }
    val likedPosts = remember(feed, likedCodes) { feed.filter { it.second.code in likedCodes } }
    val effectiveStories = remember(names, follows, stories.toMap(), feed, storyOwner) {
        FollowedStoryBuilder.buildEffectiveStories(
            names = names,
            follows = follows,
            liveStories = stories.toMap(),
            feed = feed,
            focusOwner = storyOwner,
        )
    }
    val storyList = remember(names, effectiveStories) {
        names.flatMap { name -> effectiveStories[name].orEmpty().map { name to it } }
    }

    // Full-screen Interactive Discovery Browser Overlay (renders directly in Activity window so WebView measures & hardware-accelerates cleanly)
    discoveryLaunch?.let { (engine, seedQuery, ownerHint) ->
        DiscoveryBrowserDialog(
            initialQuery = seedQuery,
            ownerHint = ownerHint,
            initialEngine = engine,
            follows = follows,
            onDismiss = { discoveryLaunch = null },
            onOpenInVista = open,
            onToggleFollow = ::toggleFollow,
        )
        return
    }

    // Full-screen Story Viewer Route
    if (storyOwner != null) {
        val storyOwnerReady = storyOwner in effectiveStories || storyOwner in stories
        val storyOwnerFailed = storyOwner !in effectiveStories && storyOwner in failedStories
        InstagramStoryViewer(
            storyOwner = storyOwner,
            storyId = storyId,
            storyList = storyList,
            profiles = resolvedProfiles,
            storiesLoaded = storyOwnerReady,
            storiesFailed = storyOwnerFailed,
            onBack = back,
            onOpenProfile = { handle -> open("https://www.instagram.com/$handle/") },
            onMarkSeen = ::markStorySeen,
            onShareUrl = ::shareUrl,
            mediaPolicy = mediaPolicy,
            onDownloadStory = { ownerName, story ->
                selectiveDownloader.downloadStory(ownerName, story).savedCount > 0
            },
        )
        return
    }

    // Dedicated Public Profile Route (`AccountKey`) vs Main 5-Tab Shell
    if (profile != null) {
        var profileReelsModal by remember(profile) { mutableStateOf<List<Pair<Profile, FeedItem>>?>(null) }
        val activeAccountReels = profileReelsModal
        BackHandler(enabled = activeAccountReels != null) {
            profileReelsModal = null
        }
        if (activeAccountReels != null) {
            InstagramReelsScreen(
                candidates = activeAccountReels,
                generation = generation,
                loadingFollowed = false,
                isLoading = false,
                follows = follows,
                likedCodes = likedCodes,
                savedCodes = savedCodes,
                onOpenUrl = open,
                onPasteFromClipboard = ::pasteFromClipboard,
                onRefresh = ::triggerRefresh,
                onToggleFollow = ::toggleFollow,
                onToggleLike = ::toggleLike,
                onEnsureLiked = ::ensureLiked,
                onToggleSave = ::toggleSave,
                onShareUrl = ::shareUrl,
                onOpenOptions = { optionsPost = it },
                mediaPolicy = mediaPolicy,
                onDownloadReel = { post, resolvedVideo ->
                    selectiveDownloader.downloadReel(post, resolvedVideo).savedCount > 0
                },
                onOpenDownloadPreferences = { showSettingsSheet = true },
                headerTitleOverride = "@$profile · Reels",
                onBackOverride = { profileReelsModal = null },
                followEpoch = followEpoch,
                overlayOpen = anyOverlayOpen,
            )
        } else {
            InstagramProfileScreen(
                viewedProfileName = profile,
                viewedProfile = resolvedProfiles[profile],
                profilePosts = feed,
                recentPosts = cached,
                savedPosts = savedPosts,
                allAccountNames = (follows.sorted() + PublicFeed.suggestions + indexedOwners).distinct(),
                profiles = resolvedProfiles,
                stories = effectiveStories,
                follows = follows,
                isRefreshing = isRefreshing,
                isLoading = isLoadingProfiles,
                isScanningDesktopWeb = profile.lowercase() in activeScans,
                onBack = back,
                onVideos = { onVideos(profile) },
                onPublicPage = onPublicPage,
                onRefresh = ::triggerRefresh,
                onToggleFollow = ::toggleFollow,
                onOpenUrl = open,
                onOpenStory = { owner ->
                    open("https://www.instagram.com/stories/$owner/")
                },
                onOpenPeekSheet = { showPeekSheet = true },
                onOpenSettingsSheet = { showSettingsSheet = true },
                onPasteFromClipboard = ::pasteFromClipboard,
                onShareUrl = ::shareUrl,
                onOpenLinkSettings = openLinkSettings,
                directLinksEnabled = directLinksEnabled,
                onWatchAccountReels = { accountReels -> profileReelsModal = accountReels },
                onOpenDiscoveryBrowser = { engine ->
                    discoveryLaunch = Triple(engine, profile, profile)
                },
                onCopyLink = ::copyLink,
                onDownloadReelItem = { reelItem ->
                    scope.launch {
                        selectiveDownloader.downloadReel(reelItem)
                    }
                },
            )
        }
    } else {

    // Main 5-Tab Instagram Android App Shell
    // Child routes own their Back behavior. Only expose Android's default exit from Home
    // after an explicit Back at the top (or one that brought the user to the top).
    var exitArmed by remember(activeTab, feedFilter) { mutableStateOf(false) }
    val scrolled by remember { androidx.compose.runtime.derivedStateOf { homeListState.canScrollBackward } }
    LaunchedEffect(exitArmed, scrolled) {
        if (exitArmed) {
            kotlinx.coroutines.delay(3000)
            exitArmed = false
        }
    }
    BackHandler(enabled = activeTab != InstaTab.HOME || scrolled || !exitArmed) {
        if (activeTab != InstaTab.HOME) {
            activeTab = InstaTab.HOME
        } else {
            if (scrolled) scope.launch { homeListState.scrollToItem(0) }
            exitArmed = true
            Toast.makeText(context, "Press Back again to exit Vista", Toast.LENGTH_SHORT).show()
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (activeTab == InstaTab.REELS) androidx.compose.ui.graphics.Color.Black else colors.background),
    ) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (activeTab) {
                InstaTab.HOME -> InstagramHomeFeed(
                    listState = homeListState,
                    feed = feed,
                    names = names,
                    profiles = resolvedProfiles,
                    stories = effectiveStories,
                    failedStories = failedStories.filterNot { it in effectiveStories },
                    follows = follows,
                    likedCodes = likedCodes,
                    savedCodes = savedCodes,
                    seenStories = effectiveStories.filter { (name, items) ->
                        items.isNotEmpty() && items.all { "$name/${it.id}" in seenStories }
                    }.keys,
                    cachedCodes = cachedCodes,
                    feedFilter = feedFilter,
                    isRefreshing = isRefreshing,
                    isLoadingProfiles = isLoadingProfiles,
                    pasteError = pasteError,
                    onSelectFilter = { feedFilter = it },
                    onDismissPasteError = { pasteError = false },
                    onPasteFromClipboard = ::pasteFromClipboard,
                    onOpenPeekSheet = { showPeekSheet = true },
                    onOpenActivitySheet = { showActivitySheet = true },
                    onOpenDirectLinksSheet = { showDirectLinksSheet = true },
                    onRefresh = ::triggerRefresh,
                    onOpenUrl = open,
                    onOpenStory = { owner ->

                        open("https://www.instagram.com/stories/$owner/")
                    },
                    onToggleFollow = ::toggleFollow,
                    onToggleLike = ::toggleLike,
                    onEnsureLiked = ::ensureLiked,
                    onToggleSave = ::toggleSave,
                    onShareUrl = ::shareUrl,
                    onOpenPostOptions = { optionsPost = it },
                    reelsCount = reels.size,
                    mediaPolicy = mediaPolicy,
                    onOpenReelsTab = { activeTab = InstaTab.REELS },
                    onFacebook = { onPublicPage("https://www.facebook.com/") },
                    onOpenSettings = { showSettingsSheet = true },
                )

                InstaTab.EXPLORE -> InstagramExploreScreen(
                    query = exploreQuery,
                    onQueryChange = { exploreQuery = it },
                    names = names,
                    indexedOwners = indexedOwners,
                    profiles = resolvedProfiles,
                    feed = feed,
                    follows = follows,
                    isRefreshing = isRefreshing,
                    isLoading = isLoadingProfiles,
                    onRefresh = ::triggerRefresh,
                    onOpenUrl = open,
                    onToggleFollow = ::toggleFollow,
                    onOpenLinkSettings = openLinkSettings,
                    onOpenDiscoveryBrowser = { engine, q ->
                        discoveryLaunch = Triple(engine, q, null)
                    },
                    onBatchPasteFromClipboard = ::pasteFromClipboard,
                    autoDetectClipboard = autoDetectClipboard,
                    onToggleAutoDetectClipboard = ::setAutoDetectClipboardEnabled,
                )

                InstaTab.REELS -> InstagramReelsScreen(
                    candidates = reels,
                    generation = generation,
                    loadingFollowed = follows.any { profiles[it] == null },
                    isLoading = isLoadingProfiles,
                    follows = follows,
                    likedCodes = likedCodes,
                    savedCodes = savedCodes,
                    onOpenUrl = open,
                    onPasteFromClipboard = ::pasteFromClipboard,
                    onRefresh = ::triggerRefresh,
                    onToggleFollow = ::toggleFollow,
                    onToggleLike = ::toggleLike,
                    onEnsureLiked = ::ensureLiked,
                    onToggleSave = ::toggleSave,
                    onShareUrl = ::shareUrl,
                    onOpenOptions = { optionsPost = it },
                    mediaPolicy = mediaPolicy,
                    onDownloadReel = { post, resolvedVideo ->
                        selectiveDownloader.downloadReel(post, resolvedVideo).savedCount > 0
                    },
                    onOpenDownloadPreferences = { showSettingsSheet = true },
                    followEpoch = followEpoch,
                    overlayOpen = anyOverlayOpen,
                )

                InstaTab.PROFILE, InstaTab.PEEK -> InstagramProfileScreen(
                    viewedProfileName = null,
                    viewedProfile = null,
                    profilePosts = feed,
                    recentPosts = cached,
                    savedPosts = savedPosts,
                    allAccountNames = (names + indexedOwners).distinct(),
                    profiles = resolvedProfiles,
                    stories = effectiveStories,
                    follows = follows,
                    isRefreshing = isRefreshing,
                    isLoading = isLoadingProfiles,
                    onBack = back,
                    onVideos = { onVideos(null) },
                    onPublicPage = onPublicPage,
                    onRefresh = ::triggerRefresh,
                    onToggleFollow = ::toggleFollow,
                    onOpenUrl = open,
                    onOpenStory = { owner ->

                        open("https://www.instagram.com/stories/$owner/")
                    },
                    onOpenPeekSheet = { showPeekSheet = true },
                    onOpenSettingsSheet = { showSettingsSheet = true },
                    onPasteFromClipboard = ::pasteFromClipboard,
                    onShareUrl = ::shareUrl,
                    onOpenLinkSettings = openLinkSettings,
                    directLinksEnabled = directLinksEnabled,
                    onOpenUpdates = { activeServiceSection = SettingsSection.GITHUB },
                )
            }

            // Smart Clipboard Auto-Detected Floating Banner (when opted in)
            detectedClipboardBanner?.let { bannerData ->
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceElevated)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val summaryText = when {
                        bannerData.media.size > 1 -> "Copied ${bannerData.media.size} Instagram Reel/post links"
                        bannerData.media.size == 1 -> "Copied link: ${bannerData.media.first().code}"
                        bannerData.accounts.isNotEmpty() -> "Copied @${bannerData.accounts.first().username}"
                        else -> "Copied Instagram link"
                    }
                    Text(
                        text = summaryText,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.accentBlue)
                            .clickable(role = Role.Button) {
                                scope.launch {
                                    val raw = clipboard.getClipEntry()?.clipData
                                        ?.takeIf { it.itemCount > 0 }
                                        ?.getItemAt(0)
                                        ?.coerceToText(context)
                                        ?.toString()
                                        .orEmpty()
                                    dismissedClipboardHash = raw.trim().hashCode()
                                }
                                detectedClipboardBanner = null
                                if (bannerData.media.isNotEmpty()) {
                                    val imported = library?.importDiscoveredMedia(bannerData.media) ?: 0
                                    if (bannerData.media.size == 1) {
                                        open(bannerData.media.first().canonicalUrl)
                                    } else {
                                        Toast.makeText(context, "Imported $imported links into Vista", Toast.LENGTH_SHORT).show()
                                    }
                                } else if (bannerData.accounts.isNotEmpty()) {
                                    open("https://www.instagram.com/${bannerData.accounts.first().username}/")
                                }
                            }
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = if (bannerData.media.size > 1) "Import All" else "Open",
                            color = colors.onAccentBlue,
                            style = TextStyle(fontFamily = Inter, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surfaceVariant)
                            .clickable(role = Role.Button) {
                                scope.launch {
                                    val raw = clipboard.getClipEntry()?.clipData
                                        ?.takeIf { it.itemCount > 0 }
                                        ?.getItemAt(0)
                                        ?.coerceToText(context)
                                        ?.toString()
                                        .orEmpty()
                                    dismissedClipboardHash = raw.trim().hashCode()
                                }
                                detectedClipboardBanner = null
                            }
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "Dismiss",
                            color = colors.textSecondary,
                            style = TextStyle(fontFamily = Inter, fontSize = 12.sp),
                        )
                    }
                }
            }
        }

        InstagramBottomNavBar(
            activeTab = activeTab,
            onSelectTab = { tapped ->
                if (tapped == InstaTab.HOME && activeTab == InstaTab.HOME) {
                    scope.launch { homeListState.animateScrollToItem(0) }
                } else {
                    activeTab = tapped
                }
            },
            onPeekClick = { showPeekSheet = true },
            darkModeOverride = activeTab == InstaTab.REELS,
            hasSavedBadge = savedCodes.isNotEmpty(),
        )
    }
    }

    if (showPeekSheet) {
        PeekLinkBottomSheet(
            recents = recents,
            suggestions = (names + indexedOwners).distinct(),
            onDismiss = { showPeekSheet = false },
            onPasteFromClipboard = ::pasteFromClipboard,
            onOpenUrl = open,
            onOpenDiscoveryBrowser = { seed ->
                val defaultEngine = if (profile != null && seed.isBlank()) {
                    DiscoverySearchEngine.IG_DESKTOP
                } else {
                    DiscoverySearchEngine.GOOGLE_REELS
                }
                discoveryLaunch = Triple(defaultEngine, seed, profile)
            },
        )
    }

    if (showActivitySheet) {
        ActivityBottomSheet(
            follows = follows,
            likedPosts = likedPosts,
            savedPosts = savedPosts,
            profiles = resolvedProfiles,
            onDismiss = { showActivitySheet = false },
            onOpenUrl = open,
            onToggleFollow = ::toggleFollow,
        )
    }

    if (showDirectLinksSheet) {
        DirectLinksBottomSheet(
            names = names,
            profiles = resolvedProfiles,
            recents = recents,
            onDismiss = { showDirectLinksSheet = false },
            onOpenUrl = open,
            onPasteFromClipboard = ::pasteFromClipboard,
        )
    }

    if (showSettingsSheet) {
        SettingsBottomSheet(
            hasLocalMarks = likedCodes.isNotEmpty() || savedCodes.isNotEmpty(),
            mediaPolicy = mediaPolicy,
            onUpdateMediaPolicy = updateMediaPolicy,
            directLinksEnabled = directLinksEnabled,
            onDismiss = { showSettingsSheet = false },
            onRefreshAll = ::triggerRefresh,
            onClearLocalMarks = {
                likedCodes = emptySet()
                savedCodes = emptySet()
                uiStore.edit().remove("liked_codes").remove("saved_codes").apply()
                Toast.makeText(context, "Cleared local likes & bookmarks", Toast.LENGTH_SHORT).show()
            },
            onOpenLinkSettings = openLinkSettings,
            onOpenService = { section -> activeServiceSection = section },
        )
    }

    activeServiceSection?.let { selected ->
        ServiceSettings(selected) { activeServiceSection = null }
    }

    optionsPost?.let { entry ->
        val (author, post) = entry
        PostOptionsBottomSheet(
            entry = entry,
            isFollowing = author.name in follows,
            isSaved = post.code in savedCodes,
            onDismiss = { optionsPost = null },
            onToggleSave = { toggleSave(post.code) },
            onCopyLink = { copyLink(post.url) },
            onShare = { shareUrl(post.url) },
            onOpenViewer = { open(post.url) },
            onToggleFollow = { toggleFollow(author.name) },
            onOpenProfile = { open("https://www.instagram.com/${author.name}/") },
            onDownload = {
                scope.launch {
                    if (post.reel || post.video.isNotBlank()) {
                        selectiveDownloader.downloadReel(post)
                    } else {
                        selectiveDownloader.downloadDirectMedia(
                            id = "post_${post.code}",
                            url = post.image,
                            isVideo = false,
                            type = DownloadMediaType.POST,
                        )
                    }
                }
            },
        )
    }
}

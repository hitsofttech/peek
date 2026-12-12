package com.mustafashakir.peek.ui.home

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import com.mustafashakir.peek.data.instagram.FeaturedReels
import com.mustafashakir.peek.data.instagram.FeedItem
import com.mustafashakir.peek.data.instagram.Profile
import com.mustafashakir.peek.data.instagram.PublicFeed
import com.mustafashakir.peek.data.instagram.Story
import com.mustafashakir.peek.domain.model.InstagramMetadata
import com.mustafashakir.peek.domain.model.LinkKind
import com.mustafashakir.peek.domain.model.MediaLocation
import com.mustafashakir.peek.domain.model.RecentContent
import com.mustafashakir.peek.domain.usecase.ExtractUrlFromTextUseCase
import com.mustafashakir.peek.ui.instagram.ActivityBottomSheet
import com.mustafashakir.peek.ui.instagram.DirectLinksBottomSheet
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
import com.mustafashakir.peek.ui.theme.LocalInstagramColors
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.IOException

@Composable
internal fun SocialHome(
    recents: List<RecentContent>,
    profile: String?,
    storyOwner: String?,
    storyId: String?,
    open: (String) -> Unit,
    back: () -> Unit,
    loadProfile: suspend (String) -> Profile = PublicFeed::profile,
    loadStories: suspend (String) -> List<Story> = PublicFeed::stories,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val colors = LocalInstagramColors.current

    val followStore = remember { context.getSharedPreferences("local_following", 0) }
    var follows by remember {
        mutableStateOf(followStore.getStringSet("accounts", emptySet()).orEmpty().toSet())
    }
    DisposableEffect(followStore) {
        val observer = android.content.SharedPreferences.OnSharedPreferenceChangeListener { prefs, changed ->
            if (changed == "accounts") follows = prefs.getStringSet(changed, emptySet()).orEmpty().toSet()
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

    fun toggleFollow(account: String) {
        follows = if (account in follows) follows - account else follows + account
        followStore.edit().putStringSet("accounts", follows).apply()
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
            seenStories = seenStories + owner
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

    var pasteError by remember { mutableStateOf(false) }
    var activeTab by rememberSaveable { mutableStateOf(InstaTab.HOME) }
    var feedFilter by rememberSaveable { mutableStateOf(FeedFilter.FOR_YOU) }
    var exploreQuery by rememberSaveable { mutableStateOf("") }
    var generation by remember { mutableIntStateOf(0) }
    var isRefreshing by remember { mutableStateOf(false) }

    var showPeekSheet by remember { mutableStateOf(false) }
    var showActivitySheet by remember { mutableStateOf(false) }
    var showDirectLinksSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var optionsPost by remember { mutableStateOf<Pair<Profile, FeedItem>?>(null) }

    val homeListState = rememberLazyListState()

    fun pasteFromClipboard() {
        scope.launch {
            val data = clipboard.getClipEntry()?.clipData
            val raw = data?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)
            val link = ExtractUrlFromTextUseCase()(raw)
            pasteError = link == null || Uri.parse(link).host !in setOf("instagram.com", "www.instagram.com")
            if (!pasteError && link != null) open(link)
        }
    }

    fun triggerRefresh() {
        isRefreshing = true
        generation++
        scope.launch {
            delay(650)
            isRefreshing = false
        }
    }

    val names = when {
        storyOwner != null -> (listOf(storyOwner) + follows.sorted() + PublicFeed.suggestions).distinct()
        profile != null -> listOf(profile)
        else -> (follows.sorted() + PublicFeed.suggestions).distinct()
    }
    val profiles = remember(names, generation) { mutableStateMapOf<String, Profile>() }
    val stories = remember(names, generation) { mutableStateMapOf<String, List<Story>>() }
    val failedStories = remember(names, generation) { mutableStateListOf<String>() }

    LaunchedEffect(names, generation) {
        names.chunked(3).forEach { group ->
            coroutineScope {
                group.forEach { name ->
                    launch {
                        val user = loadProfile(name)
                        profiles[name] = user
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
            meta.videoVariants.firstOrNull()?.url.orEmpty(),
        )
        Profile(meta.authorUsername, meta.authorProfilePictureUrl.orEmpty(), emptyList(), meta.authorId, true) to post
    }
    val cachedCodes = remember(cached) { cached.map { it.second.code }.toSet() }
    val featured = FeaturedReels.entries.filter { profile == null || profile == it.first.name }
    val feed = (liveFeed + cached + featured)
        .distinctBy { it.second.code }
        .sortedByDescending { it.first.name in follows }
    val resolvedProfiles = buildMap<String, Profile> {
        cached.forEach { (author, _) ->
            if (author.avatar.isNotBlank()) put(author.name, author)
        }
        profiles.forEach { (key, value) ->
            val fallbackAvatar = get(key)?.avatar.orEmpty()
            put(key, if (value.avatar.isBlank() && fallbackAvatar.isNotBlank()) value.copy(avatar = fallbackAvatar) else value)
        }
    }
    val reels = remember(feed) { feed.filter { it.second.reel } }
    val savedPosts = remember(feed, savedCodes) { feed.filter { it.second.code in savedCodes } }
    val likedPosts = remember(feed, likedCodes) { feed.filter { it.second.code in likedCodes } }
    val storyList = names.flatMap { name -> stories[name].orEmpty().map { name to it } }

    // Full-screen Story Viewer Route
    if (storyOwner != null) {
        InstagramStoryViewer(
            storyOwner = storyOwner,
            storyId = storyId,
            storyList = storyList,
            profiles = resolvedProfiles,
            storiesLoaded = storyOwner in stories,
            storiesFailed = storyOwner in failedStories,
            onBack = back,
            onOpenProfile = { handle -> open("https://www.instagram.com/$handle/") },
            onMarkSeen = ::markStorySeen,
            onShareUrl = ::shareUrl,
        )
        return
    }

    // Dedicated Public Profile Route (`AccountKey`)
    if (profile != null) {
        InstagramProfileScreen(
            viewedProfileName = profile,
            viewedProfile = resolvedProfiles[profile],
            profilePosts = feed,
            recentPosts = cached,
            savedPosts = savedPosts,
            allAccountNames = (follows.sorted() + PublicFeed.suggestions).distinct(),
            profiles = resolvedProfiles,
            stories = stories,
            follows = follows,
            isRefreshing = isRefreshing,
            isLoading = isLoadingProfiles,
            onBack = back,
            onRefresh = ::triggerRefresh,
            onToggleFollow = ::toggleFollow,
            onOpenUrl = open,
            onOpenStory = { owner ->
                markStorySeen(owner)
                open("https://www.instagram.com/stories/$owner/")
            },
            onOpenPeekSheet = { showPeekSheet = true },
            onOpenSettingsSheet = { showSettingsSheet = true },
            onPasteFromClipboard = ::pasteFromClipboard,
            onShareUrl = ::shareUrl,
            onOpenLinkSettings = openLinkSettings,
        )
        return
    }

    // Main 5-Tab Instagram Android App Shell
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
                    stories = stories,
                    failedStories = failedStories,
                    follows = follows,
                    likedCodes = likedCodes,
                    savedCodes = savedCodes,
                    seenStories = seenStories,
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
                        markStorySeen(owner)
                        open("https://www.instagram.com/stories/$owner/")
                    },
                    onToggleFollow = ::toggleFollow,
                    onToggleLike = ::toggleLike,
                    onEnsureLiked = ::ensureLiked,
                    onToggleSave = ::toggleSave,
                    onShareUrl = ::shareUrl,
                    onOpenPostOptions = { optionsPost = it },
                )

                InstaTab.EXPLORE -> InstagramExploreScreen(
                    query = exploreQuery,
                    onQueryChange = { exploreQuery = it },
                    names = names,
                    profiles = resolvedProfiles,
                    feed = feed,
                    follows = follows,
                    isRefreshing = isRefreshing,
                    isLoading = isLoadingProfiles,
                    onRefresh = ::triggerRefresh,
                    onOpenUrl = open,
                    onToggleFollow = ::toggleFollow,
                    onOpenLinkSettings = openLinkSettings,
                )

                InstaTab.REELS -> InstagramReelsScreen(
                    reels = reels,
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
                )

                InstaTab.PROFILE, InstaTab.PEEK -> InstagramProfileScreen(
                    viewedProfileName = null,
                    viewedProfile = null,
                    profilePosts = feed,
                    recentPosts = cached,
                    savedPosts = savedPosts,
                    allAccountNames = names,
                    profiles = resolvedProfiles,
                    stories = stories,
                    follows = follows,
                    isRefreshing = isRefreshing,
                    isLoading = isLoadingProfiles,
                    onBack = back,
                    onRefresh = ::triggerRefresh,
                    onToggleFollow = ::toggleFollow,
                    onOpenUrl = open,
                    onOpenStory = { owner ->
                        markStorySeen(owner)
                        open("https://www.instagram.com/stories/$owner/")
                    },
                    onOpenPeekSheet = { showPeekSheet = true },
                    onOpenSettingsSheet = { showSettingsSheet = true },
                    onPasteFromClipboard = ::pasteFromClipboard,
                    onShareUrl = ::shareUrl,
                    onOpenLinkSettings = openLinkSettings,
                )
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

    if (showPeekSheet) {
        PeekLinkBottomSheet(
            recents = recents,
            suggestions = names,
            onDismiss = { showPeekSheet = false },
            onPasteFromClipboard = ::pasteFromClipboard,
            onOpenUrl = open,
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
            onDismiss = { showSettingsSheet = false },
            onRefreshAll = ::triggerRefresh,
            onClearLocalMarks = {
                likedCodes = emptySet()
                savedCodes = emptySet()
                uiStore.edit().remove("liked_codes").remove("saved_codes").apply()
                Toast.makeText(context, "Cleared local likes & bookmarks", Toast.LENGTH_SHORT).show()
            },
            onOpenLinkSettings = openLinkSettings,
        )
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
        )
    }
}

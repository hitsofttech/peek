package com.mustafashakir.peek.ui.instagram

import android.app.Activity
import android.view.LayoutInflater
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Pause
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.rememberCoroutineScope
import com.mustafashakir.peek.data.media.DownloadMediaType
import com.mustafashakir.peek.data.media.MediaDownloadPolicy
import kotlinx.coroutines.launch
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView as Media3PlayerView
import coil3.compose.AsyncImage
import com.mustafashakir.peek.R

import com.mustafashakir.peek.data.instagram.FeedItem

import com.mustafashakir.peek.data.instagram.Profile
import com.mustafashakir.peek.data.instagram.ReelRanking
import com.mustafashakir.peek.data.instagram.FeaturedReels
import com.mustafashakir.peek.PeekApplication
import androidx.compose.runtime.key
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.mustafashakir.peek.ui.theme.Inter

import kotlinx.coroutines.delay

@Composable
internal fun InstagramReelsScreen(
    candidates: List<Pair<Profile, FeedItem>>,
    generation: Int,
    loadingFollowed: Boolean,
    isLoading: Boolean,
    follows: Set<String>,
    likedCodes: Set<String>,
    savedCodes: Set<String>,
    onOpenUrl: (String) -> Unit,
    onPasteFromClipboard: () -> Unit,
    onRefresh: () -> Unit,
    onToggleFollow: (String) -> Unit,
    onToggleLike: (String) -> Unit,
    onEnsureLiked: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onShareUrl: (String) -> Unit,
    onOpenOptions: (Pair<Profile, FeedItem>) -> Unit,
    mediaPolicy: MediaDownloadPolicy = MediaDownloadPolicy(),
    onDownloadReel: (suspend (FeedItem, String) -> Boolean)? = null,
    onOpenDownloadPreferences: (() -> Unit)? = null,
    headerTitleOverride: String? = null,
    onBackOverride: (() -> Unit)? = null,
    followEpoch: Int = 0,
    overlayOpen: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val library = LocalPlaybackLibrary.current ?: (LocalContext.current.applicationContext as? PeekApplication)?.library
    val pagerScope = rememberCoroutineScope()
    var followingOnly by remember { mutableStateOf(false) }
    var history by remember(generation, followEpoch) { mutableStateOf<List<ReelRanking.History>?>(null) }
    LaunchedEffect(generation, followEpoch) { history = library?.rankingHistory().orEmpty() }
    var reels by remember(generation, followingOnly, headerTitleOverride) { mutableStateOf(emptyList<Pair<Profile, FeedItem>>()) }
    val pagerState = key(generation, followingOnly, headerTitleOverride) { rememberPagerState { reels.size } }
    LaunchedEffect(candidates, follows, history, generation, followEpoch, followingOnly, loadingFollowed, likedCodes, savedCodes, headerTitleOverride) {
        val watched = history ?: return@LaunchedEffect
        val ranked = withContext(Dispatchers.Default) {
            if (headerTitleOverride != null) candidates.distinctBy { it.second.code }
            else ReelRanking.rank(candidates, follows, likedCodes, savedCodes, watched, followingOnly)
        }
        if (loadingFollowed && headerTitleOverride == null && ranked.none { it.first.name in follows }) return@LaunchedEffect
        // Late pages can improve upcoming suggestions without moving the current Reel.
        val latest = ranked.associateBy { it.second.code }
        val prefix = reels.take(maxOf(pagerState.currentPage, pagerState.settledPage, pagerState.targetPage) + 1)
            .mapNotNull { latest[it.second.code] }
        val pinned = prefix.mapTo(hashSetOf()) { it.second.code }
        reels = prefix + ranked.filterNot { it.second.code in pinned }
    }
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevStatus = controller?.isAppearanceLightStatusBars
        val prevNav = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            if (prevStatus != null) controller.isAppearanceLightStatusBars = prevStatus
            if (prevNav != null) controller.isAppearanceLightNavigationBars = prevNav
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        if (reels.isEmpty()) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (isLoading || history == null) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(34.dp),
                    )
                    Text(
                        text = "Loading reels…",
                        color = Color.White.copy(alpha = 0.85f),
                        style = TextStyle(fontFamily = Inter, fontSize = 14.sp),
                    )
                } else {
                    IgReelsIcon(selected = false, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(44.dp))
                    Text(
                        text = if (followingOnly) "No followed Reels available." else "No public reels available.",
                        color = Color.White,
                        style = TextStyle(fontFamily = Inter, fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable(role = Role.Button) { if (followingOnly) followingOnly = false else onRefresh() }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = if (followingOnly) "Show all Reels" else "Refresh",
                            color = Color.White,
                            style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
            }
        } else {
            VerticalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                key = { reels[it].second.code },
            ) { index ->
                val entry = reels[index]
                val (author, post) = entry
                val active = pagerState.settledPage == index
                ReelPage(
                    author = author,
                    post = post,
                    active = active,
                    isFollowing = author.name in follows,
                    isLiked = post.code in likedCodes,
                    isSaved = post.code in savedCodes,
                    autoPlayEnabled = mediaPolicy.autoPlayReels,
                    scrolling = pagerState.isScrollInProgress,
                    overlayOpen = overlayOpen,
                    onAdvance = if (reels.size > 1) ({
                        if (pagerState.settledPage == index && !pagerState.isScrollInProgress) {
                            pagerScope.launch {
                                if (index < pagerState.pageCount - 1) pagerState.animateScrollToPage(index + 1)
                                else pagerState.scrollToPage(0)
                            }
                        }
                    }) else null,
                    downloadsAllowed = mediaPolicy.allows(DownloadMediaType.REEL),
                    onOpenPost = { onOpenUrl(post.url) },
                    onOpenProfile = { onOpenUrl("https://www.instagram.com/${author.name}/") },
                    onToggleFollow = { onToggleFollow(author.name) },
                    onToggleLike = { onToggleLike(post.code) },
                    onDoubleTapLike = { onEnsureLiked(post.code) },
                    onToggleSave = { onToggleSave(post.code) },
                    onDownload = onDownloadReel?.let { handler -> { videoUrl -> handler(post, videoUrl) } },
                    onShare = { onShareUrl(post.url) },
                    onMore = { onOpenOptions(entry) },
                )
            }
        }

        // Floating Reels Top Overlay (always visible, including loading and empty Following state)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.52f), Color.Transparent),
                    ),
                )
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onBackOverride != null) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable(role = Role.Button, onClick = onBackOverride)
                            .semantics { contentDescription = "Back" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "←",
                            color = Color.White,
                            style = TextStyle(fontFamily = Inter, fontSize = 18.sp, fontWeight = FontWeight.Bold),
                        )
                    }
                }
                Text(
                    text = headerTitleOverride ?: if (followingOnly) "Following ▾" else "Reels ▾",
                    modifier = if (headerTitleOverride == null) {
                        Modifier.clickable(role = Role.Button) { followingOnly = !followingOnly }
                    } else {
                        Modifier.weight(1f, fill = false)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = Color.White,
                    style = TextStyle(
                        fontFamily = Inter,
                        fontSize = if (headerTitleOverride != null) 17.sp else 22.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                if (reels.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = "${pagerState.currentPage + 1} / ${reels.size}",
                            color = Color.White.copy(alpha = 0.9f),
                            style = TextStyle(fontFamily = Inter, fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (onOpenDownloadPreferences != null) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = onOpenDownloadPreferences)
                            .semantics { contentDescription = "Download preferences" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onPasteFromClipboard)
                        .semantics { contentDescription = "Paste from clipboard" },
                    contentAlignment = Alignment.Center,
                ) {
                    IgPasteLinkIcon(tint = Color.White, modifier = Modifier.size(22.dp))
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onRefresh)
                        .semantics { contentDescription = "Refresh reels" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ReelPage(
    author: Profile,
    post: FeedItem,
    active: Boolean,
    isFollowing: Boolean,
    isLiked: Boolean,
    isSaved: Boolean,
    autoPlayEnabled: Boolean,
    scrolling: Boolean,
    overlayOpen: Boolean = false,
    onAdvance: (() -> Unit)?,
    downloadsAllowed: Boolean,
    onOpenPost: () -> Unit,
    onOpenProfile: () -> Unit,
    onToggleFollow: () -> Unit,
    onToggleLike: () -> Unit,
    onDoubleTapLike: () -> Unit,
    onToggleSave: () -> Unit,
    onDownload: (suspend (String) -> Boolean)?,
    onShare: () -> Unit,
    onMore: () -> Unit,
) {
    val context = LocalContext.current
    val library = LocalPlaybackLibrary.current ?: (context.applicationContext as? PeekApplication)?.library
    val scope = rememberCoroutineScope()
    var comments by remember(post.code) { mutableStateOf(false) }
    if (comments) InstagramCommentsSheet(post.url, darkSurface = true) { comments = false }
    var userStartedPlayback by remember(post.code, active) { mutableStateOf(false) }
    var paused by remember(post.code, active) { mutableStateOf(false) }
    LaunchedEffect(autoPlayEnabled) {
        if (!autoPlayEnabled) {
            userStartedPlayback = false
            paused = false
        }
    }
    var progress by remember(post.code, active) { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val shouldStream = active && (autoPlayEnabled || userStartedPlayback)
    val source = rememberVideoSource(post.url, post.video, shouldStream)
    val videoUrl = source.video
    val foreground by androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val nextClip by androidx.compose.runtime.rememberUpdatedState(onAdvance)
    // A dead permalink must not stall the session indefinitely. Leave time to retry or pause.
    LaunchedEffect(source.failed, foreground, scrolling, paused, comments, overlayOpen, shouldStream) {
        if (source.failed && shouldStream && autoPlayEnabled && !scrolling && !paused && !comments && !overlayOpen &&
            foreground.isAtLeast(Lifecycle.State.RESUMED)) {
            delay(5000)
            nextClip?.invoke()
        }
    }
    val resolved = source.media
    val displayImage = resolved?.imageVersions?.candidates?.firstOrNull()?.url.orEmpty().ifBlank { post.image }
    val displayCaption = resolved?.caption?.text.orEmpty().ifBlank { post.caption }
    val posted = resolved?.takenAt?.takeIf { it > 0 } ?: post.postedAtSeconds
    fun togglePlayback() {
        if (!shouldStream) {
            userStartedPlayback = true
            paused = false
        } else {
            paused = !paused
        }
    }
    var isMuted by remember { mutableStateOf(false) }
    var showMuteIndicator by remember { mutableStateOf(false) }
    var showHeartBurst by remember { mutableStateOf(false) }
    var captionExpanded by remember(post.code) { mutableStateOf(false) }
    var downloading by remember(post.code) { mutableStateOf(false) }
    var downloaded by remember(post.code) { mutableStateOf(false) }

    LaunchedEffect(resolved, post.url) {
        if (resolved != null && videoUrl.isNotBlank()) {
            library?.index(listOf(author to post.copy(
                image = displayImage, caption = displayCaption, reel = true, video = videoUrl, postedAtSeconds = posted,
            )))
        }
    }

    LaunchedEffect(showMuteIndicator) {
        if (showMuteIndicator) {
            delay(850)
            showMuteIndicator = false
        }
    }

    LaunchedEffect(showHeartBurst) {
        if (showHeartBurst) {
            delay(720)
            showHeartBurst = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(post.code, shouldStream, paused) {
                detectTapGestures(
                    onTap = { togglePlayback() },
                    onDoubleTap = {
                        onDoubleTapLike()
                        showHeartBurst = true
                    },
                )
            },
    ) {
        ReelMediaSurface(
            image = displayImage,
            video = videoUrl,
            owner = author.name,
            url = post.url,
            title = displayCaption,
            active = shouldStream,
            paused = paused || comments || scrolling || overlayOpen,
            onFailure = source::onPlaybackError,
            onProgress = { progress = it },
            onEnd = if (autoPlayEnabled) onAdvance else ({ userStartedPlayback = false }),
            muted = isMuted,
            modifier = Modifier.fillMaxSize(),
        )

        if (shouldStream) VideoStatus(source, Modifier.align(Alignment.Center))
        if (active && (!shouldStream || (paused && videoUrl.isNotBlank()))) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.62f))
                    .border(1.5.dp, Color.White.copy(alpha = 0.8f), CircleShape)
                    .clickable(role = Role.Button) { togglePlayback() }
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Play Reel",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp),
                    )
                    Text(
                        text = if (paused) "Resume Reel" else "Tap to stream Reel",
                        color = Color.White,
                        style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }

        // Bottom readability scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f)),
                    ),
                ),
        )

        // Center double-tap heart & mute indicator
        DoubleTapHeartOverlay(
            visible = showHeartBurst,
            modifier = Modifier.align(Alignment.Center),
        )
        AnimatedVisibility(
            visible = showMuteIndicator && !showHeartBurst,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(240)),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.58f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
        }

        // Right-side Instagram Reels Action Rail
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .widthIn(min = 60.dp)
                .padding(end = 8.dp, bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (shouldStream && videoUrl.isNotBlank()) {
                ReelRailAction(label = if (paused) "Resume" else "Pause", onClick = { togglePlayback() }) {
                    Icon(if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, null, tint = Color.White)
                }
            }
            ReelRailAction(label = if (isLiked) "1" else "Like", onClick = onToggleLike) {
                AnimatedLikeIcon(
                    liked = isLiked,
                    tint = Color.White,
                    likedTint = Color(0xFFFF3040),
                    iconSize = 27.dp,
                    onClick = onToggleLike,
                )
            }
            ReelRailAction(label = "Comments", onClick = { comments = true }) {
                IgCommentIcon(tint = Color.White, modifier = Modifier.size(26.dp))
            }
            ReelRailAction(label = "Share", onClick = onShare) {
                IgSharePlaneIcon(tint = Color.White, modifier = Modifier.size(26.dp))
            }
            ReelRailAction(label = if (isSaved) "Saved" else "Save", onClick = onToggleSave) {
                IgBookmarkIcon(saved = isSaved, tint = Color.White, modifier = Modifier.size(25.dp))
            }
            if (onDownload != null) {
                ReelRailAction(
                    label = when {
                        downloading -> "Saving"
                        downloaded -> "Saved"
                        !downloadsAllowed -> "Off"
                        else -> "Download"
                    },
                    onClick = {
                        if (!downloading) {
                            downloading = true
                            scope.launch {
                                try {
                                    if (onDownload(videoUrl)) downloaded = true
                                } finally {
                                    downloading = false
                                }
                            }
                        }
                    },
                ) {
                    if (downloading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp),
                        )
                    } else {
                        Icon(
                            imageVector = if (downloaded) Icons.Rounded.Check else Icons.Rounded.Download,
                            contentDescription = "Download selected Reel",
                            tint = when {
                                downloaded -> Color(0xFF4ADE80)
                                !downloadsAllowed -> Color.White.copy(alpha = 0.45f)
                                else -> Color.White
                            },
                            modifier = Modifier.size(25.dp),
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onMore)
                    .semantics { contentDescription = "Reel options" },
                contentAlignment = Alignment.Center,
            ) {
                IgMoreVertIcon(tint = Color.White, modifier = Modifier.size(20.dp))
            }
            SpinningAudioArt(
                avatarUrl = author.avatar.ifBlank { post.image },
                name = author.name,
                spinning = shouldStream && !paused && !comments && !scrolling && !overlayOpen && videoUrl.isNotBlank(),
                onClick = onOpenPost,
            )
        }

        // Bottom-left Creator Info, Caption & Audio Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 14.dp, end = 78.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                StoryAvatar(
                    name = author.name,
                    avatarUrl = author.avatar,
                    size = 34.dp,
                    ringStyle = AvatarRingStyle.SUBTLE,
                    ringBackgroundColor = Color.Black,
                    onClick = onOpenProfile,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOpenProfile,
                    ),
                ) {
                    Text(
                        text = author.name,
                        color = Color.White,
                        style = TextStyle(fontFamily = Inter, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    )
                    if (author.name in VerifiedPublicAccounts) {
                        IgVerifiedBadge(modifier = Modifier.size(13.dp))
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                        .background(if (isFollowing) Color.White.copy(alpha = 0.16f) else Color.Transparent)
                        .clickable(role = Role.Button, onClick = onToggleFollow)
                        .padding(horizontal = 11.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = if (isFollowing) "Following" else "Follow",
                        color = Color.White,
                        style = TextStyle(fontFamily = Inter, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                    )
                }
            }

            if (!isFollowing || FeaturedReels.supports(post.url)) {
                Text(if (FeaturedReels.supports(post.url)) "Featured · Wikimedia Commons" else "Suggested for you",
                    color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(postedTime(posted), color = Color.White, fontSize = 12.sp, maxLines = 1)
            if (displayCaption.isNotBlank()) {
                val shownCaption = if (captionExpanded) displayCaption else displayCaption.replace(Regex("\\s*\\n+\\s*"), " ").trim()
                Text(
                    text = shownCaption,
                    color = Color.White.copy(alpha = 0.94f),
                    maxLines = if (captionExpanded) 6 else 2,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, lineHeight = 18.sp),
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { captionExpanded = !captionExpanded },
                    ),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.3f), CircleShape)
                        .clickable(role = Role.Button, onClick = onOpenPost)
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = "@${author.name} · Open reel",
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFamily = Inter, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.4f))
                    .clickable(role = Role.Button) { isMuted = !isMuted; showMuteIndicator = true }
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = if (isMuted) "Unmute" else "Mute",
                    color = Color.White.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp),
                )
            }
        }
        if (shouldStream) Box(
            Modifier.align(Alignment.BottomStart).fillMaxWidth(progress).height(2.dp).background(Color.White)
        )
    }
}

@Composable
private fun ReelRailAction(
    label: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            role = Role.Button,
            onClick = onClick,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        icon()
        Text(
            text = label,
            color = Color.White,
            style = TextStyle(fontFamily = Inter, fontSize = 11.sp, fontWeight = FontWeight.Medium),
        )
    }
}

@Composable
private fun SpinningAudioArt(
    avatarUrl: String,
    name: String,
    spinning: Boolean,
    onClick: () -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "audioSpin")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "audioRotation",
    )
    Box(
        modifier = Modifier
            .size(30.dp)
            .graphicsLayer { rotationZ = if (spinning) rotation else 0f }
            .clip(RoundedCornerShape(7.dp))
            .border(1.5.dp, Color.White, RoundedCornerShape(7.dp))
            .background(Color(0xFF262626))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (avatarUrl.isNotBlank()) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = "Audio by $name",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@Composable
internal fun ReelMediaSurface(
    owner: String,
    url: String,
    title: String,
    onEnd: (() -> Unit)? = null,
    onProgress: ((Float) -> Unit)? = null,
    image: String,
    video: String,
    active: Boolean,
    muted: Boolean,
    modifier: Modifier = Modifier,
    paused: Boolean = false,
    onFailure: (() -> Unit)? = null,
    onFirstFrame: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    var failed by remember(video, active) { mutableStateOf(false) }
    var renderedFirstFrame by remember(video, active) { mutableStateOf(false) }
    var buffering by remember(video, active) { mutableStateOf(true) }

    val exoPlayer = remember(video, active) {
        if (video.isNotBlank() && active) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(video))
                repeatMode = if (onEnd == null) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                playWhenReady = false
                volume = if (muted) 0f else 1f
            }
        } else {
            null
        }
    }

    val endCallback by androidx.compose.runtime.rememberUpdatedState(onEnd)
    val progressCallback by androidx.compose.runtime.rememberUpdatedState(onProgress)
    val failureCallback by androidx.compose.runtime.rememberUpdatedState(onFailure)
    val frameCallback by androidx.compose.runtime.rememberUpdatedState(onFirstFrame)
    LaunchedEffect(exoPlayer, paused, resumed, onEnd == null) {
        exoPlayer?.repeatMode = if (onEnd == null) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        exoPlayer?.playWhenReady = resumed && !paused
    }
    LaunchedEffect(exoPlayer, resumed, paused, onProgress != null) {
        if (exoPlayer != null && onProgress != null && resumed && !paused) {
            while (true) {
                if (exoPlayer.duration > 0) progressCallback?.invoke((exoPlayer.currentPosition.toFloat() / exoPlayer.duration).coerceIn(0f, 1f))
                delay(125)
            }
        }
    }
    TrackPlayback(exoPlayer, owner, url, title, image)
    DisposableEffect(exoPlayer) {
        val listener = exoPlayer?.let { player ->
            object : Player.Listener {
                override fun onRenderedFirstFrame() {
                    renderedFirstFrame = true
                    frameCallback?.invoke()
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    buffering = playbackState == Player.STATE_BUFFERING
                    if (playbackState == Player.STATE_ENDED) endCallback?.invoke()
                }
                override fun onPlayerError(error: PlaybackException) {
                    failed = true
                    failureCallback?.invoke()
                }
            }.also {
                player.addListener(it)
                player.prepare()
            }
        }
        onDispose {
            if (listener != null) exoPlayer.removeListener(listener)
            exoPlayer?.release()
        }
    }

    LaunchedEffect(exoPlayer, muted) {
        exoPlayer?.volume = if (muted) 0f else 1f
    }

    val videoAlpha by animateFloatAsState(
        targetValue = if (renderedFirstFrame && !failed) 1f else 0f,
        animationSpec = tween(220),
        label = "reelVideoAlpha",
    )

    Box(modifier = modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        if (image.isNotBlank()) {
            AsyncImage(
                model = image,
                contentDescription = "Media preview",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
        if (exoPlayer != null && !failed) {
            AndroidView(
                factory = { ctx ->
                    (LayoutInflater.from(ctx).inflate(R.layout.reel_texture_player_view, null, false) as Media3PlayerView).apply {
                        player = exoPlayer
                    }
                },
                update = { view ->
                    view.player = exoPlayer
                },
                onRelease = { view ->
                    view.player = null
                },
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(videoAlpha),
            )
            if (buffering && !paused) CircularProgressIndicator(
                modifier = Modifier.size(34.dp), color = Color.White, strokeWidth = 2.dp,
            )
        } else if (failed && onFailure == null) {
            Text(
                text = "Video unavailable",
                color = Color.White.copy(alpha = 0.78f),
                style = TextStyle(fontFamily = Inter, fontSize = 14.sp),
            )
        }
    }
}

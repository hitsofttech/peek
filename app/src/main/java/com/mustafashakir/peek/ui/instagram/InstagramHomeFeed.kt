package com.mustafashakir.peek.ui.instagram

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import com.mustafashakir.peek.data.media.MediaDownloadPolicy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.mustafashakir.peek.data.instagram.FeaturedReels
import com.mustafashakir.peek.data.instagram.FeedItem
import com.mustafashakir.peek.data.instagram.Profile
import com.mustafashakir.peek.data.instagram.PublishedFeed
import com.mustafashakir.peek.data.instagram.Story
import com.mustafashakir.peek.ui.theme.Inter
import com.mustafashakir.peek.ui.theme.LocalInstagramColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InstagramHomeFeed(
    listState: LazyListState,
    feed: List<Pair<Profile, FeedItem>>,
    names: List<String>,
    profiles: Map<String, Profile>,
    stories: Map<String, List<Story>>,
    failedStories: List<String>,
    follows: Set<String>,
    likedCodes: Set<String>,
    savedCodes: Set<String>,
    seenStories: Set<String>,
    cachedCodes: Set<String>,
    feedFilter: FeedFilter,
    isRefreshing: Boolean,
    isLoadingProfiles: Boolean,
    pasteError: Boolean,
    onSelectFilter: (FeedFilter) -> Unit,
    onDismissPasteError: () -> Unit,
    onPasteFromClipboard: () -> Unit,
    onOpenPeekSheet: () -> Unit,
    onOpenActivitySheet: () -> Unit,
    onOpenDirectLinksSheet: () -> Unit,
    onRefresh: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenStory: (String) -> Unit,
    onToggleFollow: (String) -> Unit,
    onToggleLike: (String) -> Unit,
    onEnsureLiked: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onShareUrl: (String) -> Unit,
    onOpenPostOptions: (Pair<Profile, FeedItem>) -> Unit,
    reelsCount: Int = 0,
    mediaPolicy: MediaDownloadPolicy = MediaDownloadPolicy(),
    onOpenReelsTab: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    onFacebook: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalInstagramColors.current
    val featuredCodes = remember { FeaturedReels.entries.map { it.second.code }.toSet() }
    val filteredFeed = remember(feed, feedFilter, follows, savedCodes) {
        when (feedFilter) {
            FeedFilter.FOR_YOU -> feed
            FeedFilter.FOLLOWING -> feed.filter { it.first.name in follows }
            FeedFilter.SAVED -> feed.filter { it.second.code in savedCodes }
        }
    }
    val hasActivityDot = likedCodes.isNotEmpty() || savedCodes.isNotEmpty() || follows.isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        HomeTopAppBar(
            onFacebook = onFacebook,
            selectedFilter = feedFilter,
            hasActivityDot = hasActivityDot,
            onSelectFilter = onSelectFilter,
            onPasteFromClipboard = onPasteFromClipboard,
            onOpenActivity = onOpenActivitySheet,
            onOpenDirectLinks = onOpenDirectLinksSheet,
        )

        AnimatedVisibility(visible = pasteError) {
            PasteErrorBanner(onDismiss = onDismissPasteError)
        }

        AnimatedVisibility(visible = feedFilter != FeedFilter.FOR_YOU) {
            ActiveFilterStrip(
                filter = feedFilter,
                onClear = { onSelectFilter(FeedFilter.FOR_YOU) },
            )
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 12.dp),
            ) {
                item(key = "stories_tray") {
                    StoriesTraySection(
                        names = names,
                        profiles = profiles,
                        stories = stories,
                        failedStories = failedStories,
                        seenStories = seenStories,
                        onQuickPeekClick = onOpenPeekSheet,
                        onOpenStory = onOpenStory,
                        onOpenProfile = { name -> onOpenUrl("https://www.instagram.com/$name/") },
                    )
                }

                if (onOpenReelsTab != null) {
                    val liveStoryCount = stories.values.sumOf { it.size }
                    item(key = "stories_reels_bar") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.background)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.surfaceVariant)
                                    .clickable(role = Role.Button, onClick = onOpenReelsTab)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                IgReelsIcon(selected = false, tint = colors.textPrimary, modifier = Modifier.size(14.dp))
                                Text(
                                    text = if (reelsCount > 0) "Reels ($reelsCount)" else "Watch Reels",
                                    color = colors.textPrimary,
                                    style = TextStyle(fontFamily = Inter, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                )
                            }
                            val firstLiveOwner = names.firstOrNull { stories[it].orEmpty().isNotEmpty() }
                            if (firstLiveOwner != null) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.accentBlueContainer)
                                        .clickable(role = Role.Button) { onOpenStory(firstLiveOwner) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Text(
                                        text = "Stories ($liveStoryCount)",
                                        color = colors.accentBlue,
                                        style = TextStyle(fontFamily = Inter, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                    )
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            if (onOpenSettings != null) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.surfaceVariant)
                                        .clickable(role = Role.Button, onClick = onOpenSettings)
                                        .padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = "Download preferences",
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = mediaPolicy.scope.label.replace("Selected ", ""),
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = TextStyle(fontFamily = Inter, fontSize = 11.sp, fontWeight = FontWeight.Medium),
                                    )
                                }
                            }
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                    }
                }

                val restricted = follows.filter { profiles[it]?.message != null }
                val blockedStories = follows.filter { it in failedStories && it !in restricted }
                if (feedFilter != FeedFilter.SAVED && (restricted.isNotEmpty() || blockedStories.isNotEmpty())) {
                    item(key = "follow_status") {
                        val name = restricted.firstOrNull() ?: blockedStories.first()
                        val message = profiles[name]?.message ?: "Stories unavailable without login."
                        Text("@$name · $message", color = colors.textSecondary,
                            style = TextStyle(fontFamily = Inter, fontSize = 13.sp),
                            modifier = Modifier.fillMaxWidth().clickable {
                                onOpenUrl("https://www.instagram.com/$name/")
                            }.padding(horizontal = 16.dp, vertical = 10.dp))
                    }
                }
                if (filteredFeed.isEmpty()) {
                    if (isLoadingProfiles && feedFilter != FeedFilter.SAVED) {
                        items(2, key = { "skeleton_$it" }) { FeedPostSkeleton() }
                    } else {
                        item(key = "empty_feed") {
                            EmptyFeedCard(
                                filter = feedFilter,
                                hasFollows = follows.isNotEmpty(),
                                onRefresh = onRefresh,
                                onOpenPeek = onOpenPeekSheet,
                                onResetFilter = { onSelectFilter(FeedFilter.FOR_YOU) },
                            )
                        }
                    }
                } else {
                    items(
                        items = filteredFeed,
                        key = { "${it.first.name}_${it.second.code}" },
                    ) { entry ->
                        val (author, post) = entry
                        InstagramFeedPostCard(
                            author = author,
                            post = post,
                            hasLiveStory = stories[author.name].orEmpty().isNotEmpty(),
                            isSeenStory = author.name in seenStories,
                            isFollowing = author.name in follows,
                            isLiked = post.code in likedCodes,
                            isSaved = post.code in savedCodes,
                            isFeatured = post.code in featuredCodes,
                            isCached = post.code in cachedCodes,
                            onAuthorClick = { onOpenUrl("https://www.instagram.com/${author.name}/") },
                            onStoryClick = { onOpenStory(author.name) },
                            onFollowClick = { onToggleFollow(author.name) },
                            onOpenPost = { onOpenUrl(post.url) },
                            onToggleLike = { onToggleLike(post.code) },
                            onDoubleTapLike = { onEnsureLiked(post.code) },
                            onShare = { onShareUrl(post.url) },
                            onToggleSave = { onToggleSave(post.code) },
                            onMoreClick = { onOpenPostOptions(entry) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeTopAppBar(
    onFacebook: () -> Unit,
    selectedFilter: FeedFilter,
    hasActivityDot: Boolean,
    onSelectFilter: (FeedFilter) -> Unit,
    onPasteFromClipboard: () -> Unit,
    onOpenActivity: () -> Unit,
    onOpenDirectLinks: () -> Unit,
) {
    val colors = LocalInstagramColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background)
            .statusBarsPadding()
            .height(52.dp)
            .padding(start = 14.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InstagramWordmarkDropdown(
            selectedFilter = selectedFilter,
            onSelectFilter = onSelectFilter,
        )
        Box(
            modifier = Modifier.size(40.dp).clip(CircleShape)
                .clickable(role = Role.Button, onClick = onFacebook)
                .semantics { contentDescription = "Switch to Facebook" },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(25.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Color(0xff0866ff)),
                contentAlignment = Alignment.BottomCenter) {
                Text("f", fontSize = 23.sp, lineHeight = 23.sp, color = androidx.compose.ui.graphics.Color.White,
                    fontWeight = FontWeight.ExtraBold)
            }
        }
        Spacer(Modifier.weight(1f))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onPasteFromClipboard)
                    .semantics { contentDescription = "Paste from clipboard" },
                contentAlignment = Alignment.Center,
            ) {
                IgPasteLinkIcon(tint = colors.textPrimary, modifier = Modifier.size(23.dp))
            }
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onOpenActivity)
                    .semantics { contentDescription = "Notifications" },
                contentAlignment = Alignment.Center,
            ) {
                IgHeartIcon(liked = false, tint = colors.textPrimary, modifier = Modifier.size(24.dp))
                if (hasActivityDot) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 8.dp, end = 7.dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(colors.likeRed),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onOpenDirectLinks)
                    .semantics { contentDescription = "Direct links and notes" },
                contentAlignment = Alignment.Center,
            ) {
                IgSharePlaneIcon(tint = colors.textPrimary, modifier = Modifier.size(23.dp))
            }
        }
    }
}

@Composable
private fun PasteErrorBanner(onDismiss: () -> Unit) {
    val colors = LocalInstagramColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "Copy a valid web link, then try again",
            color = colors.textPrimary,
            style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.Medium),
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Dismiss",
                tint = colors.textSecondary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun ActiveFilterStrip(
    filter: FeedFilter,
    onClear: () -> Unit,
) {
    val colors = LocalInstagramColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceElevated)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "Showing ${filter.label.lowercase()} posts",
            color = colors.textSecondary,
            style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
        )
        Text(
            text = "Show all",
            color = colors.accentBlue,
            style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(role = Role.Button, onClick = onClear)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun StoriesTraySection(
    names: List<String>,
    profiles: Map<String, Profile>,
    stories: Map<String, List<Story>>,
    failedStories: List<String>,
    seenStories: Set<String>,
    onQuickPeekClick: () -> Unit,
    onOpenStory: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
) {
    val colors = LocalInstagramColors.current
    val liveStoryOwners = names.filter { stories[it].orEmpty().isNotEmpty() }
    val shortcutAccounts = names.filter { stories[it].orEmpty().isEmpty() }
    val stillCheckingStories = stories.size + failedStories.size < names.size

    Column(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "quick_peek_circle") {
                Column(
                    modifier = Modifier
                        .width(74.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = onQuickPeekClick,
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    StoryAvatar(
                        name = "Vista",
                        avatarUrl = null,
                        size = 72.dp,
                        ringStyle = AvatarRingStyle.QUICK_PEEK_ADD,
                    )
                    Text(
                        text = "Quick peek",
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp),
                    )
                }
            }

            items(liveStoryOwners, key = { "live_$it" }) { name ->
                val ring = if (name in seenStories) AvatarRingStyle.SEEN_STORY else AvatarRingStyle.LIVE_STORY
                Column(
                    modifier = Modifier
                        .width(74.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = { onOpenStory(name) },
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    StoryAvatar(
                        name = name,
                        avatarUrl = profiles[name]?.avatar,
                        size = 72.dp,
                        ringStyle = ring,
                    )
                    Text(
                        text = name,
                        color = if (name in seenStories) colors.textSecondary else colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp),
                    )
                }
            }

            if (stillCheckingStories && liveStoryOwners.isEmpty()) {
                items(3, key = { "story_skel_$it" }) { StoryTraySkeletonItem() }
            }

            items(shortcutAccounts, key = { "account_$it" }) { name ->
                Column(
                    modifier = Modifier
                        .width(74.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = { onOpenProfile(name) },
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    StoryAvatar(
                        name = name,
                        avatarUrl = profiles[name]?.avatar,
                        size = 72.dp,
                        ringStyle = AvatarRingStyle.SUBTLE,
                    )
                    Text(
                        text = name,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp),
                    )
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
    }
}

@Composable
private fun InstagramFeedPostCard(
    author: Profile,
    post: FeedItem,
    hasLiveStory: Boolean,
    isSeenStory: Boolean,
    isFollowing: Boolean,
    isLiked: Boolean,
    isSaved: Boolean,
    isFeatured: Boolean,
    isCached: Boolean,
    onAuthorClick: () -> Unit,
    onStoryClick: () -> Unit,
    onFollowClick: () -> Unit,
    onOpenPost: () -> Unit,
    onToggleLike: () -> Unit,
    onDoubleTapLike: () -> Unit,
    onShare: () -> Unit,
    onToggleSave: () -> Unit,
    onMoreClick: () -> Unit,
) {
    val colors = LocalInstagramColors.current
    var showHeartBurst by remember { mutableStateOf(false) }
    var captionExpanded by remember(post.code) { mutableStateOf(false) }
    var showComments by remember(post.url) { mutableStateOf(false) }
    if (showComments) {
        InstagramCommentsSheet(post.url) { showComments = false }
    }

    LaunchedEffect(showHeartBurst) {
        if (showHeartBurst) {
            delay(720)
            showHeartBurst = false
        }
    }

    val subtitle = when {
        author.name == PublishedFeed.account -> "Publisher feed"
        isFeatured -> "Featured reel · Wikimedia"
        isCached -> "Recently peeked"
        isFollowing -> "Following"
        else -> "Suggested for you"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background)
            .padding(bottom = 14.dp),
    ) {
        // Post Header (Exact Android Instagram 52dp header)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(start = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StoryAvatar(
                name = author.name,
                avatarUrl = author.avatar,
                size = 36.dp,
                ringStyle = when {
                    hasLiveStory && !isSeenStory -> AvatarRingStyle.LIVE_STORY
                    hasLiveStory -> AvatarRingStyle.SEEN_STORY
                    else -> AvatarRingStyle.SUBTLE
                },
                onClick = if (hasLiveStory) onStoryClick else onAuthorClick,
            )
            Spacer(Modifier.width(10.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onAuthorClick,
                    ),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = author.name,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(
                            fontFamily = Inter,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    if (author.name in VerifiedPublicAccounts) {
                        IgVerifiedBadge(modifier = Modifier.size(13.dp), badgeColor = colors.verifiedBlue)
                    }
                }
                Text(
                    text = if (post.postedAtSeconds > 0) {
                        val stamp = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT)
                            .format(java.util.Date(post.postedAtSeconds * 1000))
                        "$stamp · $subtitle"
                    } else subtitle,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp),
                )
            }
            if (!isFollowing) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surfaceVariant)
                        .clickable(role = Role.Button, onClick = onFollowClick)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Follow",
                        color = colors.textPrimary,
                        style = TextStyle(
                            fontFamily = Inter,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                }
                Spacer(Modifier.width(4.dp))
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onMoreClick)
                    .semantics { contentDescription = "More options for ${author.name}" },
                contentAlignment = Alignment.Center,
            ) {
                IgMoreVertIcon(tint = colors.textPrimary, modifier = Modifier.size(19.dp))
            }
        }

        // Edge-to-edge Media Container with Double-Tap-to-Like
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(if (post.reel) 0.84f else 1f)
                .background(colors.shimmerBase)
                .pointerInput(post.code) {
                    detectTapGestures(
                        onTap = { onOpenPost() },
                        onDoubleTap = {
                            onDoubleTapLike()
                            showHeartBurst = true
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            ShimmerBox(Modifier.fillMaxSize())
            AsyncImage(
                model = post.image,
                contentDescription = post.caption.ifBlank { "Open post from ${author.name}" },
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            if (post.reel) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.56f))
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IgReelsIcon(
                            selected = false,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Reel",
                            color = Color.White,
                            style = TextStyle(fontFamily = Inter, fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.62f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            DoubleTapHeartOverlay(visible = showHeartBurst)
        }

        // Authentic Instagram Action Row (Heart, Comment, Share ... Bookmark)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedLikeIcon(
                liked = isLiked,
                tint = colors.textPrimary,
                likedTint = colors.likeRed,
                onClick = onToggleLike,
            )
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = { showComments = true },
                    )
                    .semantics { contentDescription = "Comments" },
                contentAlignment = Alignment.Center,
            ) {
                IgCommentIcon(tint = colors.textPrimary, modifier = Modifier.size(23.dp))
            }
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = onShare,
                    )
                    .semantics { contentDescription = "Share post" },
                contentAlignment = Alignment.Center,
            ) {
                IgSharePlaneIcon(tint = colors.textPrimary, modifier = Modifier.size(23.dp))
            }
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = onToggleSave,
                    )
                    .semantics { contentDescription = if (isSaved) "Remove bookmark" else "Save post" },
                contentAlignment = Alignment.Center,
            ) {
                IgBookmarkIcon(
                    saved = isSaved,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(23.dp),
                )
            }
        }

        // Engagement & Inline Caption Section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (isLiked || isSaved) {
                val statusText = when {
                    isLiked && isSaved -> "Liked by you · Saved locally"
                    isLiked -> "Liked by you"
                    else -> "Saved to local bookmarks"
                }
                Text(
                    text = statusText,
                    color = colors.textPrimary,
                    style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                )
            }
            if (post.caption.isNotBlank()) {
                val displayCaption = if (captionExpanded) {
                    post.caption
                } else {
                    post.caption.replace(Regex("\\s*\\n+\\s*"), " ").trim()
                }
                val captionText = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = colors.textPrimary)) {
                        append(author.name)
                    }
                    append("  ")
                    withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = colors.textPrimary)) {
                        append(displayCaption)
                    }
                }
                Text(
                    text = captionText,
                    maxLines = if (captionExpanded) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, lineHeight = 18.5.sp),
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { captionExpanded = !captionExpanded },
                    ),
                )
                if (!captionExpanded && (displayCaption.length > 86 || post.caption.contains('\n'))) {
                    Text(
                        text = "more",
                        color = colors.textSecondary,
                        style = TextStyle(fontFamily = Inter, fontSize = 13.sp),
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { captionExpanded = true },
                        ),
                    )
                }
            }
            Text(
                text = if (post.reel) "Open reel viewer & download" else "View full post & comments",
                color = colors.textSecondary,
                style = TextStyle(fontFamily = Inter, fontSize = 13.sp),
                modifier = Modifier
                    .padding(top = 1.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOpenPost,
                    ),
            )
        }
    }
}

@Composable
private fun EmptyFeedCard(
    hasFollows: Boolean,
    filter: FeedFilter,
    onRefresh: () -> Unit,
    onOpenPeek: () -> Unit,
    onResetFilter: () -> Unit,
) {
    val colors = LocalInstagramColors.current
    val (title, subtitle) = when (filter) {
        FeedFilter.FOLLOWING -> if (hasFollows) "No followed posts available" to "Pull down to retry, or switch to For you for recommended posts."
            else "No posts from followed accounts yet" to "Follow public accounts from Explore or your feed to see their posts here."
        FeedFilter.SAVED -> "No saved posts yet" to "Tap the bookmark icon on any post or reel to save it locally."
        FeedFilter.FOR_YOU -> "No public posts available right now" to "Pull to refresh, explore another account, or paste any Instagram link."
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .border(1.5.dp, colors.divider, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(28.dp),
            )
        }
        Text(
            text = title,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
            style = TextStyle(fontFamily = Inter, fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
        )
        Text(
            text = subtitle,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
            style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, lineHeight = 19.sp),
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (filter != FeedFilter.FOR_YOU) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.accentBlue)
                        .clickable(role = Role.Button, onClick = onResetFilter)
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = "Show For You",
                        color = colors.onAccentBlue,
                        style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.accentBlue)
                        .clickable(role = Role.Button, onClick = onRefresh)
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = "Refresh",
                        color = colors.onAccentBlue,
                        style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surfaceVariant)
                        .clickable(role = Role.Button, onClick = onOpenPeek)
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = "Paste link",
                        color = colors.textPrimary,
                        style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}

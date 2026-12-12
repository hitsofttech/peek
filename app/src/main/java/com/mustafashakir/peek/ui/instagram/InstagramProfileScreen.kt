package com.mustafashakir.peek.ui.instagram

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.mustafashakir.peek.data.instagram.FeedItem
import com.mustafashakir.peek.data.instagram.Profile
import com.mustafashakir.peek.data.instagram.PublishedFeed
import com.mustafashakir.peek.data.instagram.Story
import com.mustafashakir.peek.ui.theme.Inter
import com.mustafashakir.peek.ui.theme.LocalInstagramColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InstagramProfileScreen(
    viewedProfileName: String?,
    viewedProfile: Profile?,
    profilePosts: List<Pair<Profile, FeedItem>>,
    recentPosts: List<Pair<Profile, FeedItem>>,
    savedPosts: List<Pair<Profile, FeedItem>>,
    allAccountNames: List<String>,
    profiles: Map<String, Profile>,
    stories: Map<String, List<Story>>,
    follows: Set<String>,
    isRefreshing: Boolean,
    isLoading: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onToggleFollow: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenStory: (String) -> Unit,
    onOpenPeekSheet: () -> Unit,
    onOpenSettingsSheet: () -> Unit,
    onPasteFromClipboard: () -> Unit,
    onShareUrl: (String) -> Unit,
    onOpenLinkSettings: (() -> Unit)?,
    directLinksEnabled: Boolean = false,
    onVideos: () -> Unit = {},
    onPublicPage: (String) -> Unit = {},
    onWatchAccountReels: ((List<Pair<Profile, FeedItem>>) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = LocalInstagramColors.current
    var selectedTab by rememberSaveable(viewedProfileName) { mutableIntStateOf(0) }
    val reelsOnly = remember(profilePosts) {
        profilePosts.flatMap { (author, post) -> post.expandReels(author) }
            .distinctBy { it.second.code }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        if (viewedProfileName != null) {
            PublicProfileTopBar(
                username = viewedProfileName,
                onBack = onBack,
                onRefresh = onRefresh,
                onShare = { onShareUrl("https://www.instagram.com/$viewedProfileName/") },
            )
        } else {
            LocalProfileTopBar(
                onOpenPeekSheet = onOpenPeekSheet,
                onOpenSettingsSheet = onOpenSettingsSheet,
            )
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                if (viewedProfileName != null) {
                    val username = viewedProfileName
                    val hasLiveStory = stories[username].orEmpty().isNotEmpty()
                    val isFollowing = username.lowercase() in follows

                    item(key = "public_header") {
                        ProfileHeaderSection(
                            name = username,
                            avatarUrl = viewedProfile?.avatar,
                            hasLiveStory = hasLiveStory,
                            stat1 = (if (profilePosts.isEmpty() && viewedProfile?.accessible != true) "—" else profilePosts.size.toString()) to "Posts",
                            stat2 = (if (reelsOnly.isEmpty() && viewedProfile?.accessible != true) "—" else reelsOnly.size.toString()) to "Reels",
                            stat3 = (if (isFollowing) "Local" else "Public") to "Feed",
                            displayTitle = "@$username",
                            bio = when {
                                username == PublishedFeed.account -> "Published JSON starter feed · Public showcase"
                                viewedProfile?.message != null -> viewedProfile.message
                                else -> "Public Instagram profile viewed signed-out in Vista"
                            },
                            linkLabel = "instagram.com/$username",
                            onAvatarClick = {
                                if (hasLiveStory) onOpenStory(username)
                            },
                            onLinkClick = { onPublicPage("https://www.instagram.com/$username/") },
                        ) {
                            // Authentic Instagram Profile Action Row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                ProfileActionButton(
                                    label = if (isFollowing) "Following" else "Follow",
                                    primary = !isFollowing,
                                    onClick = { onToggleFollow(username) },
                                    modifier = Modifier.weight(1f),
                                )
                                ProfileActionButton(
                                    label = "Share profile",
                                    primary = false,
                                    onClick = { onShareUrl("https://www.instagram.com/$username/") },
                                    modifier = Modifier.weight(1f),
                                )
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.surfaceVariant)
                                        .clickable(role = Role.Button, onClick = onRefresh)
                                        .semantics { contentDescription = "Refresh profile" },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        tint = colors.textPrimary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    item(key = "account_videos") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (reelsOnly.isNotEmpty() && onWatchAccountReels != null) {
                                ProfileActionButton(
                                    label = "Reels (${reelsOnly.size})",
                                    primary = true,
                                    onClick = { onWatchAccountReels(reelsOnly) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (hasLiveStory) {
                                ProfileActionButton(
                                    label = "View Story",
                                    primary = false,
                                    onClick = { onOpenStory(username) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            ProfileActionButton(
                                label = "Video links",
                                primary = false,
                                onClick = onVideos,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    item(key = "public_tabs") {
                        ProfileTabStrip(
                            selectedIndex = selectedTab,
                            tabs = listOf(
                                ProfileTabSpec("Posts") { tint -> IgGridIcon(tint, Modifier.size(22.dp)) },
                                ProfileTabSpec("Reels") { tint -> IgReelsIcon(selected = selectedTab == 1, tint = tint, cutoutColor = colors.background, modifier = Modifier.size(22.dp)) },
                            ),
                            onSelect = { selectedTab = it },
                        )
                    }

                    val displayedPosts = if (selectedTab == 0) profilePosts else reelsOnly
                    if (displayedPosts.isEmpty()) {
                        if (isLoading) {
                            item(key = "profile_grid_shimmer") { ProfileGridSkeleton() }
                        } else {
                            item(key = "profile_empty") {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    ProfileEmptyState(
                                        title = if (selectedTab == 0) "No public posts available" else "No public reels available",
                                        subtitle = viewedProfile?.message
                                            ?: "Instagram limits signed-out profile media for some accounts. Open the public web page or paste a direct Reel link.",
                                        actionLabel = if (selectedTab == 1) "Open public Reels page" else "Refresh",
                                        onAction = {
                                            if (selectedTab == 1) {
                                                onPublicPage("https://www.instagram.com/$username/reels/")
                                            } else {
                                                onRefresh()
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    } else {
                        val rows = displayedPosts.chunked(3)
                        items(rows.size, key = { "pub_row_${selectedTab}_$it" }) { rowIndex ->
                            PortraitThreeColumnRow(
                                rowItems = rows[rowIndex],
                                onOpenPost = onOpenUrl,
                            )
                            Spacer(Modifier.height(1.5.dp))
                        }
                    }
                } else {
                    // Local Vista Profile Hub
                    item(key = "local_header") {
                        ProfileHeaderSection(
                            name = "Vista",
                            avatarUrl = null,
                            hasLiveStory = false,
                            stat1 = follows.size.toString() to "Following",
                            stat2 = savedPosts.size.toString() to "Saved",
                            stat3 = recentPosts.size.toString() to "Recent",
                            displayTitle = "Vista for Android",
                            bio = "Signed-out Instagram experience · Local following, saved bookmarks, Reels & direct post downloads",
                            linkLabel = when {
                                onOpenLinkSettings == null -> null
                                directLinksEnabled -> "Direct Instagram links enabled ✓ (Open by default)"
                                else -> "Enable direct Instagram links (Android Open by default)"
                            },
                            onAvatarClick = onOpenPeekSheet,
                            onLinkClick = { onOpenLinkSettings?.invoke() },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                ProfileActionButton(
                                    label = "Paste link",
                                    primary = true,
                                    onClick = onPasteFromClipboard,
                                    modifier = Modifier.weight(1f),
                                )
                                ProfileActionButton(
                                    label = if (onOpenLinkSettings != null) "Default links" else "Settings",
                                    primary = false,
                                    onClick = { onOpenLinkSettings?.invoke() ?: onOpenSettingsSheet() },
                                    modifier = Modifier.weight(1f),
                                )
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.surfaceVariant)
                                        .clickable(role = Role.Button, onClick = onOpenPeekSheet)
                                        .semantics { contentDescription = "Open profile or link" },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PersonAdd,
                                        contentDescription = null,
                                        tint = colors.textPrimary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    item(key = "video_history") {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ProfileActionButton("Video history", false, onVideos, Modifier.weight(1f))
                            ProfileActionButton("Facebook pages", false, { onPublicPage("https://www.facebook.com/") }, Modifier.weight(1f))
                        }
                    }
                    // Highlights-style Quick Accounts Strip
                    item(key = "local_highlights") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            item(key = "add_new_account") {
                                Column(
                                    modifier = Modifier
                                        .width(64.dp)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            role = Role.Button,
                                            onClick = onOpenPeekSheet,
                                        ),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(62.dp)
                                            .clip(CircleShape)
                                            .border(1.dp, colors.divider, CircleShape)
                                            .background(colors.surfaceElevated),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Add account",
                                            tint = colors.textPrimary,
                                            modifier = Modifier.size(26.dp),
                                        )
                                    }
                                    Text(
                                        text = "Add @",
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp),
                                    )
                                }
                            }

                            items(allAccountNames, key = { "hl_$it" }) { accountName ->
                                Column(
                                    modifier = Modifier
                                        .width(64.dp)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            role = Role.Button,
                                            onClick = { onOpenUrl("https://www.instagram.com/$accountName/") },
                                        ),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    StoryAvatar(
                                        name = accountName,
                                        avatarUrl = profiles[accountName]?.avatar,
                                        size = 62.dp,
                                        ringStyle = if (stories[accountName].orEmpty().isNotEmpty()) {
                                            AvatarRingStyle.LIVE_STORY
                                        } else {
                                            AvatarRingStyle.SUBTLE
                                        },
                                    )
                                    Text(
                                        text = accountName,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp),
                                    )
                                }
                            }
                        }
                    }

                    item(key = "local_tabs") {
                        ProfileTabStrip(
                            selectedIndex = selectedTab,
                            tabs = listOf(
                                ProfileTabSpec("Recent") { tint -> IgGridIcon(tint, Modifier.size(22.dp)) },
                                ProfileTabSpec("Saved") { tint -> IgBookmarkIcon(saved = selectedTab == 1, tint = tint, modifier = Modifier.size(22.dp)) },
                                ProfileTabSpec("Following") { tint ->
                                    Icon(Icons.Outlined.People, contentDescription = null, tint = tint, modifier = Modifier.size(23.dp))
                                },
                            ),
                            onSelect = { selectedTab = it },
                        )
                    }

                    when (selectedTab) {
                        0 -> {
                            if (recentPosts.isEmpty()) {
                                item(key = "empty_recent") {
                                    ProfileEmptyState(
                                        title = "No recent peeks yet",
                                        subtitle = "Open any post from Home or paste an Instagram link to build your local history.",
                                        actionLabel = "Paste a link",
                                        onAction = onOpenPeekSheet,
                                    )
                                }
                            } else {
                                val rows = recentPosts.chunked(3)
                                items(rows.size, key = { "rec_row_$it" }) { idx ->
                                    PortraitThreeColumnRow(rows[idx], onOpenUrl)
                                    Spacer(Modifier.height(1.5.dp))
                                }
                            }
                        }

                        1 -> {
                            if (savedPosts.isEmpty()) {
                                item(key = "empty_saved") {
                                    ProfileEmptyState(
                                        title = "Save posts locally",
                                        subtitle = "Tap the bookmark icon on any feed post or reel to keep it right here.",
                                        actionLabel = "Refresh feed",
                                        onAction = onRefresh,
                                    )
                                }
                            } else {
                                val rows = savedPosts.chunked(3)
                                items(rows.size, key = { "saved_row_$it" }) { idx ->
                                    PortraitThreeColumnRow(rows[idx], onOpenUrl)
                                    Spacer(Modifier.height(1.5.dp))
                                }
                            }
                        }

                        else -> {
                            items(allAccountNames, key = { "follow_row_$it" }) { accountName ->
                                AccountListRow(
                                    name = accountName,
                                    avatarUrl = profiles[accountName]?.avatar,
                                    subtitle = when {
                                        accountName in follows -> "Following on this device"
                                        accountName == PublishedFeed.account -> "Starter publisher feed"
                                        else -> "Starter public account"
                                    },
                                    isFollowing = accountName in follows,
                                    onOpenProfile = { onOpenUrl("https://www.instagram.com/$accountName/") },
                                    onToggleFollow = { onToggleFollow(accountName) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PublicProfileTopBar(
    username: String,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onShare: () -> Unit,
) {
    val colors = LocalInstagramColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background)
            .statusBarsPadding()
            .height(52.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onBack)
                .semantics { contentDescription = "Back" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null,
                tint = colors.textPrimary,
                modifier = Modifier.size(23.dp),
            )
        }
        Spacer(Modifier.width(6.dp))
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = username,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = Inter, fontSize = 19.sp, fontWeight = FontWeight.Bold),
            )
            if (username in VerifiedPublicAccounts) {
                IgVerifiedBadge(modifier = Modifier.size(15.dp))
            }
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onRefresh)
                .semantics { contentDescription = "Refresh" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                tint = colors.textPrimary,
                modifier = Modifier.size(21.dp),
            )
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onShare)
                .semantics { contentDescription = "Share profile" },
            contentAlignment = Alignment.Center,
        ) {
            IgMoreVertIcon(tint = colors.textPrimary, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun LocalProfileTopBar(
    onOpenPeekSheet: () -> Unit,
    onOpenSettingsSheet: () -> Unit,
) {
    val colors = LocalInstagramColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background)
            .statusBarsPadding()
            .height(52.dp)
            .padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = colors.textPrimary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = "vista.local",
                color = colors.textPrimary,
                style = TextStyle(fontFamily = Inter, fontSize = 20.sp, fontWeight = FontWeight.Bold),
            )
        }
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onOpenPeekSheet)
                .semantics { contentDescription = "Open Instagram link" },
            contentAlignment = Alignment.Center,
        ) {
            IgCreatePlusIcon(tint = colors.textPrimary, modifier = Modifier.size(23.dp))
        }
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onOpenSettingsSheet)
                .semantics { contentDescription = "Settings and appearance" },
            contentAlignment = Alignment.Center,
        ) {
            IgMenuIcon(tint = colors.textPrimary, modifier = Modifier.size(23.dp))
        }
    }
}

@Composable
private fun ProfileHeaderSection(
    name: String,
    avatarUrl: String?,
    hasLiveStory: Boolean,
    stat1: Pair<String, String>,
    stat2: Pair<String, String>,
    stat3: Pair<String, String>,
    displayTitle: String,
    bio: String,
    linkLabel: String?,
    onAvatarClick: () -> Unit,
    onLinkClick: () -> Unit,
    actions: @Composable () -> Unit,
) {
    val colors = LocalInstagramColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StoryAvatar(
                name = name,
                avatarUrl = avatarUrl,
                size = 84.dp,
                ringStyle = if (hasLiveStory) AvatarRingStyle.LIVE_STORY else AvatarRingStyle.SUBTLE,
                onClick = onAvatarClick,
            )
            Spacer(Modifier.width(18.dp))
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                ProfileStatColumn(stat1.first, stat1.second)
                ProfileStatColumn(stat2.first, stat2.second)
                ProfileStatColumn(stat3.first, stat3.second)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = displayTitle,
                color = colors.textPrimary,
                style = TextStyle(fontFamily = Inter, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            )
            Text(
                text = bio,
                color = colors.textPrimary,
                style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, lineHeight = 18.sp),
            )
            if (linkLabel != null) {
                Row(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .clickable(role = Role.Button, onClick = onLinkClick),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = null,
                        tint = colors.accentBlue,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = linkLabel,
                        color = colors.accentBlue,
                        style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                    )
                }
            }
        }

        actions()
    }
}

@Composable
private fun ProfileStatColumn(value: String, label: String) {
    val colors = LocalInstagramColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            color = colors.textPrimary,
            style = TextStyle(fontFamily = Inter, fontSize = 17.sp, fontWeight = FontWeight.Bold),
        )
        Text(
            text = label,
            color = colors.textPrimary,
            style = TextStyle(fontFamily = Inter, fontSize = 13.sp),
        )
    }
}

@Composable
private fun ProfileActionButton(
    label: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalInstagramColors.current
    Box(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (primary) colors.accentBlue else colors.surfaceVariant)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (primary) colors.onAccentBlue else colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
        )
    }
}

private data class ProfileTabSpec(
    val contentDescription: String,
    val icon: @Composable (Color) -> Unit,
)

@Composable
private fun ProfileTabStrip(
    selectedIndex: Int,
    tabs: List<ProfileTabSpec>,
    onSelect: (Int) -> Unit,
) {
    val colors = LocalInstagramColors.current
    Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
        Row(modifier = Modifier.fillMaxWidth().height(44.dp)) {
            tabs.forEachIndexed { index, spec ->
                val selected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelect(index) },
                        )
                        .semantics { contentDescription = spec.contentDescription },
                    contentAlignment = Alignment.Center,
                ) {
                    spec.icon(if (selected) colors.textPrimary else colors.textSecondary)
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(1.8.dp)
                                .background(colors.textPrimary),
                        )
                    }
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
        Spacer(Modifier.height(1.5.dp))
    }
}

/**
 * Instagram's 2025/2026 3:4 vertical portrait profile grid row (`aspectRatio = 0.75f`).
 */
@Composable
private fun PortraitThreeColumnRow(
    rowItems: List<Pair<Profile, FeedItem>>,
    onOpenPost: (String) -> Unit,
) {
    val colors = LocalInstagramColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(1.5.dp),
    ) {
        rowItems.forEach { (author, post) ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(0.75f)
                    .background(colors.shimmerBase)
                    .clickable(role = Role.Button) { onOpenPost(post.url) },
            ) {
                ShimmerBox(Modifier.fillMaxSize())
                AsyncImage(
                    model = post.image,
                    contentDescription = post.caption.ifBlank { "Post by ${author.name}" },
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                if (post.reel) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                            .padding(4.dp),
                    ) {
                        IgReelsIcon(
                            selected = false,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }
        repeat(3 - rowItems.size) {
            Spacer(Modifier.weight(1f).aspectRatio(0.75f))
        }
    }
}

@Composable
private fun ProfileGridSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(1.5.dp)) {
        repeat(3) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(1.5.dp),
            ) {
                repeat(3) {
                    ShimmerBox(Modifier.weight(1f).aspectRatio(0.75f))
                }
            }
        }
    }
}

@Composable
private fun ProfileEmptyState(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    val colors = LocalInstagramColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
            style = TextStyle(fontFamily = Inter, fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
        )
        Text(
            text = subtitle,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
            style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, lineHeight = 19.sp),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = actionLabel,
            color = colors.accentBlue,
            style = TextStyle(fontFamily = Inter, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Button, onClick = onAction)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

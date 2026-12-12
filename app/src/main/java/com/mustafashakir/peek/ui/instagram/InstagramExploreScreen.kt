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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.mustafashakir.peek.data.instagram.FeaturedReels
import com.mustafashakir.peek.data.instagram.FeedItem
import com.mustafashakir.peek.data.instagram.Profile
import androidx.compose.ui.platform.LocalContext
import com.mustafashakir.peek.data.discovery.DesktopSearch
import com.mustafashakir.peek.data.discovery.SearchSite
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import com.mustafashakir.peek.data.instagram.PublicFeed
import com.mustafashakir.peek.data.instagram.PublicSearchAccount
import com.mustafashakir.peek.data.instagram.PublishedFeed
import com.mustafashakir.peek.ui.theme.Inter
import com.mustafashakir.peek.ui.theme.LocalInstagramColors
import kotlinx.coroutines.delay

private enum class ExploreChip(val label: String) {
    ALL("All"),
    REELS("Reels"),
    PHOTOS("Photos"),
    FOLLOWING("Following"),
    ACCOUNTS("Accounts"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InstagramExploreScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    names: List<String>,
    indexedOwners: List<String> = emptyList(),
    profiles: Map<String, Profile>,
    feed: List<Pair<Profile, FeedItem>>,
    follows: Set<String>,
    isRefreshing: Boolean,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onToggleFollow: (String) -> Unit,
    onOpenLinkSettings: (() -> Unit)?,
    onOpenDiscoveryBrowser: ((DiscoverySearchEngine, String) -> Unit)? = null,
    onBatchPasteFromClipboard: (() -> Unit)? = null,
    autoDetectClipboard: Boolean = false,
    onToggleAutoDetectClipboard: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = LocalInstagramColors.current
    var selectedChip by rememberSaveable { mutableStateOf(ExploreChip.ALL) }
    val listState = rememberLazyListState()

    val trimmed = query.trim()
    LaunchedEffect(trimmed) {
        listState.scrollToItem(0)
    }
    val cleanHandle = trimmed.removePrefix("@").lowercase()
    val isDirectUrl = com.mustafashakir.peek.ui.navigation.socialDestination(trimmed) != null
    val isValidHandle = PublicFeed.handle.matches(cleanHandle)

    val context = LocalContext.current
    val isWebUrl = trimmed.contains("://")
    var searchRetryNonce by remember(trimmed) { androidx.compose.runtime.mutableIntStateOf(0) }
    var searchCancelled by remember(trimmed) { mutableStateOf(false) }
    var searchBlocked by remember(trimmed) { mutableStateOf(false) }
    var searchSiteLabel by remember(trimmed) { mutableStateOf(DesktopSearch.site(context).label) }
    var directoryResults by remember(trimmed) { mutableStateOf<List<PublicSearchAccount>>(emptyList()) }
    var searchingDirectory by remember(trimmed) { mutableStateOf(false) }
    LaunchedEffect(trimmed, isDirectUrl, context, searchRetryNonce, searchCancelled) {
        if (trimmed.length < 2 || isDirectUrl || isWebUrl || searchCancelled) {
            searchingDirectory = false
            return@LaunchedEffect
        }
        searchSiteLabel = DesktopSearch.site(context).label
        searchBlocked = false
        searchingDirectory = true
        delay(480)
        val outcome = try {
            DesktopSearch.accountsOutcome(context, trimmed, limit = 12)
        } catch (e: CancellationException) {
            currentCoroutineContext().ensureActive()
            null
        } catch (_: Exception) {
            null
        }
        currentCoroutineContext().ensureActive()
        if (outcome == null) {
            directoryResults = emptyList()
            searchBlocked = true
        } else {
            directoryResults = outcome.accounts.distinctBy { it.username.lowercase() }
            searchBlocked = outcome.blockedOrFailed
            searchSiteLabel = outcome.siteLabel
        }
        searchingDirectory = false
    }

    val filteredFeed = remember(feed, selectedChip, follows, cleanHandle) {
        val base = when (selectedChip) {
            ExploreChip.ALL -> feed
            ExploreChip.REELS -> feed.filter { it.second.reel }
            ExploreChip.PHOTOS -> feed.filter { !it.second.reel }
            ExploreChip.FOLLOWING -> feed.filter { it.first.name in follows }
            ExploreChip.ACCOUNTS -> emptyList()
        }
        if (cleanHandle.isBlank()) base
        else base.filter {
            it.first.name.contains(cleanHandle, ignoreCase = true) ||
                it.second.caption.contains(cleanHandle, ignoreCase = true)
        }
    }

    val discoverableAccounts = remember(names, indexedOwners) {
        (names + indexedOwners + FeaturedReels.entries.map { it.first.name }).distinctBy { it.lowercase() }
    }
    val filteredAccounts = remember(discoverableAccounts, cleanHandle) {
        if (cleanHandle.isBlank()) discoverableAccounts
        else discoverableAccounts.filter { it.contains(cleanHandle, ignoreCase = true) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .imePadding(),
    ) {
        // Authentic Instagram Pill Search Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.background)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceVariant)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IgSearchIcon(
                    selected = false,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search username or paste link",
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(fontFamily = Inter, fontSize = 15.sp),
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = Inter,
                            fontSize = 15.sp,
                            color = colors.textPrimary,
                        ),
                        cursorBrush = SolidColor(colors.accentBlue),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                when {
                                    isDirectUrl -> onOpenUrl(trimmed)
                                    onOpenDiscoveryBrowser != null && trimmed.isNotBlank() -> {
                                        val engine = when (DesktopSearch.site(context)) {
                                            SearchSite.BRAVE -> DiscoverySearchEngine.BRAVE
                                            SearchSite.YAHOO -> DiscoverySearchEngine.YAHOO
                                            SearchSite.GOOGLE -> DiscoverySearchEngine.GOOGLE_ACCOUNTS
                                            SearchSite.DDG -> DiscoverySearchEngine.DDG_ACCOUNTS
                                            SearchSite.BING -> DiscoverySearchEngine.BING_ACCOUNTS
                                            SearchSite.CUSTOM -> DiscoverySearchEngine.CUSTOM
                                        }
                                        onOpenDiscoveryBrowser(engine, trimmed)
                                    }
                                    isValidHandle -> onOpenUrl("https://www.instagram.com/$cleanHandle/")
                                }
                            },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(colors.textTertiary.copy(alpha = 0.28f))
                            .clickable(role = Role.Button) { onQueryChange("") },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
        }

        // Category Filter Chips
        if (trimmed.isEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(ExploreChip.entries) { chip ->
                    val selected = chip == selectedChip
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) colors.textPrimary else colors.surfaceVariant)
                            .clickable(role = Role.Button) { selectedChip = chip }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = chip.label,
                            color = if (selected) colors.background else colors.textPrimary,
                            style = TextStyle(
                                fontFamily = Inter,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                // Direct Link or Handle Quick Jump when searching
                if (isDirectUrl) {
                    item(key = "direct_url_jump") {
                        QuickSearchActionRow(
                            title = "Open public link",
                            subtitle = trimmed,
                            onClick = { onOpenUrl(trimmed) },
                        )
                    }
                } else if (isWebUrl && onOpenDiscoveryBrowser != null) {
                    item(key = "desktop_url_jump") {
                        QuickSearchActionRow(
                            title = "Open in desktop browser",
                            subtitle = trimmed,
                            onClick = { onOpenDiscoveryBrowser(DiscoverySearchEngine.CUSTOM, trimmed) },
                        )
                    }
                } else if (trimmed.isNotEmpty() && isValidHandle) {
                    item(key = "handle_jump") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button) {
                                    onOpenUrl("https://www.instagram.com/$cleanHandle/")
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            StoryAvatar(
                                name = cleanHandle,
                                avatarUrl = profiles[cleanHandle]?.avatar,
                                size = 48.dp,
                                ringStyle = AvatarRingStyle.SUBTLE,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "@$cleanHandle",
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(fontFamily = Inter, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                                )
                                Text(
                                    text = "View posts, all Reels & Stories",
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(fontFamily = Inter, fontSize = 12.sp),
                                )
                            }
                            val isFollowingTarget = cleanHandle in follows
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isFollowingTarget) colors.surfaceVariant else colors.accentBlue)
                                    .clickable(role = Role.Button) { onToggleFollow(cleanHandle) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Text(
                                    text = if (isFollowingTarget) "Following" else "Follow",
                                    color = if (isFollowingTarget) colors.textPrimary else colors.onAccentBlue,
                                    style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.surfaceVariant)
                                    .clickable(role = Role.Button) {
                                        onOpenUrl("https://www.instagram.com/$cleanHandle/")
                                    }
                                    .padding(horizontal = 11.dp, vertical = 7.dp),
                            ) {
                                Text(
                                    text = "Open",
                                    color = colors.textPrimary,
                                    style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                                )
                            }
                        }
                    }
                }

                // Web Search, Discovery Browser & Clipboard Automation Hub
                if (onOpenDiscoveryBrowser != null && (trimmed.isNotEmpty() || selectedChip == ExploreChip.ACCOUNTS || selectedChip == ExploreChip.ALL)) {
                    item(key = "web_discovery_hub") {
                        WebDiscoveryHubCard(
                            query = trimmed,
                            onOpenEngine = { engine -> onOpenDiscoveryBrowser(engine, trimmed) },
                            onBatchPaste = onBatchPasteFromClipboard,
                            autoDetectClipboard = autoDetectClipboard,
                            onToggleAutoDetectClipboard = onToggleAutoDetectClipboard,
                        )
                    }
                }

                // Desktop search results are distinct from locally indexed accounts.
                if (trimmed.length >= 2 && !isDirectUrl && !isWebUrl) {
                    if (searchingDirectory) {
                        item(key = "directory_loading") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(
                                    color = colors.accentBlue,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Searching $searchSiteLabel desktop pages for \"$trimmed\"…",
                                    color = colors.textSecondary,
                                    style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp),
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "Cancel",
                                    color = colors.accentBlue,
                                    style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable(role = Role.Button) {
                                            searchCancelled = true
                                            searchingDirectory = false
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    } else if (searchCancelled) {
                        item(key = "directory_cancelled") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Desktop search cancelled.",
                                    color = colors.textSecondary,
                                    style = TextStyle(fontFamily = Inter, fontSize = 13.sp),
                                )
                                Text(
                                    text = "Search again",
                                    color = colors.accentBlue,
                                    style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable(role = Role.Button) {
                                            searchCancelled = false
                                            searchRetryNonce++
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    } else if (directoryResults.isNotEmpty()) {
                        item(key = "directory_header") {
                            Text(
                                text = "Accounts found on the web (${directoryResults.size})",
                                color = colors.textPrimary,
                                style = TextStyle(fontFamily = Inter, fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                        items(directoryResults, key = { "dir_${it.username}" }) { result ->
                            AccountListRow(
                                name = result.username,
                                avatarUrl = profiles[result.username]?.avatar?.ifBlank { null }
                                    ?: result.avatarUrl.ifBlank { null },
                                subtitle = listOf(result.displayName, result.description)
                                    .filter { it.isNotBlank() }.joinToString(" · "),
                                isFollowing = result.username in follows,
                                onOpenProfile = { onOpenUrl("https://www.instagram.com/${result.username}/") },
                                onToggleFollow = { onToggleFollow(result.username) },
                            )
                        }
                    } else {
                        item(key = "desktop_empty") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = if (searchBlocked) {
                                        "$searchSiteLabel blocked or couldn’t load automated desktop results. Open the desktop browser or try another search site in Recommendations."
                                    } else {
                                        "No account links found on $searchSiteLabel for \"$trimmed\". Try another desktop site or open the browser."
                                    },
                                    color = colors.textSecondary,
                                    fontSize = 13.sp,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = "Retry",
                                        color = colors.accentBlue,
                                        style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable(role = Role.Button) { searchRetryNonce++ }
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                    if (onOpenDiscoveryBrowser != null) {
                                        Text(
                                            text = "Open desktop browser",
                                            color = colors.accentBlue,
                                            style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable(role = Role.Button) {
                                                    onOpenDiscoveryBrowser(DiscoverySearchEngine.GOOGLE_ACCOUNTS, trimmed)
                                                }
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Accounts Mode or Local Search Results
                if (selectedChip == ExploreChip.ACCOUNTS || trimmed.isNotEmpty()) {
                    if (selectedChip == ExploreChip.ACCOUNTS && onOpenLinkSettings != null) {
                        item(key = "open_by_default_card") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surfaceVariant)
                                    .clickable(role = Role.Button, onClick = onOpenLinkSettings)
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(colors.accentBlueContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Link,
                                        contentDescription = null,
                                        tint = colors.accentBlue,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Set up Instagram links",
                                        color = colors.textPrimary,
                                        style = TextStyle(fontFamily = Inter, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                                    )
                                    Text(
                                        text = "Open instagram.com URLs directly in Vista",
                                        color = colors.textSecondary,
                                        style = TextStyle(fontFamily = Inter, fontSize = 12.sp),
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    if (filteredAccounts.isNotEmpty()) {
                        item(key = "accounts_header") {
                            Text(
                                text = if (trimmed.isNotEmpty()) "Accounts" else "Discover public accounts",
                                color = colors.textPrimary,
                                style = TextStyle(fontFamily = Inter, fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                        items(filteredAccounts, key = { "acc_$it" }) { accountName ->
                            AccountListRow(
                                name = accountName,
                                avatarUrl = profiles[accountName]?.avatar,
                                subtitle = when {
                                    accountName == PublishedFeed.account -> "Publisher JSON feed"
                                    accountName in follows -> "Following locally"
                                    else -> "Suggested public account"
                                },
                                isFollowing = accountName in follows,
                                onOpenProfile = { onOpenUrl("https://www.instagram.com/$accountName/") },
                                onToggleFollow = { onToggleFollow(accountName) },
                            )
                        }
                    }
                }

                // Asymmetric Masonry Explore Grid (when not strictly Accounts tab)
                if (selectedChip != ExploreChip.ACCOUNTS) {
                    if (trimmed.isNotEmpty() && filteredFeed.isNotEmpty()) {
                        item(key = "matching_posts_header") {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = colors.divider,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                            Text(
                                text = "Matching posts",
                                color = colors.textPrimary,
                                style = TextStyle(fontFamily = Inter, fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    }

                    if (filteredFeed.isEmpty() && isLoading && trimmed.isEmpty()) {
                        item(key = "explore_shimmer") { ExploreGridSkeleton() }
                    } else if (filteredFeed.isNotEmpty()) {
                        val blocks = filteredFeed.chunked(5)
                        items(blocks.size, key = { "masonry_block_$it" }) { blockIndex ->
                            val chunk = blocks[blockIndex]
                            if (chunk.size == 5) {
                                ExploreMasonryBlock(
                                    items = chunk,
                                    tallOnRight = blockIndex % 2 == 0,
                                    onOpenPost = onOpenUrl,
                                )
                            } else {
                                ExploreStandardRowGrid(
                                    items = chunk,
                                    onOpenPost = onOpenUrl,
                                )
                            }
                            Spacer(Modifier.height(1.5.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickSearchActionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val colors = LocalInstagramColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(colors.accentBlueContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Link,
                contentDescription = null,
                tint = colors.accentBlue,
                modifier = Modifier.size(21.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.accentBlue,
                style = TextStyle(fontFamily = Inter, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
            )
            Text(
                text = subtitle,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = Inter, fontSize = 12.sp),
            )
        }
    }
}

@Composable
internal fun AccountListRow(
    name: String,
    avatarUrl: String?,
    subtitle: String,
    isFollowing: Boolean,
    onOpenProfile: () -> Unit,
    onToggleFollow: () -> Unit,
) {
    val colors = LocalInstagramColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onOpenProfile)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StoryAvatar(
            name = name,
            avatarUrl = avatarUrl,
            size = 48.dp,
            ringStyle = AvatarRingStyle.SUBTLE,
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = name,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Inter, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                )
                if (name in VerifiedPublicAccounts) {
                    IgVerifiedBadge(modifier = Modifier.size(13.dp))
                }
            }
            Text(
                text = subtitle,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp),
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (isFollowing) colors.surfaceVariant else colors.accentBlue)
                .clickable(role = Role.Button, onClick = onToggleFollow)
                .padding(horizontal = 16.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (isFollowing) "Following" else "Follow",
                color = if (isFollowing) colors.textPrimary else colors.onAccentBlue,
                style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            )
        }
    }
}

@Composable
private fun ExploreMasonryBlock(
    items: List<Pair<Profile, FeedItem>>,
    tallOnRight: Boolean,
    onOpenPost: (String) -> Unit,
) {
    // Prefer placing a reel into the tall 2-row featured slot just like Instagram Explore.
    val featuredIndex = items.indexOfFirst { it.second.reel }.takeIf { it >= 0 } ?: 4
    val tallItem = items[featuredIndex]
    val smallItems = items.filterIndexed { idx, _ -> idx != featuredIndex }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.5f),
        horizontalArrangement = Arrangement.spacedBy(1.5.dp),
    ) {
        if (tallOnRight) {
            SmallTwoByTwoBlock(smallItems, onOpenPost, Modifier.weight(2f).fillMaxHeight())
            ExploreTile(
                entry = tallItem,
                showAuthorLabel = true,
                onClick = { onOpenPost(tallItem.second.url) },
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        } else {
            ExploreTile(
                entry = tallItem,
                showAuthorLabel = true,
                onClick = { onOpenPost(tallItem.second.url) },
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            SmallTwoByTwoBlock(smallItems, onOpenPost, Modifier.weight(2f).fillMaxHeight())
        }
    }
}

@Composable
private fun SmallTwoByTwoBlock(
    items: List<Pair<Profile, FeedItem>>,
    onOpenPost: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(1.5.dp),
    ) {
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(1.5.dp),
        ) {
            ExploreTile(items[0], false, { onOpenPost(items[0].second.url) }, Modifier.weight(1f).fillMaxHeight())
            ExploreTile(items[1], false, { onOpenPost(items[1].second.url) }, Modifier.weight(1f).fillMaxHeight())
        }
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(1.5.dp),
        ) {
            ExploreTile(items[2], false, { onOpenPost(items[2].second.url) }, Modifier.weight(1f).fillMaxHeight())
            ExploreTile(items[3], false, { onOpenPost(items[3].second.url) }, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun ExploreStandardRowGrid(
    items: List<Pair<Profile, FeedItem>>,
    onOpenPost: (String) -> Unit,
) {
    val rows = items.chunked(3)
    Column(verticalArrangement = Arrangement.spacedBy(1.5.dp)) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(1.5.dp),
            ) {
                rowItems.forEach { entry ->
                    ExploreTile(
                        entry = entry,
                        showAuthorLabel = false,
                        onClick = { onOpenPost(entry.second.url) },
                        modifier = Modifier.weight(1f).aspectRatio(1f),
                    )
                }
                repeat(3 - rowItems.size) {
                    Spacer(Modifier.weight(1f).aspectRatio(1f))
                }
            }
        }
    }
}

@Composable
private fun ExploreTile(
    entry: Pair<Profile, FeedItem>,
    showAuthorLabel: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (author, post) = entry
    val colors = LocalInstagramColors.current
    Box(
        modifier = modifier
            .background(colors.shimmerBase)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        ShimmerBox(Modifier.fillMaxSize())
        AsyncImage(
            model = post.image,
            contentDescription = post.caption.ifBlank { "Explore post by ${author.name}" },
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
        if (showAuthorLabel) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f)),
                        ),
                    )
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "@${author.name}",
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Inter, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}

@Composable
private fun WebDiscoveryHubCard(
    query: String,
    onOpenEngine: (DiscoverySearchEngine) -> Unit,
    onBatchPaste: (() -> Unit)?,
    autoDetectClipboard: Boolean,
    onToggleAutoDetectClipboard: ((Boolean) -> Unit)?,
) {
    val colors = LocalInstagramColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceVariant)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(colors.accentBlueContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.TravelExplore,
                    contentDescription = null,
                    tint = colors.accentBlue,
                    modifier = Modifier.size(19.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (query.isBlank()) {
                        "Web Account & Reel Finder Browser"
                    } else {
                        "Find \"$query\" via Web Search & Add to Vista"
                    },
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                )
                Text(
                    text = "Desktop search · Find Instagram links on any HTTPS site",
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp),
                )
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item(key = "btn_google_reels") {
                DiscoveryLaunchPill(
                    label = "Google Reels",
                    primary = true,
                    onClick = { onOpenEngine(DiscoverySearchEngine.GOOGLE_REELS) },
                )
            }
            item(key = "btn_google_acc") {
                DiscoveryLaunchPill(
                    label = "Google Accounts",
                    primary = false,
                    onClick = { onOpenEngine(DiscoverySearchEngine.GOOGLE_ACCOUNTS) },
                )
            }
            item(key = "btn_ig_desktop") {
                DiscoveryLaunchPill(
                    label = "IG Desktop",
                    primary = false,
                    onClick = { onOpenEngine(DiscoverySearchEngine.IG_DESKTOP) },
                )
            }
            item(key = "btn_bing_reels") {
                DiscoveryLaunchPill(
                    label = "Bing Reels",
                    primary = false,
                    onClick = { onOpenEngine(DiscoverySearchEngine.BING_REELS) },
                )
            }
            item(key = "btn_ddg_reels") {
                DiscoveryLaunchPill(
                    label = "DDG Reels",
                    primary = false,
                    onClick = { onOpenEngine(DiscoverySearchEngine.DDG_REELS) },
                )
            }
            items(listOf(DiscoverySearchEngine.BRAVE, DiscoverySearchEngine.YAHOO, DiscoverySearchEngine.CUSTOM)) { engine ->
                DiscoveryLaunchPill(label = engine.label, primary = false, onClick = { onOpenEngine(engine) })
            }
            if (onBatchPaste != null) {
                item(key = "btn_multi_paste") {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.background)
                            .clickable(role = Role.Button, onClick = onBatchPaste)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentPaste,
                            contentDescription = null,
                            tint = colors.accentBlue,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "Paste & Import Links",
                            color = colors.accentBlue,
                            style = TextStyle(fontFamily = Inter, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
            }
        }

        if (onToggleAutoDetectClipboard != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Auto-detect copied Instagram links on app resume",
                    color = colors.textSecondary,
                    style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp),
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = autoDetectClipboard,
                    onCheckedChange = onToggleAutoDetectClipboard,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = colors.accentBlue,
                    ),
                )
            }
        }
    }
}

@Composable
private fun DiscoveryLaunchPill(
    label: String,
    primary: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalInstagramColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (primary) colors.accentBlue else colors.background)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            color = if (primary) colors.onAccentBlue else colors.textPrimary,
            style = TextStyle(fontFamily = Inter, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
        )
    }
}

@Composable
private fun ExploreGridSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(1.5.dp)) {
        repeat(3) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(1.5.dp),
            ) {
                repeat(3) {
                    ShimmerBox(Modifier.weight(1f).aspectRatio(1f))
                }
            }
        }
    }
}

package com.mustafashakir.peek.ui.viewer

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mustafashakir.peek.R
import com.mustafashakir.peek.ui.components.AuthorByline
import com.mustafashakir.peek.ui.components.CaptionText
import com.mustafashakir.peek.ui.components.CommentsSection
import com.mustafashakir.peek.ui.components.PeekImage
import com.mustafashakir.peek.ui.instagram.AnimatedLikeIcon
import com.mustafashakir.peek.ui.instagram.IgBookmarkIcon
import com.mustafashakir.peek.ui.instagram.IgCommentIcon
import com.mustafashakir.peek.ui.instagram.InstagramCommentsSheet
import com.mustafashakir.peek.ui.instagram.IgSharePlaneIcon
import com.mustafashakir.peek.ui.model.ViewerMediaItemUiModel
import com.mustafashakir.peek.ui.model.ViewerPostUiModel
import com.mustafashakir.peek.ui.model.ViewerUiState
import com.mustafashakir.peek.ui.model.mediaItemsOrPrimary
import com.mustafashakir.peek.ui.theme.InstagramStoryRingBrush
import com.mustafashakir.peek.ui.theme.Inter
import com.mustafashakir.peek.ui.theme.LocalInstagramColors
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun ViewerView(
    uiState: ViewerUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenMedia: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onLoadMoreComments: () -> Unit = {},
    onCopyLink: suspend (String) -> Unit = {},
    onCopyMedia: suspend (ViewerMediaItemUiModel) -> Unit = {},
    onDownload: suspend (List<ViewerMediaItemUiModel>) -> Unit = {},
    onShare: suspend (List<ViewerMediaItemUiModel>) -> Unit = {},
    liked: Boolean = false,
    saved: Boolean = false,
    onToggleLike: () -> Unit = {},
    onToggleSave: () -> Unit = {},
) {
    val colors = LocalInstagramColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            when (uiState) {
                is ViewerUiState.Loading -> LoadingViewer(uiState.progress, uiState.message, onBack, onRefresh)
                is ViewerUiState.Unavailable -> UnavailableViewer(uiState.url, onBack)
                is ViewerUiState.Content -> ViewerContent(
                    post = uiState.post,
                    isLoadingMoreComments = uiState.isLoadingMoreComments,
                    onBack = onBack,
                    onRefresh = onRefresh,
                    onLoadMoreComments = onLoadMoreComments,
                    onOpenMedia = onOpenMedia,
                    onCopyLink = onCopyLink,
                    onCopyMedia = onCopyMedia,
                    onDownload = onDownload,
                    onShare = onShare,
                    liked = liked,
                    saved = saved,
                    onToggleLike = onToggleLike,
                    onToggleSave = onToggleSave,
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.ViewerContent(
    post: ViewerPostUiModel,
    isLoadingMoreComments: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMoreComments: () -> Unit,
    onOpenMedia: (Int) -> Unit,
    onCopyLink: suspend (String) -> Unit,
    onCopyMedia: suspend (ViewerMediaItemUiModel) -> Unit,
    onDownload: suspend (List<ViewerMediaItemUiModel>) -> Unit,
    onShare: suspend (List<ViewerMediaItemUiModel>) -> Unit,
    liked: Boolean,
    saved: Boolean,
    onToggleLike: () -> Unit,
    onToggleSave: () -> Unit,
) {
    val colors = LocalInstagramColors.current
    val scope = rememberCoroutineScope()
    ViewerHeader(post.isVideo, onBack, onRefresh)
    val scrollState = rememberScrollState()
    val items = post.mediaItemsOrPrimary()
    val pagerState = rememberPagerState(
        initialPage = post.initialMediaIndex.coerceIn(0, items.lastIndex),
        pageCount = items::size,
    )
    val currentItem = items[pagerState.currentPage]
    var showComments by remember(post.sourceUrl) { mutableStateOf(false) }
    if (showComments) {
        InstagramCommentsSheet(post.sourceUrl) { showComments = false }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .verticalScroll(scrollState),
    ) {
        AuthorByline(
            post = post,
            onCopyLink = { onCopyLink(post.sourceUrl) },
            onCopyMedia = { onCopyMedia(currentItem) },
            onDownload = { onDownload(items) },
            onShare = { onShare(items) },
            canCopyMedia = currentItem.videoUrl == null,
        )
        MediaCanvas(post, items, pagerState, onOpenMedia)

        // Authentic Instagram Action Row + Carousel Dots + Quick Download
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedLikeIcon(
                liked = liked,
                tint = colors.textPrimary,
                likedTint = colors.likeRed,
                onClick = onToggleLike,
            )
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clickable(role = Role.Button) { showComments = true }
                    .semantics { contentDescription = "Comments" },
                contentAlignment = Alignment.Center,
            ) {
                IgCommentIcon(tint = colors.textPrimary, modifier = Modifier.size(22.dp))
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clickable(role = Role.Button) {
                        scope.launch { onShare(items) }
                    },
                contentAlignment = Alignment.Center,
            ) {
                IgSharePlaneIcon(tint = colors.textPrimary, modifier = Modifier.size(22.dp))
            }

            // Centered Instagram Carousel Dots
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (items.size > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        repeat(items.size.coerceAtMost(10)) { idx ->
                            val selected = idx == pagerState.currentPage
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 6.5.dp else 5.5.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) colors.accentBlue else colors.textTertiary.copy(alpha = 0.45f)),
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) {
                        scope.launch { onDownload(items) }
                    }
                    .semantics { contentDescription = "Download media" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clickable(role = Role.Button, onClick = onToggleSave)
                    .semantics { contentDescription = if (saved) "Unsave" else "Save" },
                contentAlignment = Alignment.Center,
            ) {
                IgBookmarkIcon(saved = saved, tint = colors.textPrimary, modifier = Modifier.size(22.dp))
            }
        }

        CaptionText(post)
        CommentsSection(
            post = post,
            isLoadingMore = isLoadingMoreComments,
            scrollOffset = scrollState.value,
            onLoadMore = onLoadMoreComments,
        )
        Spacer(Modifier.height(22.dp))
    }
}

@Composable
private fun ViewerHeader(isVideo: Boolean, onBack: () -> Unit, onRefresh: () -> Unit) {
    val colors = LocalInstagramColors.current
    Column(modifier = Modifier.fillMaxWidth().background(colors.background)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = colors.textPrimary,
                    modifier = Modifier.size(23.dp),
                )
            }
            Text(
                text = stringResource(if (isVideo) R.string.video_preview else R.string.viewing_post),
                color = colors.textPrimary,
                style = TextStyle(
                    fontFamily = Inter,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.2.sp,
                ),
            )
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onRefresh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.refresh),
                    tint = colors.textPrimary,
                    modifier = Modifier.size(21.dp),
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
    }
}

@Composable
private fun MediaCanvas(
    post: ViewerPostUiModel,
    items: List<ViewerMediaItemUiModel>,
    pagerState: PagerState,
    onOpenMedia: (Int) -> Unit,
) {
    val colors = LocalInstagramColors.current
    val coroutineScope = rememberCoroutineScope()
    val hasVideo = items.any { it.videoUrl != null }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(if (hasVideo) 0.85f else 1f)
            .background(colors.shimmerBase),
    ) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            val item = items[page]
            Box(Modifier.fillMaxSize()) {
                PeekImage(
                    image = item.image,
                    contentDescription = item.contentDescription,
                    modifier = Modifier.fillMaxSize().clickable(
                        role = Role.Button,
                        onClick = { onOpenMedia(page) },
                    ),
                )
                if (item.videoUrl != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(64.dp)
                            .shadow(8.dp, CircleShape)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.62f))
                            .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                            .clickable(
                                role = Role.Button,
                                onClick = { onOpenMedia(page) },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.play_video),
                            tint = Color.White,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }
            }
        }

        post.mediaBadge?.let { badge ->
            if (items.size == 1 || badge == "CAROUSEL") {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                        .height(26.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.62f))
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (items[pagerState.currentPage].videoUrl != null) {
                        Icon(Icons.Rounded.Videocam, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                    }
                    Text(
                        text = badge,
                        color = Color.White,
                        style = TextStyle(fontFamily = Inter, fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }

        if (items.size > 1) {
            CarouselButton(
                icon = Icons.Rounded.ChevronLeft,
                contentDescription = stringResource(R.string.previous_media),
                enabled = pagerState.currentPage > 0,
                onClick = {
                    coroutineScope.launch {
                        pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                    }
                },
                modifier = Modifier.align(Alignment.CenterStart).padding(10.dp),
            )
            CarouselButton(
                icon = Icons.Rounded.ChevronRight,
                contentDescription = stringResource(R.string.next_media),
                enabled = pagerState.currentPage < items.lastIndex,
                onClick = {
                    coroutineScope.launch {
                        pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(items.lastIndex))
                    }
                },
                modifier = Modifier.align(Alignment.CenterEnd).padding(10.dp),
            )
            // Classic Instagram Top-Right Carousel Counter Pill (`1 / 3`)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.carousel_position, pagerState.currentPage + 1, items.size),
                    color = Color.White,
                    style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                )
            }
        } else {
            post.duration?.let { duration ->
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp)
                        .height(26.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = duration,
                        color = Color.White,
                        style = TextStyle(fontFamily = Inter, fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}

@Composable
private fun CarouselButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = if (enabled) 0.56f else 0.22f))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = if (enabled) 0.95f else 0.4f),
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun LoadingViewer(progress: Float, message: String, onBack: () -> Unit, onRefresh: () -> Unit) {
    val colors = LocalInstagramColors.current
    Column(Modifier.fillMaxSize().background(colors.background)) {
        LoadingHeader(onBack, onRefresh)
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(78.dp)
                    .clip(CircleShape)
                    .border(2.5.dp, InstagramStoryRingBrush, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    color = colors.accentBlue,
                    trackColor = colors.surfaceVariant,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(44.dp),
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.peeking_title),
                color = colors.textPrimary,
                style = TextStyle(fontFamily = Inter, fontSize = 20.sp, fontWeight = FontWeight.Bold),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.peeking_subtitle),
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
                style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp),
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            Spacer(Modifier.height(22.dp))
            LoadingProgressCard(progress, message)
        }
        LoadingFooter(onBack)
    }
}

@Composable
private fun LoadingHeader(onBack: () -> Unit, onRefresh: () -> Unit) {
    val colors = LocalInstagramColors.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        LoadingHeaderPill(onClick = onBack) {
            Icon(
                Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.back),
                tint = colors.textPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = "Vista",
            color = colors.textPrimary,
            style = TextStyle(fontFamily = Inter, fontSize = 16.sp, fontWeight = FontWeight.Bold),
        )
        LoadingHeaderPill(onClick = onRefresh) {
            Icon(
                Icons.Rounded.Refresh,
                contentDescription = stringResource(R.string.refresh),
                tint = colors.textPrimary,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun LoadingHeaderPill(onClick: () -> Unit, content: @Composable () -> Unit) {
    val colors = LocalInstagramColors.current
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(colors.surfaceVariant)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun LoadingProgressCard(progress: Float, message: String) {
    val colors = LocalInstagramColors.current
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(300),
        label = "loadingProgress",
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceVariant)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = stringResource(R.string.fetching_post_label),
                color = colors.textSecondary,
                style = TextStyle(fontFamily = Inter, fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
            )
            Text(
                text = "${(animatedProgress * 100).roundToInt()}%",
                color = colors.accentBlue,
                style = TextStyle(fontFamily = Inter, fontSize = 12.sp, fontWeight = FontWeight.Bold),
            )
        }
        Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(colors.divider)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(colors.accentBlue),
            )
        }
        if (message.isNotBlank()) {
            Text(
                text = message,
                color = colors.textSecondary,
                style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp),
            )
        }
    }
}

@Composable
private fun LoadingFooter(onBack: () -> Unit) {
    val colors = LocalInstagramColors.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.loading_hint),
            color = colors.textSecondary,
            style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp),
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceVariant)
                .clickable(role = Role.Button, onClick = onBack)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.Close, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(15.dp))
            Text(
                text = stringResource(R.string.cancel),
                color = colors.textPrimary,
                style = TextStyle(fontFamily = Inter, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            )
        }
    }
}

@Composable
private fun UnavailableViewer(url: String, onBack: () -> Unit) {
    val colors = LocalInstagramColors.current
    Column(Modifier.fillMaxSize().background(colors.background)) {
        UnsupportedHeader(onBack)
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(72.dp).clip(CircleShape).background(colors.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.LinkOff, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(32.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.unsupported_link_title),
                modifier = Modifier.fillMaxWidth(),
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
                style = TextStyle(fontFamily = Inter, fontSize = 20.sp, fontWeight = FontWeight.Bold),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.unsupported_link_description),
                modifier = Modifier.fillMaxWidth(),
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
                style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, lineHeight = 20.sp),
            )
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceVariant)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier.size(34.dp).clip(CircleShape).background(colors.background),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Link, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(16.dp))
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.link_source),
                        color = colors.textSecondary,
                        style = TextStyle(fontFamily = Inter, fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                    )
                    Text(
                        text = url,
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFamily = Inter, fontSize = 12.sp, lineHeight = 16.sp),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.accentBlue)
                    .clickable(role = Role.Button, onClick = onBack)
                    .padding(horizontal = 20.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.Home, contentDescription = null, tint = colors.onAccentBlue, modifier = Modifier.size(16.dp))
                Text(
                    text = stringResource(R.string.home),
                    color = colors.onAccentBlue,
                    style = TextStyle(fontFamily = Inter, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}

@Composable
private fun UnsupportedHeader(onBack: () -> Unit) {
    val colors = LocalInstagramColors.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        LoadingHeaderPill(onClick = onBack) {
            Icon(
                Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.back),
                tint = colors.textPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = "Vista",
            color = colors.textPrimary,
            style = TextStyle(fontFamily = Inter, fontSize = 16.sp, fontWeight = FontWeight.Bold),
        )
        Box(
            modifier = Modifier.size(38.dp).clip(CircleShape).background(colors.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.MoreHoriz,
                contentDescription = stringResource(R.string.more_options),
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

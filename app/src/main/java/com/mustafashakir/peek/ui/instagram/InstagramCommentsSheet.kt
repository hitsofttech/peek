package com.mustafashakir.peek.ui.instagram

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mustafashakir.peek.PeekApplication
import com.mustafashakir.peek.data.instagram.FeaturedReels
import com.mustafashakir.peek.data.instagram.PublishedFeed
import com.mustafashakir.peek.ui.model.CommentUiModel
import com.mustafashakir.peek.ui.model.ViewerPostUiModel
import com.mustafashakir.peek.ui.theme.InstagramDarkColors
import com.mustafashakir.peek.ui.theme.InstagramStoryRingBrush
import com.mustafashakir.peek.ui.theme.Inter
import com.mustafashakir.peek.ui.theme.LocalInstagramColors
import kotlin.math.absoluteValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private enum class CommentFilter(val label: String) {
    TOP("Top"),
    AUTHOR("Author"),
    WITH_REPLIES("With replies"),
}

private val QuickCommentEmojis = listOf("❤️", "🙌", "🔥", "👏", "😢", "😍", "😮", "😂")

private val CommentAvatarGradients = listOf(
    listOf(Color(0xFF405DE6), Color(0xFF833AB4)),
    listOf(Color(0xFFF58529), Color(0xFFDD2A7B)),
    listOf(Color(0xFF0095F6), Color(0xFF00C6FF)),
    listOf(Color(0xFF11998E), Color(0xFF38EF7D)),
    listOf(Color(0xFF667EEA), Color(0xFF764BA2)),
    listOf(Color(0xFFE1306C), Color(0xFFFD1D1D)),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InstagramCommentsSheet(
    url: String,
    darkSurface: Boolean = false,
    onDismiss: () -> Unit,
) {
    val activeColors = if (darkSurface) InstagramDarkColors else LocalInstagramColors.current
    val context = LocalContext.current
    val container = (context.applicationContext as? PeekApplication)?.container
    val uiStore = remember(context) { context.getSharedPreferences("vista_ui_state", 0) }
    var likedCommentIds by remember {
        mutableStateOf(uiStore.getStringSet("liked_comment_ids", emptySet()).orEmpty().toSet())
    }
    var post by remember(url) { mutableStateOf<ViewerPostUiModel?>(null) }
    var loading by remember(url) { mutableStateOf(container != null) }
    var failed by remember(url) { mutableStateOf(container == null) }
    var request by remember(url) { mutableIntStateOf(0) }
    var selectedFilter by remember(url) { mutableStateOf(CommentFilter.TOP) }
    val expandedReplies = remember(url) { mutableStateMapOf<String, Boolean>() }
    var reactionNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(reactionNotice) {
        if (reactionNotice != null) {
            delay(1_800)
            reactionNotice = null
        }
    }

    fun toggleCommentLike(commentKey: String) {
        likedCommentIds = if (commentKey in likedCommentIds) {
            likedCommentIds - commentKey
        } else {
            likedCommentIds + commentKey
        }
        uiStore.edit().putStringSet("liked_comment_ids", likedCommentIds).apply()
    }

    LaunchedEffect(url, request, container) {
        if (container == null) {
            loading = false
            failed = true
            return@LaunchedEffect
        }
        loading = true
        failed = false
        try {
            val result = if (post == null) container.openLink(url) else container.loadMoreComments(url)
            post = container.viewerUiMapper.map(result.getOrThrow())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Keep earlier pages visible while the reader retries the failed page.
            failed = true
        } finally {
            loading = false
        }
    }

    CompositionLocalProvider(LocalInstagramColors provides activeColors) {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = activeColors.surfaceElevated,
            contentColor = activeColors.textPrimary,
            dragHandle = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(activeColors.textTertiary.copy(alpha = 0.55f)),
                    )
                }
            },
        ) {
            val current = post
            val allComments = current?.comments.orEmpty()
            val filteredComments = remember(allComments, selectedFilter) {
                when (selectedFilter) {
                    CommentFilter.TOP -> allComments
                    CommentFilter.AUTHOR -> allComments.filter { it.isCreator }
                    CommentFilter.WITH_REPLIES -> allComments.filter { it.replies.isNotEmpty() }
                }
            }
            val displayCount = maxOf(current?.commentCount ?: 0, allComments.size)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.78f)
                    .navigationBarsPadding(),
            ) {
                // Authentic Instagram Android Centered Comments Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Comments",
                            color = activeColors.textPrimary,
                            style = TextStyle(
                                fontFamily = Inter,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        if (displayCount > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(activeColors.surfaceVariant)
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = displayCount.toString(),
                                    color = activeColors.textSecondary,
                                    style = TextStyle(
                                        fontFamily = Inter,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = onDismiss)
                            .semantics { contentDescription = "Close comments" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = activeColors.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = activeColors.divider)

                // Sort / filter chips when comments exist
                if (allComments.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(CommentFilter.entries) { filter ->
                            val selected = filter == selectedFilter
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (selected) activeColors.textPrimary else activeColors.surfaceVariant)
                                    .clickable(role = Role.Tab) { selectedFilter = filter }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = filter.label,
                                    color = if (selected) activeColors.background else activeColors.textPrimary,
                                    style = TextStyle(
                                        fontFamily = Inter,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                            }
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = activeColors.divider)
                }

                // Comment List / Loading Skeletons / Empty State
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (loading && current == null) {
                        items(4) { CommentSkeletonRow() }
                    } else if (filteredComments.isNotEmpty()) {
                        items(filteredComments, key = { it.id }) { comment ->
                            InstagramCommentItem(
                                comment = comment,
                                urlKey = url,
                                likedIds = likedCommentIds,
                                repliesExpanded = expandedReplies[comment.id] == true,
                                onToggleReplies = {
                                    expandedReplies[comment.id] = expandedReplies[comment.id] != true
                                },
                                onToggleLike = ::toggleCommentLike,
                                onReplyClick = {
                                    Toast.makeText(
                                        context,
                                        "Public read-only view — Vista does not sign in or post comments.",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                },
                            )
                        }
                    } else if (!loading && current != null) {
                        item(key = "empty_comments") {
                            CommentsEmptyState(
                                title = when {
                                    selectedFilter != CommentFilter.TOP && allComments.isNotEmpty() ->
                                        "No matching comments"
                                    displayCount > 0 -> "Comments restricted by Instagram"
                                    else -> "No public comments yet"
                                },
                                subtitle = when {
                                    selectedFilter != CommentFilter.TOP && allComments.isNotEmpty() ->
                                        "Try switching back to Top comments."
                                    FeaturedReels.supports(url) ->
                                        "This Wikimedia Commons featured reel does not include an Instagram comment thread."
                                    PublishedFeed.supports(url) ||
                                        current.authorName.removePrefix("@") == PublishedFeed.account ->
                                        "This public publisher feed does not expose comment text."
                                    displayCount > 0 ->
                                        "Instagram reported $displayCount comments, but limits reading them without signing in."
                                    else ->
                                        "When public comments are returned for a post or reel, they will appear here."
                                },
                                actionLabel = if (selectedFilter != CommentFilter.TOP && allComments.isNotEmpty()) {
                                    "Show all comments"
                                } else {
                                    null
                                },
                                onAction = { selectedFilter = CommentFilter.TOP },
                            )
                        }
                    }

                    if (failed || (loading && current != null) || current?.canLoadMoreComments == true) {
                        item(key = "comments_footer") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (failed && current == null) {
                                    CommentsEmptyState(
                                        title = "Couldn’t load comments",
                                        subtitle = "Instagram may have rate-limited or required login for this thread.",
                                        actionLabel = "Retry",
                                        onAction = { request++ },
                                    )
                                } else {
                                    if (failed) {
                                        Text(
                                            text = "Couldn’t load more comments.",
                                            color = activeColors.textSecondary,
                                            style = TextStyle(fontFamily = Inter, fontSize = 13.sp),
                                        )
                                    }
                                    if (loading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier
                                                .padding(vertical = 8.dp)
                                                .size(24.dp),
                                            color = activeColors.accentBlue,
                                            strokeWidth = 2.5.dp,
                                        )
                                    } else {
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(18.dp))
                                                .background(activeColors.surfaceVariant)
                                                .clickable(role = Role.Button) { request++ }
                                                .padding(horizontal = 16.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Refresh,
                                                contentDescription = null,
                                                tint = activeColors.accentBlue,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = if (failed) "Retry" else "View more comments",
                                                color = activeColors.accentBlue,
                                                style = TextStyle(
                                                    fontFamily = Inter,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Local emoji feedback toast pill
                AnimatedVisibility(
                    visible = reactionNotice != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(activeColors.surfaceVariant)
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = reactionNotice.orEmpty(),
                                color = activeColors.textPrimary,
                                style = TextStyle(fontFamily = Inter, fontSize = 12.sp, fontWeight = FontWeight.Medium),
                            )
                        }
                    }
                }

                // Authentic Android Instagram Bottom Emoji Strip + Read-Only Dock
                HorizontalDivider(thickness = 0.5.dp, color = activeColors.divider)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(activeColors.surfaceElevated)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    QuickCommentEmojis.forEach { emoji ->
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button) {
                                    reactionNotice = "Reacted locally $emoji · Stays on this device"
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = emoji, fontSize = 20.sp)
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(activeColors.surfaceElevated)
                        .padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(InstagramStoryRingBrush),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "V",
                            color = Color.White,
                            style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(CircleShape)
                            .border(0.8.dp, activeColors.divider, CircleShape)
                            .background(activeColors.background.copy(alpha = 0.6f))
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = activeColors.textSecondary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Public read-only · Heart likes stay local",
                            color = activeColors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InstagramCommentItem(
    comment: CommentUiModel,
    urlKey: String,
    likedIds: Set<String>,
    repliesExpanded: Boolean,
    onToggleReplies: () -> Unit,
    onToggleLike: (String) -> Unit,
    onReplyClick: () -> Unit,
) {
    val colors = LocalInstagramColors.current
    val commentKey = "$urlKey::${comment.id}"
    val isLiked = commentKey in likedIds

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        InstagramCommentSingleRow(
            comment = comment,
            isReply = false,
            isLiked = isLiked,
            onToggleLike = { onToggleLike(commentKey) },
            onReplyClick = onReplyClick,
        )

        if (comment.replies.isNotEmpty()) {
            val totalReplies = countNestedReplies(comment.replies)
            if (repliesExpanded) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    flattenReplies(comment.replies).forEach { reply ->
                        val replyKey = "$urlKey::${reply.id}"
                        InstagramCommentSingleRow(
                            comment = reply,
                            isReply = true,
                            isLiked = replyKey in likedIds,
                            onToggleLike = { onToggleLike(replyKey) },
                            onReplyClick = onReplyClick,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .padding(start = 46.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = onToggleReplies,
                    )
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(24.dp)
                        .height(1.dp)
                        .background(colors.textTertiary.copy(alpha = 0.55f)),
                )
                Text(
                    text = if (repliesExpanded) {
                        "Hide replies"
                    } else {
                        "View $totalReplies ${if (totalReplies == 1) "reply" else "replies"}"
                    },
                    color = colors.textSecondary,
                    style = TextStyle(fontFamily = Inter, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}

@Composable
private fun InstagramCommentSingleRow(
    comment: CommentUiModel,
    isReply: Boolean,
    isLiked: Boolean,
    onToggleLike: () -> Unit,
    onReplyClick: () -> Unit,
) {
    val colors = LocalInstagramColors.current
    val avatarSize = if (isReply) 26.dp else 36.dp
    val palette = CommentAvatarGradients[comment.author.hashCode().absoluteValue % CommentAvatarGradients.size]
    val heartScale by animateFloatAsState(
        targetValue = if (isLiked) 1.18f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "commentHeartScale",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (isReply) 46.dp else 0.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(avatarSize)
                .clip(CircleShape)
                .then(
                    if (comment.isCreator) {
                        Modifier.border(1.5.dp, InstagramStoryRingBrush, CircleShape).padding(2.dp).clip(CircleShape)
                    } else {
                        Modifier
                    },
                )
                .background(Brush.linearGradient(palette)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = comment.initial.ifBlank { comment.author.firstOrNull()?.uppercaseChar()?.toString() ?: "U" },
                color = Color.White,
                style = TextStyle(
                    fontFamily = Inter,
                    fontSize = if (isReply) 10.sp else 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = comment.author,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                )
                if (comment.isCreator) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(colors.accentBlueContainer)
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = "Author",
                            color = colors.accentBlue,
                            style = TextStyle(fontFamily = Inter, fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
                if (comment.age.isNotBlank()) {
                    Text(
                        text = comment.age,
                        color = colors.textSecondary,
                        style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp),
                    )
                }
            }
            Text(
                text = comment.body,
                color = colors.textPrimary,
                style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, lineHeight = 18.5.sp),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(top = 2.dp),
            ) {
                Text(
                    text = "Reply",
                    color = colors.textSecondary,
                    style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = onReplyClick,
                    ),
                )
                if (isLiked) {
                    Text(
                        text = "Liked locally",
                        color = colors.textSecondary,
                        style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .padding(top = 6.dp)
                .width(30.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onToggleLike,
                )
                .semantics { contentDescription = if (isLiked) "Unlike comment" else "Like comment" },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            IgHeartIcon(
                liked = isLiked,
                tint = colors.textSecondary,
                likedTint = colors.likeRed,
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer {
                        scaleX = heartScale
                        scaleY = heartScale
                    },
            )
            if (isLiked) {
                Text(
                    text = "1",
                    color = colors.textSecondary,
                    style = TextStyle(fontFamily = Inter, fontSize = 10.5.sp, fontWeight = FontWeight.Medium),
                )
            }
        }
    }
}

@Composable
private fun CommentsEmptyState(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = LocalInstagramColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(colors.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.ChatBubbleOutline,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(26.dp),
            )
        }
        Text(
            text = title,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
            style = TextStyle(fontFamily = Inter, fontSize = 15.5.sp, fontWeight = FontWeight.Bold),
        )
        Text(
            text = subtitle,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
            style = TextStyle(fontFamily = Inter, fontSize = 13.sp, lineHeight = 18.5.sp),
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.accentBlue)
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 18.dp, vertical = 9.dp),
            ) {
                Text(
                    text = actionLabel,
                    color = colors.onAccentBlue,
                    style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}

@Composable
private fun CommentSkeletonRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        ShimmerBox(Modifier.size(36.dp), CircleShape)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ShimmerBox(Modifier.width(120.dp).height(11.dp), RoundedCornerShape(4.dp))
            ShimmerBox(Modifier.fillMaxWidth(0.9f).height(12.dp), RoundedCornerShape(4.dp))
            ShimmerBox(Modifier.fillMaxWidth(0.55f).height(11.dp), RoundedCornerShape(4.dp))
        }
        ShimmerBox(Modifier.size(16.dp), CircleShape)
    }
}

private fun countNestedReplies(replies: List<CommentUiModel>): Int =
    replies.sumOf { 1 + countNestedReplies(it.replies) }

private fun flattenReplies(replies: List<CommentUiModel>): List<CommentUiModel> = buildList {
    for (reply in replies) {
        add(reply)
        addAll(flattenReplies(reply.replies))
    }
}

package com.mustafashakir.peek.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import kotlin.math.absoluteValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mustafashakir.peek.R
import com.mustafashakir.peek.ui.model.CommentUiModel
import com.mustafashakir.peek.ui.model.UiImage
import com.mustafashakir.peek.ui.model.ViewerPostUiModel
import com.mustafashakir.peek.ui.theme.InstagramStoryRingBrush
import com.mustafashakir.peek.ui.theme.Inter
import com.mustafashakir.peek.ui.theme.LocalInstagramColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AuthorByline(
    post: ViewerPostUiModel,
    onCopyLink: suspend () -> Unit,
    onCopyMedia: suspend () -> Unit,
    onDownload: suspend () -> Unit,
    onShare: suspend () -> Unit,
    modifier: Modifier = Modifier,
    canCopyMedia: Boolean = true,
) {
    val colors = LocalInstagramColors.current
    var expanded by remember { mutableStateOf(false) }
    val initial = post.authorName.removePrefix("@").firstOrNull()?.uppercaseChar()?.toString() ?: "V"

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, InstagramStoryRingBrush, CircleShape)
                    .padding(3.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF405DE6), Color(0xFFDD2A7B)))),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initial,
                    color = Color.White,
                    style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                )
                post.authorAvatarUrl?.takeIf { it.isNotBlank() }?.let { avatarUrl ->
                    PeekImage(
                        image = UiImage.Url(avatarUrl),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = post.authorName,
                    color = colors.textPrimary,
                    style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                )
                Text(
                    text = post.authorMetadata,
                    color = colors.textSecondary,
                    style = TextStyle(fontFamily = Inter, fontSize = 11.sp, fontWeight = FontWeight.Medium),
                )
            }
            EllipsisToggleButton(expanded = expanded, onToggle = { expanded = !expanded })
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(animationSpec = tween(220)) + fadeIn(animationSpec = tween(180)),
            exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(animationSpec = tween(120)),
        ) {
            UtilityActionsRow(
                onCopyLink = onCopyLink,
                onCopyMedia = onCopyMedia,
                onDownload = onDownload,
                onShare = onShare,
                canCopyMedia = canCopyMedia,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun EllipsisToggleButton(expanded: Boolean, onToggle: () -> Unit) {
    val colors = LocalInstagramColors.current
    val backgroundColor by animateColorAsState(
        if (expanded) colors.accentBlue else Color.Transparent,
        label = "ellipsisBackground",
    )
    val iconTint by animateColorAsState(
        if (expanded) colors.onAccentBlue else colors.textPrimary,
        label = "ellipsisTint",
    )
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(backgroundColor)
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.media_options),
                onClick = onToggle,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Rounded.MoreVert,
            contentDescription = stringResource(R.string.media_options),
            tint = iconTint,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun UtilityActionsRow(
    onCopyLink: suspend () -> Unit,
    onCopyMedia: suspend () -> Unit,
    onDownload: suspend () -> Unit,
    onShare: suspend () -> Unit,
    canCopyMedia: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalInstagramColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceVariant)
            .border(0.5.dp, colors.divider, RoundedCornerShape(12.dp))
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        UtilityActionButton(Icons.Rounded.Link, stringResource(R.string.copy_link), onCopyLink, Modifier.weight(1f))
        if (canCopyMedia) {
            UtilityActionButton(Icons.Rounded.ContentCopy, stringResource(R.string.copy_media), onCopyMedia, Modifier.weight(1f))
        }
        UtilityActionButton(Icons.Rounded.Download, stringResource(R.string.download), onDownload, Modifier.weight(1f))
        UtilityActionButton(Icons.AutoMirrored.Rounded.Send, stringResource(R.string.share), onShare, Modifier.weight(1f))
    }
}

@Composable
private fun UtilityActionButton(
    icon: ImageVector,
    label: String,
    onClick: suspend () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalInstagramColors.current
    var activated by remember { mutableStateOf(false) }
    var processing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val backgroundColor by animateColorAsState(
        if (activated) colors.accentBlue else colors.background,
        label = "actionBackground",
    )
    val contentColor by animateColorAsState(
        if (activated) colors.onAccentBlue else colors.textPrimary,
        label = "actionContent",
    )
    val scale by animateFloatAsState(if (activated) 0.96f else 1f, label = "actionScale")
    Column(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .clickable(enabled = !processing, role = Role.Button, onClick = {
                activated = true
                processing = true
                scope.launch {
                    try {
                        onClick()
                    } finally {
                        processing = false
                        delay(120)
                        activated = false
                    }
                }
            }),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(17.dp))
        Text(
            text = label,
            color = contentColor,
            style = TextStyle(fontFamily = Inter, fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
        )
        AnimatedVisibility(
            visible = processing,
            enter = fadeIn(animationSpec = tween(120)),
            exit = fadeOut(animationSpec = tween(120)),
        ) {
            LinearProgressIndicator(
                modifier = Modifier.padding(top = 4.dp).width(24.dp).height(2.dp).clip(RoundedCornerShape(999.dp)),
                color = contentColor,
                trackColor = contentColor.copy(alpha = 0.22f),
                strokeCap = StrokeCap.Round,
            )
        }
    }
}

@Composable
fun CaptionText(post: ViewerPostUiModel) {
    val colors = LocalInstagramColors.current
    val annotated = buildAnnotatedString {
        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = colors.textPrimary)) {
            append(post.authorName)
        }
        append("  ")
        withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = colors.textPrimary)) {
            append(post.title)
        }
    }
    Text(
        text = annotated,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
        style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, lineHeight = 19.sp),
    )
}

@Composable
fun CommentsSection(
    post: ViewerPostUiModel,
    isLoadingMore: Boolean,
    scrollOffset: Int,
    onLoadMore: () -> Unit,
) {
    val colors = LocalInstagramColors.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.thread),
                color = colors.textPrimary,
                style = TextStyle(fontFamily = Inter, fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            )
            Text(
                text = if (post.commentCount > 0 || post.comments.isNotEmpty()) {
                    stringResource(R.string.comments_count, maxOf(post.commentCount, post.comments.size))
                } else {
                    ""
                },
                color = colors.textSecondary,
                style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
            )
        }
        if (post.comments.isEmpty() && !post.canLoadMoreComments) {
            Text(
                text = "No public comments available.",
                color = colors.textSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 14.dp),
            )
        }
        post.comments.forEachIndexed { index, comment ->
            CommentThread(comment, accentLine = index == 0)
        }
        if (post.canLoadMoreComments) {
            CommentPaginationSentinel(
                isLoading = isLoadingMore,
                scrollOffset = scrollOffset,
                onLoadMore = onLoadMore,
            )
        }
    }
}

@Composable
private fun CommentPaginationSentinel(
    isLoading: Boolean,
    scrollOffset: Int,
    onLoadMore: () -> Unit,
) {
    val colors = LocalInstagramColors.current
    val rootView = LocalView.current
    var lastRequestedScrollOffset by remember { mutableIntStateOf(-1) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .onGloballyPositioned { coordinates ->
                val visible = coordinates.boundsInWindow().top < rootView.height
                if (scrollOffset > lastRequestedScrollOffset && visible && !isLoading) {
                    lastRequestedScrollOffset = scrollOffset
                    onLoadMore()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (isLoading) "Loading more comments…" else "Scroll for more comments",
            color = colors.textSecondary,
            style = TextStyle(fontFamily = Inter, fontSize = 12.sp, fontWeight = FontWeight.Medium),
        )
    }
}

private val ThreadAvatarGradients = listOf(
    listOf(Color(0xFF405DE6), Color(0xFF833AB4)),
    listOf(Color(0xFFF58529), Color(0xFFDD2A7B)),
    listOf(Color(0xFF0095F6), Color(0xFF00C6FF)),
    listOf(Color(0xFF11998E), Color(0xFF38EF7D)),
    listOf(Color(0xFF667EEA), Color(0xFF764BA2)),
)

@Composable
fun CommentThread(comment: CommentUiModel, accentLine: Boolean) {
    val colors = LocalInstagramColors.current
    var expanded by remember(comment.id) { mutableStateOf(comment.replies.size <= 1) }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CommentRow(comment, isReply = false)
        if (comment.replies.isNotEmpty()) {
            if (expanded) {
                comment.replies.forEach { CommentReply(it) }
            }
            if (comment.replies.size > 1) {
                Row(
                    modifier = Modifier
                        .padding(start = 44.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                        ) { expanded = !expanded },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(22.dp)
                            .height(1.dp)
                            .background(colors.textTertiary.copy(alpha = 0.55f)),
                    )
                    Text(
                        text = if (expanded) "Hide replies" else "View ${comment.replies.size} replies",
                        color = colors.textSecondary,
                        style = TextStyle(fontFamily = Inter, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}

@Composable
private fun CommentReply(comment: CommentUiModel) {
    CommentRow(comment, isReply = true)
    comment.replies.forEach { CommentReply(it) }
}

@Composable
fun CommentRow(comment: CommentUiModel, isReply: Boolean) {
    val colors = LocalInstagramColors.current
    var liked by remember(comment.id) { mutableStateOf(false) }
    val palette = ThreadAvatarGradients[comment.author.hashCode().absoluteValue % ThreadAvatarGradients.size]
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (isReply) 42.dp else 0.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(if (isReply) 26.dp else 34.dp)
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
                    fontSize = if (isReply) 10.sp else 12.5.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = comment.author,
                    color = colors.textPrimary,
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
                Text(
                    text = comment.age,
                    color = colors.textSecondary,
                    style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp),
                )
            }
            Text(
                text = comment.body,
                modifier = Modifier.fillMaxWidth(),
                color = colors.textPrimary,
                style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, lineHeight = 18.5.sp),
            )
        }
        Column(
            modifier = Modifier
                .padding(top = 4.dp)
                .width(26.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                ) { liked = !liked },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = if (liked) "Unlike comment" else "Like comment",
                tint = if (liked) colors.likeRed else colors.textSecondary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

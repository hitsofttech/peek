package com.mustafashakir.peek.ui.facebook

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.mustafashakir.peek.data.facebook.FacebookPublicPageProfile
import com.mustafashakir.peek.data.facebook.FacebookPublicPost
import com.mustafashakir.peek.data.facebook.FacebookReaction
import com.mustafashakir.peek.ui.instagram.ShimmerBox
import com.mustafashakir.peek.ui.theme.Inter
import com.mustafashakir.peek.ui.theme.LocalInstagramColors
import kotlin.math.absoluteValue

@Immutable
internal data class FacebookPalette(
    val isDark: Boolean,
    val metaBlue: Color,
    val wordmarkColor: Color,
    val surface: Color,
    val canvas: Color,
    val pillBg: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val divider: Color,
    val blueTintBg: Color,
    val reactionLove: Color = Color(0xFFF33E58),
    val reactionWarm: Color = Color(0xFFF7B125),
)

@Composable
internal fun rememberFacebookPalette(): FacebookPalette {
    val isDark = LocalInstagramColors.current.isDark
    return remember(isDark) {
        if (isDark) {
            FacebookPalette(
                isDark = true,
                metaBlue = Color(0xFF2D88FF),
                wordmarkColor = Color(0xFFFFFFFF),
                surface = Color(0xFF242526),
                canvas = Color(0xFF18191A),
                pillBg = Color(0xFF3A3B3C),
                textPrimary = Color(0xFFE4E6EB),
                textSecondary = Color(0xFFB0B3B8),
                divider = Color(0xFF3E4042),
                blueTintBg = Color(0xFF263951),
            )
        } else {
            FacebookPalette(
                isDark = false,
                metaBlue = Color(0xFF0866FF),
                wordmarkColor = Color(0xFF0866FF),
                surface = Color(0xFFFFFFFF),
                canvas = Color(0xFFF0F2F5),
                pillBg = Color(0xFFE4E6EB),
                textPrimary = Color(0xFF050505),
                textSecondary = Color(0xFF65676B),
                divider = Color(0xFFCED0D4),
                blueTintBg = Color(0xFFE7F3FF),
            )
        }
    }
}

private val FbAvatarPalettes = listOf(
    listOf(Color(0xFF0866FF), Color(0xFF00A3FF)),
    listOf(Color(0xFF1877F2), Color(0xFF42B72A)),
    listOf(Color(0xFF6C5CE7), Color(0xFF0984E3)),
    listOf(Color(0xFFE17055), Color(0xFFD63031)),
    listOf(Color(0xFF00B894), Color(0xFF00CEC9)),
)

@Composable
internal fun FacebookAvatar(
    name: String,
    avatarUrl: String?,
    size: Dp,
    palette: FacebookPalette,
    ringBlue: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = FbAvatarPalettes[name.hashCode().absoluteValue % FbAvatarPalettes.size]
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "F"
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .then(
                if (ringBlue) {
                    Modifier.border(2.5.dp, palette.metaBlue, CircleShape).padding(2.5.dp).clip(CircleShape)
                } else {
                    Modifier.border(0.6.dp, palette.divider, CircleShape)
                },
            )
            .background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initial,
            color = Color.White,
            style = TextStyle(fontFamily = Inter, fontSize = (size.value * 0.38f).sp, fontWeight = FontWeight.Bold),
        )
        if (!avatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
internal fun FacebookStoriesCarousel(
    pages: List<FacebookPublicPageProfile>,
    palette: FacebookPalette,
    onOpenPage: (FacebookPublicPageProfile) -> Unit,
    onOpenSearch: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surface)
            .padding(vertical = 10.dp),
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Iconic first card: Open any Public Page (replaces "Create story")
            item(key = "fb_open_page_card") {
                Column(
                    modifier = Modifier
                        .width(106.dp)
                        .height(176.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(0.6.dp, palette.divider, RoundedCornerShape(12.dp))
                        .background(palette.canvas)
                        .clickable(role = Role.Button, onClick = onOpenSearch),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1.25f)
                            .background(
                                Brush.linearGradient(
                                    listOf(palette.metaBlue, Color(0xFF00A3FF)),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.75f)
                            .background(palette.surface)
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Text(
                            text = "Open page\nor URL",
                            color = palette.textPrimary,
                            maxLines = 2,
                            style = TextStyle(
                                fontFamily = Inter,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 15.sp,
                            ),
                        )
                    }
                }
            }

            items(pages, key = { "fb_story_${it.handle}" }) { page ->
                Box(
                    modifier = Modifier
                        .width(106.dp)
                        .height(176.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(0.6.dp, palette.divider, RoundedCornerShape(12.dp))
                        .background(palette.pillBg)
                        .clickable(role = Role.Button) { onOpenPage(page) },
                ) {
                    val cover = page.coverUrl.ifBlank { page.avatarUrl }
                    if (cover.isNotBlank()) {
                        AsyncImage(
                            model = cover,
                            contentDescription = page.displayName,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        FbAvatarPalettes[page.handle.hashCode().absoluteValue % FbAvatarPalettes.size],
                                    ),
                                ),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.22f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.78f),
                                    ),
                                ),
                            ),
                    )
                    FacebookAvatar(
                        name = page.displayName,
                        avatarUrl = page.avatarUrl,
                        size = 38.dp,
                        palette = palette,
                        ringBlue = true,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                    )
                    Text(
                        text = page.displayName,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(
                            fontFamily = Inter,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 15.sp,
                        ),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FacebookPostCard(
    post: FacebookPublicPost,
    palette: FacebookPalette,
    isFollowing: Boolean,
    reaction: FacebookReaction?,
    isSaved: Boolean,
    onOpenPage: () -> Unit,
    onToggleFollow: () -> Unit,
    onSetReaction: (FacebookReaction?) -> Unit,
    onToggleSave: () -> Unit,
    onOpenDetails: () -> Unit,
    onPlay: () -> Unit,
    onOpenWeb: () -> Unit,
    onShare: () -> Unit,
    onDownloadVideo: (() -> Unit)? = null,
) {
    var expanded by remember(post.id) { mutableStateOf(false) }
    var showReactionTray by remember(post.id) { mutableStateOf(false) }
    BackHandler(enabled = showReactionTray) { showReactionTray = false }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surface),
    ) {
        // Post Header (Authentic Facebook Android 40dp Avatar + Page + Globe + Follow + More)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FacebookAvatar(
                name = post.pageName,
                avatarUrl = post.pageAvatarUrl,
                size = 40.dp,
                palette = palette,
                modifier = Modifier.clickable(role = Role.Button, onClick = onOpenPage),
            )
            Spacer(Modifier.width(10.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOpenPage,
                    ),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = post.pageName,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFamily = Inter, fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
                    )
                    if (post.verified) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Verified public page",
                            tint = palette.metaBlue,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    if (!isFollowing && post.pageHandle.isNotBlank()) {
                        Text(
                            text = "·",
                            color = palette.textSecondary,
                            style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "Follow",
                            color = palette.metaBlue,
                            style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.clickable(role = Role.Button, onClick = onToggleFollow),
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "${post.publicationTime} · ${post.sourceBadge}",
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFamily = Inter, fontSize = 12.sp),
                    )
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = "Public",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onToggleSave)
                    .semantics { contentDescription = if (isSaved) "Remove bookmark" else "Save post" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = null,
                    tint = if (isSaved) palette.metaBlue else palette.textSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onOpenDetails)
                    .semantics { contentDescription = "Post details" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        // Post Body Text
        if (post.body.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Text(
                    text = post.body,
                    color = palette.textPrimary,
                    maxLines = if (expanded) Int.MAX_VALUE else 4,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = Inter, fontSize = 14.5.sp, lineHeight = 20.sp),
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { expanded = !expanded },
                )
                if (!expanded && post.body.length > 150) {
                    Text(
                        text = "See more",
                        color = palette.textSecondary,
                        style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { expanded = true },
                    )
                }
            }
        }

        // Edge-to-Edge Media Container
        if (post.imageUrl.isNotBlank() || post.videoUrl.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (post.videoUrl.isNotBlank()) 16f / 10f else 1.25f)
                    .background(palette.pillBg)
                    .clickable(role = Role.Button, onClick = if (post.videoUrl.isNotBlank()) onPlay else onOpenDetails),
                contentAlignment = Alignment.Center,
            ) {
                ShimmerBox(Modifier.fillMaxSize())
                AsyncImage(
                    model = post.imageUrl,
                    contentDescription = post.title.ifBlank { post.pageName },
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                if (post.videoUrl.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.62f))
                            .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play video",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                    if (onDownloadVideo != null) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.Black.copy(alpha = 0.68f))
                                .clickable(role = Role.Button, onClick = onDownloadVideo)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Download",
                                color = Color.White,
                                style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                            )
                        }
                    }
                }
            }
        }

        // Floating Facebook 7-Emoji Reaction Picker Tray
        AnimatedVisibility(
            visible = showReactionTray,
            enter = scaleIn(initialScale = 0.85f) + fadeIn(),
            exit = scaleOut(targetScale = 0.9f) + fadeOut(),
        ) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .shadow(6.dp, CircleShape)
                    .clip(CircleShape)
                    .background(palette.surface)
                    .border(0.8.dp, palette.divider, CircleShape)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FacebookReaction.entries.forEach { rx ->
                    val selected = reaction == rx
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (selected) palette.blueTintBg else Color.Transparent)
                            .clickable(role = Role.Button) {
                                onSetReaction(if (selected) null else rx)
                                showReactionTray = false
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(text = rx.emoji, fontSize = 21.sp)
                    }
                }
            }
        }

        // Reaction Summary Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { showReactionTray = !showReactionTray },
            ) {
                Box(
                    modifier = Modifier
                        .size(19.dp)
                        .clip(CircleShape)
                        .background(
                            when (reaction) {
                                FacebookReaction.LOVE -> palette.reactionLove
                                FacebookReaction.HAHA, FacebookReaction.CARE, FacebookReaction.WOW, FacebookReaction.SAD -> palette.reactionWarm
                                else -> palette.metaBlue
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (reaction != null) {
                        Text(text = reaction.emoji, fontSize = 11.sp)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.ThumbUp,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(11.dp),
                        )
                    }
                }
                Text(
                    text = if (reaction != null) {
                        "You reacted (${reaction.label}) · Local"
                    } else {
                        "Hold Like for reactions"
                    },
                    color = palette.textSecondary,
                    style = TextStyle(fontFamily = Inter, fontSize = 12.sp),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(role = Role.Button, onClick = onOpenWeb)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.OpenInBrowser,
                    contentDescription = null,
                    tint = palette.metaBlue,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "FB Web",
                    color = palette.metaBlue,
                    style = TextStyle(fontFamily = Inter, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                )
            }
        }

        HorizontalDivider(
            thickness = 0.6.dp,
            color = palette.divider,
            modifier = Modifier.padding(horizontal = 12.dp),
        )

        // Authentic 3-Button Facebook Action Row: Like / Details / Share
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val activeReactionColor = when (reaction) {
                FacebookReaction.LOVE -> palette.reactionLove
                FacebookReaction.CARE, FacebookReaction.HAHA, FacebookReaction.WOW, FacebookReaction.SAD -> palette.reactionWarm
                FacebookReaction.ANGRY -> Color(0xFFE9710F)
                FacebookReaction.LIKE -> palette.metaBlue
                null -> palette.textSecondary
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .combinedClickable(
                        onClick = {
                            if (showReactionTray) {
                                showReactionTray = false
                            } else {
                                onSetReaction(if (reaction == null) FacebookReaction.LIKE else null)
                            }
                        },
                        onLongClick = { showReactionTray = true },
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (reaction != null && reaction != FacebookReaction.LIKE) {
                    Text(text = reaction.emoji, fontSize = 17.sp)
                } else {
                    Icon(
                        imageVector = if (reaction == FacebookReaction.LIKE) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
                        contentDescription = null,
                        tint = activeReactionColor,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = reaction?.label ?: "Like",
                    color = activeReactionColor,
                    style = TextStyle(
                        fontFamily = Inter,
                        fontSize = 13.sp,
                        fontWeight = if (reaction != null) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(role = Role.Button, onClick = onOpenDetails),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Details",
                    color = palette.textSecondary,
                    style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(role = Role.Button, onClick = onShare),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Share",
                    color = palette.textSecondary,
                    style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}

@Composable
internal fun FacebookPostSkeleton(palette: FacebookPalette) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surface)
            .padding(vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ShimmerBox(Modifier.size(40.dp), CircleShape)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ShimmerBox(Modifier.width(136.dp).height(12.dp), RoundedCornerShape(4.dp))
                ShimmerBox(Modifier.width(88.dp).height(10.dp), RoundedCornerShape(4.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ShimmerBox(Modifier.fillMaxWidth(0.92f).height(12.dp), RoundedCornerShape(4.dp))
            ShimmerBox(Modifier.fillMaxWidth(0.68f).height(12.dp), RoundedCornerShape(4.dp))
        }
        Spacer(Modifier.height(10.dp))
        ShimmerBox(Modifier.fillMaxWidth().aspectRatio(1.35f))
    }
}

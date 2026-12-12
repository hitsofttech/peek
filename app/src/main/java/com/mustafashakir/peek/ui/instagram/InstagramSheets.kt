package com.mustafashakir.peek.ui.instagram

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import com.mustafashakir.peek.data.media.DownloadScope
import com.mustafashakir.peek.data.media.MediaDownloadPolicy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.mustafashakir.peek.data.instagram.FeedItem
import com.mustafashakir.peek.data.instagram.Profile
import com.mustafashakir.peek.data.instagram.PublicFeed
import com.mustafashakir.peek.data.instagram.PublishedFeed
import com.mustafashakir.peek.domain.model.MediaLocation
import com.mustafashakir.peek.domain.model.RecentContent
import com.mustafashakir.peek.ui.theme.Inter
import com.mustafashakir.peek.ui.theme.LocalInstagramColors
import com.mustafashakir.peek.ui.theme.LocalSetThemeMode
import com.mustafashakir.peek.ui.theme.LocalThemeMode
import com.mustafashakir.peek.ui.theme.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PeekLinkBottomSheet(
    recents: List<RecentContent>,
    suggestions: List<String>,
    onDismiss: () -> Unit,
    onPasteFromClipboard: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenDiscoveryBrowser: ((String) -> Unit)? = null,
) {
    val colors = LocalInstagramColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var input by remember { mutableStateOf("") }

    var invalid by remember { mutableStateOf(false) }
    fun submitInput() {
        val trimmed = input.trim()
        if (trimmed.isBlank()) return
        val target = when {
            com.mustafashakir.peek.ui.navigation.socialDestination(trimmed) != null -> trimmed
            else -> {
                val handle = trimmed.removePrefix("@").lowercase()
                if (PublicFeed.handle.matches(handle)) "https://www.instagram.com/$handle/" else null
            }
        }
        invalid = target == null
        if (target != null) {
            onDismiss()
            onOpenUrl(target)
        } else if (onOpenDiscoveryBrowser != null) {
            onDismiss()
            onOpenDiscoveryBrowser(trimmed)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceElevated,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Open Instagram or Facebook",
                color = colors.textPrimary,
                style = TextStyle(fontFamily = Inter, fontSize = 18.sp, fontWeight = FontWeight.Bold),
            )

            if (invalid) Text("Enter an Instagram username or a valid Instagram or Facebook link.", color = colors.textSecondary)
            // One-tap Clipboard CTA
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.accentBlue)
                    .clickable(role = Role.Button) {
                        onDismiss()
                        onPasteFromClipboard()
                    }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentPaste,
                    contentDescription = null,
                    tint = colors.onAccentBlue,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Paste from clipboard",
                    color = colors.onAccentBlue,
                    style = TextStyle(fontFamily = Inter, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                )
            }

            if (onOpenDiscoveryBrowser != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceVariant)
                        .clickable(role = Role.Button) {
                            val seed = input.trim()
                            onDismiss()
                            onOpenDiscoveryBrowser(seed)
                        }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = colors.accentBlue,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Browse Web Search & Import Reels / Accounts",
                        color = colors.accentBlue,
                        style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                    )
                }
            }

            // Direct URL or @username input
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceVariant)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (input.isEmpty()) {
                            Text(
                                text = "Paste URL or enter @username",
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(fontFamily = Inter, fontSize = 14.sp),
                            )
                        }
                        BasicTextField(
                            value = input,
                            onValueChange = { input = it; invalid = false },
                            singleLine = true,
                            textStyle = TextStyle(fontFamily = Inter, fontSize = 14.sp, color = colors.textPrimary),
                            cursorBrush = SolidColor(colors.accentBlue),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { submitInput() }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .height(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (input.isNotBlank()) colors.textPrimary else colors.surfaceVariant)
                        .clickable(enabled = input.isNotBlank(), role = Role.Button, onClick = ::submitInput)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Open",
                        color = if (input.isNotBlank()) colors.background else colors.textSecondary,
                        style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                    )
                }
            }

            // Starter account shortcuts
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Quick public accounts",
                    color = colors.textSecondary,
                    style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(suggestions) { handle ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.surfaceVariant)
                                .clickable(role = Role.Button) {
                                    onDismiss()
                                    onOpenUrl("https://www.instagram.com/$handle/")
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = "@$handle",
                                color = colors.textPrimary,
                                style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                            )
                        }
                    }
                }
            }

            // Recent links history
            if (recents.isNotEmpty()) {
                HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                Text(
                    text = "Recently peeked",
                    color = colors.textSecondary,
                    style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                )
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(recents.take(8), key = { it.recentLink.url }) { recent ->
                        val title = recent.content?.title?.takeIf { it.isNotBlank() } ?: recent.recentLink.url
                        val thumb = (recent.content?.thumbnail as? MediaLocation.Remote)?.url
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(role = Role.Button) {
                                    onDismiss()
                                    onOpenUrl(recent.recentLink.url)
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.surfaceVariant),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!thumb.isNullOrBlank()) {
                                    AsyncImage(
                                        model = thumb,
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxWidth(),
                                        contentScale = ContentScale.Crop,
                                    )
                                } else {
                                    Icon(Icons.Rounded.Link, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, fontWeight = FontWeight.Medium),
                                )
                                Text(
                                    text = recent.recentLink.url,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PostOptionsBottomSheet(
    entry: Pair<Profile, FeedItem>,
    isFollowing: Boolean,
    isSaved: Boolean,
    onDismiss: () -> Unit,
    onToggleSave: () -> Unit,
    onCopyLink: () -> Unit,
    onShare: () -> Unit,
    onOpenViewer: () -> Unit,
    onToggleFollow: () -> Unit,
    onOpenProfile: () -> Unit,
    onDownload: (() -> Unit)? = null,
) {
    val colors = LocalInstagramColors.current
    val (author, post) = entry
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceElevated,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            // Authentic Instagram Android Top Circular Action Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                CircleSheetAction(
                    label = if (isSaved) "Saved" else "Save",
                    onClick = {
                        onToggleSave()
                        onDismiss()
                    },
                ) {
                    IgBookmarkIcon(saved = isSaved, tint = colors.textPrimary, modifier = Modifier.size(22.dp))
                }
                if (onDownload != null) {
                    CircleSheetAction(
                        label = "Download",
                        onClick = {
                            onDismiss()
                            onDownload()
                        },
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(22.dp))
                    }
                }
                CircleSheetAction(
                    label = "Copy link",
                    onClick = {
                        onCopyLink()
                        onDismiss()
                    },
                ) {
                    Icon(Icons.Rounded.Link, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(22.dp))
                }
                CircleSheetAction(
                    label = "Share",
                    onClick = {
                        onShare()
                        onDismiss()
                    },
                ) {
                    IgSharePlaneIcon(tint = colors.textPrimary, modifier = Modifier.size(22.dp))
                }
                CircleSheetAction(
                    label = "Viewer",
                    onClick = {
                        onDismiss()
                        onOpenViewer()
                    },
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(22.dp))
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = colors.divider, modifier = Modifier.padding(vertical = 8.dp))

            if (onDownload != null) {
                SheetMenuRow(
                    icon = Icons.Rounded.Download,
                    label = if (post.reel) "Download selected Reel" else "Download selected post",
                    subtitle = "Downloads only when allowed by your download preferences",
                    onClick = {
                        onDismiss()
                        onDownload()
                    },
                )
            }
            SheetMenuRow(
                icon = if (isFollowing) Icons.Rounded.PersonRemove else Icons.Rounded.PersonAdd,
                label = if (isFollowing) "Unfollow @${author.name}" else "Follow @${author.name}",
                onClick = {
                    onToggleFollow()
                    onDismiss()
                },
            )
            SheetMenuRow(
                icon = Icons.Rounded.Person,
                label = "About @${author.name}",
                onClick = {
                    onDismiss()
                    onOpenProfile()
                },
            )
        }
    }
}

@Composable
private fun CircleSheetAction(
    label: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    val colors = LocalInstagramColors.current
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .border(1.dp, colors.divider, CircleShape)
                .background(colors.background),
            contentAlignment = Alignment.Center,
        ) {
            icon()
        }
        Text(
            text = label,
            color = colors.textPrimary,
            style = TextStyle(fontFamily = Inter, fontSize = 12.sp, fontWeight = FontWeight.Medium),
        )
    }
}

@Composable
private fun SheetMenuRow(
    icon: ImageVector,
    label: String,
    tint: Color = LocalInstagramColors.current.textPrimary,
    subtitle: String? = null,
    onClick: () -> Unit,
) {
    val colors = LocalInstagramColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = tint,
                style = TextStyle(fontFamily = Inter, fontSize = 15.sp, fontWeight = FontWeight.Medium),
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ActivityBottomSheet(
    follows: Set<String>,
    likedPosts: List<Pair<Profile, FeedItem>>,
    savedPosts: List<Pair<Profile, FeedItem>>,
    profiles: Map<String, Profile>,
    onDismiss: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onToggleFollow: (String) -> Unit,
) {
    val colors = LocalInstagramColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceElevated,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = "Notifications & Activity",
                color = colors.textPrimary,
                style = TextStyle(fontFamily = Inter, fontSize = 18.sp, fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                if (likedPosts.isEmpty() && savedPosts.isEmpty() && follows.isEmpty()) {
                    item {
                        Text(
                            text = "Likes, bookmarks, and local follows you make on this device will appear here.",
                            color = colors.textSecondary,
                            style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, lineHeight = 19.sp),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
                        )
                    }
                }
                if (follows.isNotEmpty()) {
                    item {
                        Text(
                            text = "Following locally",
                            color = colors.textSecondary,
                            style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    items(follows.sorted(), key = { "act_follow_$it" }) { handle ->
                        AccountListRow(
                            name = handle,
                            avatarUrl = profiles[handle]?.avatar,
                            subtitle = "Followed on this device",
                            isFollowing = true,
                            onOpenProfile = {
                                onDismiss()
                                onOpenUrl("https://www.instagram.com/$handle/")
                            },
                            onToggleFollow = { onToggleFollow(handle) },
                        )
                    }
                }
                if (likedPosts.isNotEmpty()) {
                    item {
                        Text(
                            text = "Posts you liked",
                            color = colors.textSecondary,
                            style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    items(likedPosts, key = { "act_like_${it.second.code}" }) { (author, post) ->
                        ActivityMediaRow(
                            author = author,
                            post = post,
                            actionText = "You liked @${author.name}'s ${if (post.reel) "reel" else "post"}",
                            onClick = {
                                onDismiss()
                                onOpenUrl(post.url)
                            },
                        )
                    }
                }
                if (savedPosts.isNotEmpty()) {
                    item {
                        Text(
                            text = "Saved locally",
                            color = colors.textSecondary,
                            style = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    items(savedPosts, key = { "act_save_${it.second.code}" }) { (author, post) ->
                        ActivityMediaRow(
                            author = author,
                            post = post,
                            actionText = "Saved @${author.name}'s ${if (post.reel) "reel" else "post"}",
                            onClick = {
                                onDismiss()
                                onOpenUrl(post.url)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityMediaRow(
    author: Profile,
    post: FeedItem,
    actionText: String,
    onClick: () -> Unit,
) {
    val colors = LocalInstagramColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StoryAvatar(name = author.name, avatarUrl = author.avatar, size = 42.dp, ringStyle = AvatarRingStyle.SUBTLE)
        Text(
            text = actionText,
            color = colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp),
            modifier = Modifier.weight(1f),
        )
        AsyncImage(
            model = post.image,
            contentDescription = null,
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(6.dp)).background(colors.shimmerBase),
            contentScale = ContentScale.Crop,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DirectLinksBottomSheet(
    names: List<String>,
    profiles: Map<String, Profile>,
    recents: List<RecentContent>,
    onDismiss: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onPasteFromClipboard: () -> Unit,
) {
    val colors = LocalInstagramColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceElevated,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Direct Peeks & Notes",
                    color = colors.textPrimary,
                    style = TextStyle(fontFamily = Inter, fontSize = 18.sp, fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "Paste link",
                    color = colors.accentBlue,
                    style = TextStyle(fontFamily = Inter, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(role = Role.Button) {
                            onDismiss()
                            onPasteFromClipboard()
                        }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }

            // Instagram Notes-style floating bubble row for creators
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(names.take(10), key = { "note_$it" }) { handle ->
                    val noteText = when (handle) {
                        PublishedFeed.account -> "Publisher"
                        "nasa" -> "Space"
                        "natgeo" -> "Explore"
                        "instagram" -> "Official"
                        else -> "Public"
                    }
                    Column(
                        modifier = Modifier
                            .width(70.dp)
                            .clickable(role = Role.Button) {
                                onDismiss()
                                onOpenUrl("https://www.instagram.com/$handle/")
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.background)
                                .border(0.6.dp, colors.divider, RoundedCornerShape(12.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = noteText,
                                color = colors.textPrimary,
                                maxLines = 1,
                                style = TextStyle(fontFamily = Inter, fontSize = 10.5.sp, fontWeight = FontWeight.Medium),
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        StoryAvatar(
                            name = handle,
                            avatarUrl = profiles[handle]?.avatar,
                            size = 56.dp,
                            ringStyle = AvatarRingStyle.SUBTLE,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = handle,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp),
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
            Text(
                text = "Recent Links",
                color = colors.textPrimary,
                style = TextStyle(fontFamily = Inter, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )

            if (recents.isEmpty()) {
                Text(
                    text = "No recent links yet. Paste or share any Instagram link to Vista to view posts, carousels, comments, and download media.",
                    color = colors.textSecondary,
                    style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, lineHeight = 19.sp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp)) {
                    items(recents, key = { it.recentLink.url }) { recent ->
                        val title = recent.content?.title?.takeIf { it.isNotBlank() } ?: recent.recentLink.url
                        val author = recent.content?.author?.name ?: "Instagram link"
                        val thumb = (recent.content?.thumbnail as? MediaLocation.Remote)?.url
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button) {
                                    onDismiss()
                                    onOpenUrl(recent.recentLink.url)
                                }
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            StoryAvatar(
                                name = author,
                                avatarUrl = thumb,
                                size = 48.dp,
                                ringStyle = AvatarRingStyle.SUBTLE,
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = author,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(fontFamily = Inter, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                                )
                                Text(
                                    text = title,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(fontFamily = Inter, fontSize = 13.sp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsBottomSheet(
    hasLocalMarks: Boolean,
    mediaPolicy: MediaDownloadPolicy = MediaDownloadPolicy(),
    onUpdateMediaPolicy: (MediaDownloadPolicy) -> Unit = {},
    directLinksEnabled: Boolean = false,
    onDismiss: () -> Unit,
    onRefreshAll: () -> Unit,
    onClearLocalMarks: () -> Unit,
    onOpenLinkSettings: (() -> Unit)?,
    onOpenService: ((com.mustafashakir.peek.ui.settings.SettingsSection) -> Unit)? = null,
) {
    val colors = LocalInstagramColors.current
    val currentTheme = LocalThemeMode.current
    val setTheme = LocalSetThemeMode.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var fallbackService by remember { mutableStateOf<com.mustafashakir.peek.ui.settings.SettingsSection?>(null) }
    var showPrivacyDetails by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceElevated,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 26.dp),
        ) {
            Text(
                text = "Settings and preferences",
                color = colors.textPrimary,
                style = TextStyle(fontFamily = Inter, fontSize = 18.sp, fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
            )

            SheetMenuRow(Icons.Rounded.Refresh, "App updates",
                subtitle = "GitHub releases · Check for a newer version") {
                if (onOpenService != null) {
                    onDismiss()
                    onOpenService(com.mustafashakir.peek.ui.settings.SettingsSection.GITHUB)
                } else {
                    fallbackService = com.mustafashakir.peek.ui.settings.SettingsSection.GITHUB
                }
            }
            SheetMenuRow(Icons.Rounded.Shield, "Recommendations",
                subtitle = "Your topics, background refresh and desktop search") {
                if (onOpenService != null) {
                    onDismiss()
                    onOpenService(com.mustafashakir.peek.ui.settings.SettingsSection.RECOMMENDATIONS)
                } else {
                    fallbackService = com.mustafashakir.peek.ui.settings.SettingsSection.RECOMMENDATIONS
                }
            }
            // Appearance Segmented Control (System / Light / Dark)
            Text(
                text = "Theme",
                color = colors.textSecondary,
                style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceVariant)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    Triple(ThemeMode.SYSTEM, "System", Icons.Rounded.PhoneAndroid),
                    Triple(ThemeMode.LIGHT, "Light", Icons.Rounded.LightMode),
                    Triple(ThemeMode.DARK, "Dark", Icons.Rounded.DarkMode),
                ).forEach { (mode, label, icon) ->
                    val selected = mode == currentTheme
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) colors.background else Color.Transparent)
                            .clickable(role = Role.RadioButton) { setTheme(mode) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (selected) colors.textPrimary else colors.textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = label,
                            color = if (selected) colors.textPrimary else colors.textSecondary,
                            style = TextStyle(
                                fontFamily = Inter,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = colors.divider, modifier = Modifier.padding(vertical = 10.dp))

            // Selective Reel & Story Download Preferences
            Text(
                text = "Selective download preferences",
                color = colors.textSecondary,
                style = TextStyle(fontFamily = Inter, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
            )
            Text(
                text = "Nothing auto-downloads. Choose which selected Reels or Stories can be saved to Downloads/peek.",
                color = colors.textSecondary,
                style = TextStyle(fontFamily = Inter, fontSize = 12.sp, lineHeight = 16.5.sp),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceVariant),
            ) {
                DownloadScope.entries.forEachIndexed { idx, scopeOption ->
                    val selected = mediaPolicy.scope == scopeOption
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.RadioButton) {
                                onUpdateMediaPolicy(mediaPolicy.copy(scope = scopeOption))
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (selected) colors.accentBlue else colors.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = scopeOption.label,
                                color = colors.textPrimary,
                                style = TextStyle(
                                    fontFamily = Inter,
                                    fontSize = 13.5.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                            )
                            Text(
                                text = scopeOption.summary,
                                color = colors.textSecondary,
                                style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp, lineHeight = 15.sp),
                            )
                        }
                    }
                    if (idx < DownloadScope.entries.lastIndex) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = colors.divider,
                            modifier = Modifier.padding(start = 42.dp),
                        )
                    }
                }
            }

            // Auto-play & Wi-Fi Toggles
            SettingsToggleRow(
                title = "Auto-play Reels on scroll",
                subtitle = "Play the visible video and move to the next when it ends. Turn off to tap to play.",
                checked = mediaPolicy.autoPlayReels,
                onCheckedChange = { onUpdateMediaPolicy(mediaPolicy.copy(autoPlayReels = it)) },
            )
            SettingsToggleRow(
                title = "Download on Wi-Fi only",
                subtitle = "Block selected Reel & Story downloads on cellular data",
                checked = mediaPolicy.wifiOnlyDownloads,
                onCheckedChange = { onUpdateMediaPolicy(mediaPolicy.copy(wifiOnlyDownloads = it)) },
            )

            HorizontalDivider(thickness = 0.5.dp, color = colors.divider, modifier = Modifier.padding(vertical = 8.dp))

            // Transparent Privacy & Meta Server Data Summary
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceVariant)
                    .clickable(role = Role.Button) { showPrivacyDetails = !showPrivacyDetails }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = colors.accentBlue,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "What data is sent to Meta servers?",
                            color = colors.textPrimary,
                            style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                        )
                        Text(
                            text = "Signed-out media requests and optional search",
                            color = colors.textSecondary,
                            style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp),
                        )
                    }
                    Icon(
                        imageVector = if (showPrivacyDetails) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                if (showPrivacyDetails) {
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "• Sent on public lookups: target username/post URL, IP address, standard HTTPS headers (User-Agent, X-IG-App-ID, random LSD token). No cookies, no Meta login, no device ID.\n" +
                            "• Sent when opening Public WebView pages: standard Chromium browser headers & Meta web scripts (third-party cookies disabled).\n" +
                            "• Likes, saves and watch history stay local. Desktop searches can send followed handles, topics or trends to your selected site. The optional GitHub token goes only to GitHub.",
                        color = colors.textSecondary,
                        style = TextStyle(fontFamily = Inter, fontSize = 11.8.sp, lineHeight = 16.5.sp),
                    )
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = colors.divider, modifier = Modifier.padding(vertical = 8.dp))

            if (onOpenLinkSettings != null) {
                SheetMenuRow(
                    icon = Icons.Rounded.Link,
                    label = if (directLinksEnabled) {
                        "Direct Instagram links enabled ✓"
                    } else {
                        "Enable direct Instagram links"
                    },
                    subtitle = if (directLinksEnabled) {
                        "Android Open by default is configured for Vista. Tap to manage domains."
                    } else {
                        "Android 12+ disables third-party web links by default. Tap → Add link → check instagram.com, www.instagram.com, m.instagram.com, instagr.am (and turn off Open supported links on the official Instagram app if installed)."
                    },
                    onClick = {
                        onDismiss()
                        onOpenLinkSettings()
                    },
                )
            }

            SheetMenuRow(
                icon = Icons.Rounded.Refresh,
                label = "Refresh all feeds",
                subtitle = "Reload public profiles, stories, and starter accounts",
                onClick = {
                    onDismiss()
                    onRefreshAll()
                },
            )

            if (hasLocalMarks) {
                SheetMenuRow(
                    icon = Icons.Rounded.DeleteOutline,
                    label = "Clear local likes & bookmarks",
                    tint = colors.likeRed,
                    onClick = {
                        onClearLocalMarks()
                        onDismiss()
                    },
                )
            }
        }
    }
    fallbackService?.let { selected ->
        com.mustafashakir.peek.ui.settings.ServiceSettings(selected) { fallbackService = null }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalInstagramColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                color = colors.textPrimary,
                style = TextStyle(fontFamily = Inter, fontSize = 14.sp, fontWeight = FontWeight.Medium),
            )
            Text(
                text = subtitle,
                color = colors.textSecondary,
                style = TextStyle(fontFamily = Inter, fontSize = 11.8.sp, lineHeight = 15.5.sp),
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = colors.accentBlue,
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = colors.surfaceVariant,
            ),
        )
    }
}

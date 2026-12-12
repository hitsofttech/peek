package com.mustafashakir.peek.ui.instagram

import android.app.Activity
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import com.mustafashakir.peek.data.media.DownloadMediaType
import com.mustafashakir.peek.data.media.MediaDownloadPolicy
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import coil3.compose.AsyncImage
import com.mustafashakir.peek.data.instagram.Profile
import com.mustafashakir.peek.data.instagram.Story
import com.mustafashakir.peek.ui.theme.Inter
import kotlinx.coroutines.launch

@Composable
internal fun InstagramStoryViewer(
    storyOwner: String,
    storyId: String?,
    storyList: List<Pair<String, Story>>,
    profiles: Map<String, Profile>,
    storiesLoaded: Boolean,
    storiesFailed: Boolean,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onMarkSeen: (String) -> Unit,
    onShareUrl: (String) -> Unit,
    mediaPolicy: MediaDownloadPolicy = MediaDownloadPolicy(),
    onDownloadStory: (suspend (String, Story) -> Boolean)? = null,
    modifier: Modifier = Modifier,
) {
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

    val start = storyList.indexOfFirst { it.first == storyOwner && (storyId == null || it.second.id == storyId) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        if (start < 0) {
            StoryUnavailableOrLoading(
                storyOwner = storyOwner,
                noStory = storiesLoaded && !storiesFailed,
                isLoading = !storiesLoaded && !storiesFailed,
                onBack = onBack,
                onOpenProfile = { onOpenProfile(storyOwner) },
            )
        } else {
            key(storyOwner, storyId) {
                val pager = rememberPagerState(initialPage = start) { storyList.size }
                val scope = rememberCoroutineScope()

                HorizontalPager(
                    state = pager,
                    key = { "${storyList[it].first}/${storyList[it].second.id}" },
                    modifier = Modifier.fillMaxSize(),
                ) { i ->
                    val (name, item) = storyList[i]
                    val ownerStories = remember(storyList, name) { storyList.filter { it.first == name } }
                    val ownerIndex = remember(ownerStories, item.id) {
                        ownerStories.indexOfFirst { it.second.id == item.id }.coerceAtLeast(0)
                    }
                    val prefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("vista_ui_state", 0)
                    val likeKey = "story_like/$name/${item.id}"
                    var storyLiked by remember(item.id) { mutableStateOf(prefs.getBoolean(likeKey, false)) }
                    var downloadingStory by remember(item.id) { mutableStateOf(false) }
                    var downloadedStory by remember(item.id) { mutableStateOf(false) }
                    val active = i == pager.settledPage
                    val permalink = item.permalink(name)
                    val source = rememberVideoSource(permalink, item.video, active && item.isVideo, item, profiles[name]?.id)
                    val posted = source.media?.takenAt?.takeIf { it > 0 }
                        ?: source.refreshedStory?.postedAtSeconds?.takeIf { it > 0 } ?: item.postedAtSeconds
                    var progress by remember(item.id, active, source.generation) { androidx.compose.runtime.mutableFloatStateOf(0f) }
                    var paused by remember(item.id, active) { mutableStateOf(false) }
                    var photoReady by remember(item.id, item.image) { mutableStateOf(false) }
                    var photoFailed by remember(item.id, item.image) { mutableStateOf(false) }
                    var photoAttempt by remember(item.id, item.image) { mutableStateOf(0) }
                    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
                    LaunchedEffect(active, photoReady, item.id) {
                        if (!active || !photoReady || item.isVideo) return@LaunchedEffect
                        onMarkSeen("$name/${item.id}")
                        while (progress < 1f) {
                            kotlinx.coroutines.delay(50)
                            if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) &&
                                !paused && !pager.isScrollInProgress) progress = (progress + 0.01f).coerceAtMost(1f)
                        }
                        if (i < pager.pageCount - 1) pager.animateScrollToPage(i + 1) else onBack()
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                            .pointerInput(i, storyList.size, active, item.id) {
                                detectTapGestures { offset ->
                                    if (offset.x < size.width * 0.28f && i > 0) {
                                        scope.launch { pager.animateScrollToPage(i - 1) }
                                    } else if (offset.x > size.width * 0.72f) {
                                        if (i < storyList.lastIndex) {
                                            scope.launch { pager.animateScrollToPage(i + 1) }
                                        } else {
                                            onBack()
                                        }
                                    } else {
                                        paused = !paused
                                    }
                                }
                            },
                    ) {
                        if (item.isVideo) {
                            ReelMediaSurface(
                                image = source.refreshedStory?.image ?: item.image,
                                video = source.video,
                                owner = name,
                                url = permalink,
                                title = item.caption.ifBlank { if (item.isHighlight) "Public post" else "Story" },
                                onProgress = { progress = it },
                                onEnd = {
                                    if (i == pager.settledPage && !pager.isScrollInProgress) {
                                        if (i < pager.pageCount - 1) scope.launch { pager.animateScrollToPage(i + 1) }
                                        else onBack()
                                    }
                                },
                                onFailure = source::onPlaybackError,
                                onFirstFrame = { if (active) onMarkSeen("$name/${item.id}") },
                                active = active,
                                paused = paused || pager.isScrollInProgress,
                                muted = false,
                                modifier = Modifier.fillMaxSize(),
                            )
                            if (active) VideoStatus(source, Modifier.align(Alignment.Center))
                        } else {
                            key(photoAttempt) {
                                AsyncImage(
                                    model = item.image,
                                    contentDescription = "Story by $name",
                                    onSuccess = { photoReady = true },
                                    onError = { photoFailed = true },
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Fit,
                                )
                            }
                            if (photoFailed) {
                                Text("Image unavailable · Retry", color = Color.White,
                                    modifier = Modifier.align(Alignment.Center).clickable(role = Role.Button) {
                                        photoFailed = false
                                        photoAttempt++
                                    }.padding(16.dp))
                            } else if (!photoReady) {
                                CircularProgressIndicator(Modifier.align(Alignment.Center).size(32.dp), color = Color.White)
                            }
                        }

                        // Top Scrim + Progress Segments + Story Header
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent),
                                    ),
                                )
                                .statusBarsPadding()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            // Segmented Progress Bars
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                val segCount = ownerStories.size.coerceAtLeast(1)
                                repeat(segCount) { segIndex ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(2.5.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.34f)),
                                    ) {
                                        if (segIndex <= ownerIndex) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxHeight()
                                                    .fillMaxWidth(if (segIndex == ownerIndex) progress else 1f)
                                                    .clip(CircleShape)
                                                    .background(Color.White),
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StoryAvatar(
                                    name = name,
                                    avatarUrl = profiles[name]?.avatar,
                                    size = 34.dp,
                                    ringStyle = AvatarRingStyle.SUBTLE,
                                    ringBackgroundColor = Color.Black,
                                    onClick = { onOpenProfile(name) },
                                )
                                Spacer(Modifier.width(10.dp))
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = { onOpenProfile(name) },
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Text(
                                        text = "@$name · ${i + 1} / ${storyList.size}",
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = TextStyle(
                                            fontFamily = Inter,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                    )
                                    if (name in VerifiedPublicAccounts) {
                                        IgVerifiedBadge(modifier = Modifier.size(13.dp))
                                    }
                                    if (item.isHighlight) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(Color.White.copy(alpha = 0.2f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                        ) {
                                            Text(
                                                text = "Public post",
                                                color = Color.White,
                                                style = TextStyle(fontFamily = Inter, fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                                            )
                                        }
                                    }
                                }
                                Icon(
                                    if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                    contentDescription = if (paused) "Resume story" else "Pause story",
                                    tint = Color.White,
                                    modifier = Modifier.size(38.dp).clip(CircleShape)
                                        .clickable(role = Role.Button) { paused = !paused }.padding(8.dp),
                                )
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .clickable(role = Role.Button, onClick = onBack)
                                        .semantics { contentDescription = "Back" },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            Text(postedTime(posted), color = Color.White, fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 6.dp))
                        }

                        // Bottom Caption (when public highlight has text) + Instagram Story Action Bar
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                                    ),
                                )
                                .navigationBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (item.caption.isNotBlank()) {
                                Text(
                                    text = item.caption.replace(Regex("\\s*\\n+\\s*"), " ").trim(),
                                    color = Color.White.copy(alpha = 0.94f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(fontFamily = Inter, fontSize = 13.sp, lineHeight = 17.5.sp),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(CircleShape)
                                    .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                    .clickable(role = Role.Button, onClick = { onOpenProfile(name) })
                                    .padding(horizontal = 16.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                Text(
                                    text = "View @$name's profile…",
                                    color = Color.White.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp),
                                )
                            }
                            AnimatedLikeIcon(
                                liked = storyLiked,
                                tint = Color.White,
                                likedTint = Color(0xFFFF3040),
                                iconSize = 25.dp,
                                onClick = {
                                    storyLiked = !storyLiked
                                    prefs.edit().putBoolean(likeKey, storyLiked).apply()
                                },
                            )
                            if (onDownloadStory != null) {
                                val storyDownloadsAllowed = mediaPolicy.allows(DownloadMediaType.STORY)
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .clickable(
                                            enabled = !downloadingStory && (!item.isVideo || source.video.isNotBlank()),
                                            role = Role.Button,
                                            onClick = {
                                                downloadingStory = true
                                                scope.launch {
                                                    try {
                                                        val selected = source.refreshedStory ?: item.copy(video = source.video)
                                                        if (onDownloadStory(name, selected)) downloadedStory = true
                                                    } finally {
                                                        downloadingStory = false
                                                    }
                                                }
                                            },
                                        )
                                        .semantics { contentDescription = "Download selected story" },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (downloadingStory) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (downloadedStory) Icons.Rounded.Check else Icons.Rounded.Download,
                                            contentDescription = null,
                                            tint = when {
                                                downloadedStory -> Color(0xFF4ADE80)
                                                !storyDownloadsAllowed -> Color.White.copy(alpha = 0.45f)
                                                else -> Color.White
                                            },
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable(
                                        role = Role.Button,
                                        onClick = { onShareUrl(permalink) },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                IgSharePlaneIcon(tint = Color.White, modifier = Modifier.size(23.dp))
                            }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StoryUnavailableOrLoading(
    storyOwner: String,
    noStory: Boolean,
    isLoading: Boolean,
    onBack: () -> Unit,
    onOpenProfile: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(14.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f))
                .clickable(role = Role.Button, onClick = onBack)
                .semantics { contentDescription = "Back" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(36.dp),
                )
                Text(
                    text = "Loading stories…",
                    color = Color.White.copy(alpha = 0.9f),
                    style = TextStyle(fontFamily = Inter, fontSize = 14.5.sp),
                )
            } else {
                StoryAvatar(
                    name = storyOwner,
                    avatarUrl = null,
                    size = 76.dp,
                    ringStyle = AvatarRingStyle.SUBTLE,
                    ringBackgroundColor = Color.Black,
                )
                Text(
                    text = "@$storyOwner",
                    color = Color.White,
                    style = TextStyle(fontFamily = Inter, fontSize = 18.sp, fontWeight = FontWeight.Bold),
                )
                Text(
                    text = if (noStory) "No current Story found." else "This story is unavailable without login.",
                    color = Color.White.copy(alpha = 0.76f),
                    textAlign = TextAlign.Center,
                    style = TextStyle(fontFamily = Inter, fontSize = 14.sp, lineHeight = 20.sp),
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0095F6))
                            .clickable(role = Role.Button, onClick = onOpenProfile)
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = "View profile",
                            color = Color.White,
                            style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable(role = Role.Button, onClick = onBack)
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = "Back",
                            color = Color.White,
                            style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
            }
        }
    }
}

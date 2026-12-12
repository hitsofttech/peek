package com.mustafashakir.peek.ui.instagram

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.mustafashakir.peek.ui.theme.InstagramStoryRingBrush
import com.mustafashakir.peek.ui.theme.Inter
import com.mustafashakir.peek.ui.theme.LocalInstagramColors
import kotlin.math.absoluteValue

internal enum class InstaTab(val label: String) {
    HOME("Home"),
    EXPLORE("Explore"),
    PEEK("Peek link"),
    REELS("Reels"),
    PROFILE("Profile"),
}

internal enum class FeedFilter(val label: String) {
    FOR_YOU("For you"),
    FOLLOWING("Following"),
    SAVED("Saved"),
}

internal enum class AvatarRingStyle {
    LIVE_STORY,
    SEEN_STORY,
    SUBTLE,
    QUICK_PEEK_ADD,
    NONE,
}

internal val VerifiedPublicAccounts = setOf(
    "nasa",
    "natgeo",
    "instagram",
    "wikipedia",
    "behold.social",
)

private val AvatarFallbackGradients = listOf(
    listOf(Color(0xFF833AB4), Color(0xFFFD1D1D)),
    listOf(Color(0xFF405DE6), Color(0xFF5851DB)),
    listOf(Color(0xFF0095F6), Color(0xFF00C6FF)),
    listOf(Color(0xFFF58529), Color(0xFFDD2A7B)),
    listOf(Color(0xFF11998E), Color(0xFF38EF7D)),
    listOf(Color(0xFF667EEA), Color(0xFF764BA2)),
)

@Composable
internal fun StoryAvatar(
    name: String,
    avatarUrl: String?,
    size: Dp,
    ringStyle: AvatarRingStyle = AvatarRingStyle.NONE,
    modifier: Modifier = Modifier,
    ringBackgroundColor: Color = LocalInstagramColors.current.background,
    onClick: (() -> Unit)? = null,
) {
    val colors = LocalInstagramColors.current
    val ringStroke = when (ringStyle) {
        AvatarRingStyle.LIVE_STORY -> 2.5.dp
        AvatarRingStyle.SEEN_STORY -> 1.5.dp
        AvatarRingStyle.SUBTLE -> 1.dp
        AvatarRingStyle.QUICK_PEEK_ADD, AvatarRingStyle.NONE -> 0.dp
    }
    val innerGap = when (ringStyle) {
        AvatarRingStyle.LIVE_STORY -> 2.5.dp
        AvatarRingStyle.SEEN_STORY -> 2.dp
        AvatarRingStyle.SUBTLE -> 1.5.dp
        AvatarRingStyle.QUICK_PEEK_ADD, AvatarRingStyle.NONE -> 0.dp
    }
    val clickableModifier = if (onClick != null) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(size)
            .then(clickableModifier),
        contentAlignment = Alignment.Center,
    ) {
        val ringModifier = when (ringStyle) {
            AvatarRingStyle.LIVE_STORY -> Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .border(ringStroke, InstagramStoryRingBrush, CircleShape)
                .padding(ringStroke + innerGap)

            AvatarRingStyle.SEEN_STORY -> Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .border(ringStroke, colors.divider, CircleShape)
                .padding(ringStroke + innerGap)

            AvatarRingStyle.SUBTLE -> Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .border(ringStroke, colors.divider, CircleShape)
                .padding(ringStroke + innerGap)

            AvatarRingStyle.QUICK_PEEK_ADD, AvatarRingStyle.NONE -> Modifier.fillMaxSize()
        }

        Box(
            modifier = ringModifier
                .clip(CircleShape)
                .background(ringBackgroundColor),
            contentAlignment = Alignment.Center,
        ) {
            val cleanInitial = name.removePrefix("@").firstOrNull()?.uppercaseChar()?.toString() ?: "V"
            val palette = AvatarFallbackGradients[name.hashCode().absoluteValue % AvatarFallbackGradients.size]
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(palette)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = cleanInitial,
                    color = Color.White,
                    style = TextStyle(
                        fontFamily = Inter,
                        fontSize = (size.value * 0.34f).sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
            if (!avatarUrl.isNullOrBlank()) {
                AsyncImage(
                    model = avatarUrl,
                    contentDescription = name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
        }

        if (ringStyle == AvatarRingStyle.QUICK_PEEK_ADD) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(ringBackgroundColor)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(colors.accentBlue),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
internal fun InstagramWordmarkDropdown(
    selectedFilter: FeedFilter,
    onSelectFilter: (FeedFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalInstagramColors.current
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.DropdownList) { expanded = true }
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "Vista",
                color = colors.textPrimary,
                style = TextStyle(
                    fontFamily = FontFamily.Cursive,
                    fontSize = 31.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontStyle = FontStyle.Italic,
                    letterSpacing = (-0.5).sp,
                ),
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Feed filter",
                tint = colors.textPrimary,
                modifier = Modifier.size(18.dp),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = colors.surfaceElevated,
        ) {
            FeedFilter.entries.forEach { filter ->
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = filter.label,
                                color = if (filter == selectedFilter) colors.accentBlue else colors.textPrimary,
                                style = TextStyle(
                                    fontFamily = Inter,
                                    fontSize = 15.sp,
                                    fontWeight = if (filter == selectedFilter) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelectFilter(filter)
                    },
                )
            }
        }
    }
}

@Composable
internal fun InstagramBottomNavBar(
    activeTab: InstaTab,
    onSelectTab: (InstaTab) -> Unit,
    onPeekClick: () -> Unit,
    darkModeOverride: Boolean = false,
    hasSavedBadge: Boolean = false,
) {
    val colors = LocalInstagramColors.current
    val bgColor = if (darkModeOverride) Color.Black else colors.background
    val iconColor = if (darkModeOverride) Color.White else colors.textPrimary
    val dividerColor = if (darkModeOverride) Color(0xFF262626) else colors.divider

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .navigationBarsPadding(),
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BottomNavIconSlot(
                label = InstaTab.HOME.label,
                onClick = { onSelectTab(InstaTab.HOME) },
                modifier = Modifier.weight(1f),
            ) {
                IgHomeIcon(
                    selected = activeTab == InstaTab.HOME,
                    tint = iconColor,
                    modifier = Modifier.size(25.dp),
                )
            }

            BottomNavIconSlot(
                label = InstaTab.EXPLORE.label,
                onClick = { onSelectTab(InstaTab.EXPLORE) },
                modifier = Modifier.weight(1f),
            ) {
                IgSearchIcon(
                    selected = activeTab == InstaTab.EXPLORE,
                    tint = iconColor,
                    modifier = Modifier.size(25.dp),
                )
            }

            BottomNavIconSlot(
                label = InstaTab.PEEK.label,
                onClick = onPeekClick,
                modifier = Modifier.weight(1f),
            ) {
                IgCreatePlusIcon(
                    tint = iconColor,
                    modifier = Modifier.size(25.dp),
                )
            }

            BottomNavIconSlot(
                label = InstaTab.REELS.label,
                onClick = { onSelectTab(InstaTab.REELS) },
                modifier = Modifier.weight(1f),
            ) {
                IgReelsIcon(
                    selected = activeTab == InstaTab.REELS,
                    tint = iconColor,
                    cutoutColor = bgColor,
                    modifier = Modifier.size(25.dp),
                )
            }

            BottomNavIconSlot(
                label = InstaTab.PROFILE.label,
                onClick = { onSelectTab(InstaTab.PROFILE) },
                modifier = Modifier.weight(1f),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .then(
                                if (activeTab == InstaTab.PROFILE) {
                                    Modifier.border(1.8.dp, iconColor, CircleShape).padding(2.dp)
                                } else {
                                    Modifier.padding(1.dp)
                                },
                            )
                            .clip(CircleShape)
                            .background(InstagramStoryRingBrush),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "V",
                            color = Color.White,
                            style = TextStyle(
                                fontFamily = Inter,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                    if (hasSavedBadge && activeTab != InstaTab.PROFILE) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(top = 30.dp)
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(colors.likeRed),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomNavIconSlot(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .height(50.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics {
                contentDescription = label
                text = AnnotatedString(label)
            },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
internal fun DoubleTapHeartOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(
            initialScale = 0.4f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        ) + fadeIn(tween(120)),
        exit = scaleOut(targetScale = 1.25f, animationSpec = tween(260)) + fadeOut(tween(260)),
        modifier = modifier,
    ) {
        IgHeartIcon(
            liked = true,
            tint = Color.White,
            likedTint = Color.White.copy(alpha = 0.94f),
            modifier = Modifier.size(92.dp),
        )
    }
}

@Composable
internal fun AnimatedLikeIcon(
    liked: Boolean,
    tint: Color,
    likedTint: Color = Color(0xFFFF3040),
    iconSize: Dp = 25.dp,
    onClick: () -> Unit,
) {
    val scale by animateFloatAsState(
        targetValue = if (liked) 1.12f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "likeBounce",
    )
    Box(
        modifier = Modifier
            .size(34.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = if (liked) "Unlike" else "Like" },
        contentAlignment = Alignment.Center,
    ) {
        IgHeartIcon(
            liked = liked,
            tint = tint,
            likedTint = likedTint,
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
        )
    }
}

@Composable
internal fun ShimmerBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(0.dp),
) {
    val colors = LocalInstagramColors.current
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translate by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerTranslate",
    )
    val brush = Brush.linearGradient(
        colors = listOf(colors.shimmerBase, colors.shimmerHighlight, colors.shimmerBase),
        start = Offset(translate, 0f),
        end = Offset(translate + 320f, 180f),
    )
    Box(modifier = modifier.clip(shape).background(brush))
}

@Composable
internal fun FeedPostSkeleton() {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ShimmerBox(Modifier.size(34.dp), CircleShape)
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                ShimmerBox(Modifier.width(116.dp).height(12.dp), RoundedCornerShape(4.dp))
                ShimmerBox(Modifier.width(74.dp).height(9.dp), RoundedCornerShape(4.dp))
            }
        }
        ShimmerBox(Modifier.fillMaxWidth().aspectRatio(1f))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ShimmerBox(Modifier.size(24.dp), CircleShape)
            ShimmerBox(Modifier.size(24.dp), CircleShape)
            ShimmerBox(Modifier.size(24.dp), CircleShape)
            Spacer(Modifier.weight(1f))
            ShimmerBox(Modifier.size(24.dp), CircleShape)
        }
        Column(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ShimmerBox(Modifier.fillMaxWidth(0.86f).height(11.dp), RoundedCornerShape(4.dp))
            ShimmerBox(Modifier.fillMaxWidth(0.54f).height(11.dp), RoundedCornerShape(4.dp))
        }
    }
}

@Composable
internal fun StoryTraySkeletonItem() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ShimmerBox(Modifier.size(72.dp), CircleShape)
        ShimmerBox(Modifier.width(54.dp).height(10.dp), RoundedCornerShape(4.dp))
    }
}

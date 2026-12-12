package com.mustafashakir.peek.ui.preview

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.mustafashakir.peek.data.instagram.FeedItem
import com.mustafashakir.peek.data.instagram.Profile
import com.mustafashakir.peek.data.instagram.Story
import com.mustafashakir.peek.ui.instagram.FeedFilter
import com.mustafashakir.peek.ui.instagram.InstagramExploreScreen
import com.mustafashakir.peek.ui.instagram.InstagramHomeFeed
import com.mustafashakir.peek.ui.instagram.InstagramProfileScreen
import com.mustafashakir.peek.ui.theme.PeekTheme
import com.mustafashakir.peek.ui.theme.ThemeMode

private val PreviewProfiles = mapOf(
    "behold.social" to Profile("behold.social", "", emptyList(), "1", true),
    "nasa" to Profile("nasa", "", emptyList(), "2", true),
    "natgeo" to Profile("natgeo", "", emptyList(), "3", true),
    "instagram" to Profile("instagram", "", emptyList(), "4", true),
)

private val PreviewFeed: List<Pair<Profile, FeedItem>> = listOf(
    PreviewProfiles.getValue("behold.social") to FeedItem(
        code = "prev_1",
        image = "",
        caption = "Golden hour reflections across the bay. Shot on 35mm film.",
        reel = false,
        video = "",
    ),
    PreviewProfiles.getValue("nasa") to FeedItem(
        code = "prev_2",
        image = "",
        caption = "Deep-space nebula captured in infrared light.",
        reel = true,
        video = "",
    ),
)

@Preview(name = "Instagram Home Light", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun InstagramHomeLightPreview() {
    PeekTheme(themeMode = ThemeMode.LIGHT) {
        InstagramHomeFeed(
            listState = rememberLazyListState(),
            feed = PreviewFeed,
            names = listOf("behold.social", "nasa", "natgeo", "instagram"),
            profiles = PreviewProfiles,
            stories = mapOf("nasa" to listOf(Story("s1", "", ""))),
            failedStories = listOf("behold.social", "natgeo", "instagram"),
            follows = setOf("nasa"),
            likedCodes = setOf("prev_1"),
            savedCodes = setOf("prev_2"),
            seenStories = emptySet(),
            cachedCodes = emptySet(),
            feedFilter = FeedFilter.FOR_YOU,
            isRefreshing = false,
            isLoadingProfiles = false,
            pasteError = false,
            onSelectFilter = {},
            onDismissPasteError = {},
            onPasteFromClipboard = {},
            onOpenPeekSheet = {},
            onOpenActivitySheet = {},
            onOpenDirectLinksSheet = {},
            onRefresh = {},
            onOpenUrl = {},
            onOpenStory = {},
            onToggleFollow = {},
            onToggleLike = {},
            onEnsureLiked = {},
            onToggleSave = {},
            onShareUrl = {},
            onOpenPostOptions = {},
        )
    }
}

@Preview(name = "Instagram Home Dark", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun InstagramHomeDarkPreview() {
    PeekTheme(themeMode = ThemeMode.DARK) {
        InstagramHomeFeed(
            listState = rememberLazyListState(),
            feed = PreviewFeed,
            names = listOf("behold.social", "nasa", "natgeo", "instagram"),
            profiles = PreviewProfiles,
            stories = mapOf("nasa" to listOf(Story("s1", "", ""))),
            failedStories = listOf("behold.social", "natgeo", "instagram"),
            follows = setOf("nasa"),
            likedCodes = setOf("prev_1"),
            savedCodes = setOf("prev_2"),
            seenStories = emptySet(),
            cachedCodes = emptySet(),
            feedFilter = FeedFilter.FOR_YOU,
            isRefreshing = false,
            isLoadingProfiles = false,
            pasteError = false,
            onSelectFilter = {},
            onDismissPasteError = {},
            onPasteFromClipboard = {},
            onOpenPeekSheet = {},
            onOpenActivitySheet = {},
            onOpenDirectLinksSheet = {},
            onRefresh = {},
            onOpenUrl = {},
            onOpenStory = {},
            onToggleFollow = {},
            onToggleLike = {},
            onEnsureLiked = {},
            onToggleSave = {},
            onShareUrl = {},
            onOpenPostOptions = {},
        )
    }
}

@Preview(name = "Instagram Explore Dark", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun InstagramExploreDarkPreview() {
    PeekTheme(themeMode = ThemeMode.DARK) {
        InstagramExploreScreen(
            query = "",
            onQueryChange = {},
            names = listOf("behold.social", "nasa", "natgeo", "instagram"),
            profiles = PreviewProfiles,
            feed = PreviewFeed + PreviewFeed + PreviewFeed,
            follows = setOf("nasa"),
            isRefreshing = false,
            isLoading = false,
            onRefresh = {},
            onOpenUrl = {},
            onToggleFollow = {},
            onOpenLinkSettings = {},
        )
    }
}

@Preview(name = "Instagram Profile Light", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun InstagramProfileLightPreview() {
    PeekTheme(themeMode = ThemeMode.LIGHT) {
        InstagramProfileScreen(
            viewedProfileName = "nasa",
            viewedProfile = PreviewProfiles["nasa"],
            profilePosts = PreviewFeed,
            recentPosts = emptyList(),
            savedPosts = PreviewFeed,
            allAccountNames = listOf("behold.social", "nasa", "natgeo", "instagram"),
            profiles = PreviewProfiles,
            stories = mapOf("nasa" to listOf(Story("s1", "", ""))),
            follows = setOf("nasa"),
            isRefreshing = false,
            isLoading = false,
            onBack = {},
            onRefresh = {},
            onToggleFollow = {},
            onOpenUrl = {},
            onOpenStory = {},
            onOpenPeekSheet = {},
            onOpenSettingsSheet = {},
            onPasteFromClipboard = {},
            onShareUrl = {},
            onOpenLinkSettings = {},
        )
    }
}

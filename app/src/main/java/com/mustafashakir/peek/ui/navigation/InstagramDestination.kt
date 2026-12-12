package com.mustafashakir.peek.ui.navigation

import java.net.URI
import androidx.navigation3.runtime.NavKey

internal fun instagramDestination(url: String): NavKey? {
    val uri = runCatching { URI(url) }.getOrNull() ?: return null
    if (uri.scheme != "https" || uri.userInfo != null || uri.port !in setOf(-1, 443) ||
        uri.host?.lowercase() !in setOf("instagram.com", "www.instagram.com")) return null
    val parts = uri.path.trim('/').split('/').filter { it.isNotEmpty() }
    if (parts.isEmpty()) return HomeKey
    val handle = Regex("[A-Za-z0-9._]{1,30}")
    val media = setOf("p", "reel", "reels", "tv")
    val postPath = if (parts.size == 3 && parts[0] != "share" && handle.matches(parts[0])) parts.drop(1) else parts
    if (postPath.size == 2 && postPath.first() in media && postPath.last().matches(Regex("[A-Za-z0-9_-]+"))) {
        val route = if (postPath.first() in setOf("reel", "reels")) "reel" else "p"
        return ViewerKey("https://www.instagram.com/$route/${postPath.last()}/")
    }
    if (parts.first() == "stories" && parts.size in 2..3 && handle.matches(parts[1]) && parts[1] != "highlights") {
        return StoriesKey(parts[1].lowercase(), parts.getOrNull(2))
    }
    if (parts.size == 1 && handle.matches(parts[0]) && parts[0] !in setOf("explore","reels","accounts","direct","stories","share")) {
        return AccountKey(parts[0].lowercase())
    }
    return PublicPageKey(url)
}

package com.mustafashakir.peek.ui.navigation

import android.content.Context
import android.content.pm.verify.domain.DomainVerificationManager
import android.content.pm.verify.domain.DomainVerificationUserState
import android.os.Build
import java.net.URI
import androidx.navigation3.runtime.NavKey

private val INSTAGRAM_DEST_HOSTS = setOf(
    "instagram.com",
    "www.instagram.com",
    "m.instagram.com",
    "instagr.am",
)

private val RESERVED_INSTAGRAM_SEGMENTS = setOf(
    "explore",
    "reels",
    "accounts",
    "direct",
    "stories",
    "share",
    "p",
    "reel",
    "tv",
    "about",
    "legal",
    "developer",
)

private val PROFILE_SUBTABS = setOf("reels", "tagged", "channel", "feed")

internal enum class DirectLinkStatus {
    NOT_REQUIRED,
    ENABLED,
    NEEDS_SETUP,
}

internal fun checkDirectInstagramLinkStatus(context: Context): DirectLinkStatus {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return DirectLinkStatus.NOT_REQUIRED
    val manager = context.getSystemService(DomainVerificationManager::class.java) ?: return DirectLinkStatus.NOT_REQUIRED
    val state = runCatching { manager.getDomainVerificationUserState(context.packageName) }.getOrNull()
        ?: return DirectLinkStatus.NEEDS_SETUP
    if (!state.isLinkHandlingAllowed) return DirectLinkStatus.NEEDS_SETUP
    val igDomains = listOf("www.instagram.com", "instagram.com")
    val enabled = igDomains.any { domain ->
        val status = state.hostToStateMap[domain]
        status == DomainVerificationUserState.DOMAIN_STATE_SELECTED ||
            status == DomainVerificationUserState.DOMAIN_STATE_VERIFIED
    }
    return if (enabled) DirectLinkStatus.ENABLED else DirectLinkStatus.NEEDS_SETUP
}

internal fun socialDestination(url: String): NavKey? =
    if (com.mustafashakir.peek.data.facebook.isFacebookPage(url)) FacebookPageKey(url)
    else instagramDestination(url)

internal fun instagramDestination(url: String): NavKey? {
    val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return null
    if (uri.scheme != "https" || uri.userInfo != null || uri.port !in setOf(-1, 443) ||
        uri.host?.lowercase() !in INSTAGRAM_DEST_HOSTS) return null
    val parts = uri.path.trim('/').split('/').filter { it.isNotEmpty() }
    if (parts.isEmpty()) return HomeKey
    val handle = Regex("[A-Za-z0-9._]{1,30}")
    val media = setOf("p", "reel", "reels", "tv")
    val postPath = if (parts.size == 3 && parts[0] != "share" && handle.matches(parts[0])) parts.drop(1) else parts
    if (postPath.size == 2 && postPath.first() in media && postPath.last().matches(Regex("[A-Za-z0-9_-]+"))) {
        val route = if (postPath.first() in setOf("reel", "reels")) "reel" else "p"
        val index = uri.rawQuery?.split('&')?.firstOrNull { it.startsWith("img_index=") }
            ?.substringAfter('=')?.toIntOrNull()?.takeIf { it > 0 }
        val suffix = index?.let { "?img_index=$it" }.orEmpty()
        return ViewerKey("https://www.instagram.com/$route/${postPath.last()}/$suffix")
    }
    if (parts.first() == "stories" && parts.size in 2..3 && handle.matches(parts[1]) && parts[1] != "highlights") {
        return StoriesKey(parts[1].lowercase(), parts.getOrNull(2))
    }
    if (parts.size == 1 && handle.matches(parts[0]) && parts[0].lowercase() !in RESERVED_INSTAGRAM_SEGMENTS) {
        return AccountKey(parts[0].lowercase())
    }
    if (parts.size == 2 && handle.matches(parts[0]) &&
        parts[0].lowercase() !in RESERVED_INSTAGRAM_SEGMENTS &&
        parts[1].lowercase() in PROFILE_SUBTABS
    ) {
        return AccountKey(parts[0].lowercase())
    }
    return PublicPageKey(url.trim())
}

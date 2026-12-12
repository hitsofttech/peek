package com.mustafashakir.peek.data.media

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.mustafashakir.peek.domain.model.RemoteMedia
import com.mustafashakir.peek.domain.model.RemoteMediaKind
import com.mustafashakir.peek.domain.usecase.DownloadMediaUseCase

enum class DownloadMediaType(val displayName: String) {
    REEL("Reel"),
    STORY("Story"),
    POST("Post"),
}

enum class DownloadScope(
    val storageKey: String,
    val label: String,
    val summary: String,
) {
    SELECTED_REELS_AND_STORIES(
        storageKey = "selected_reels_and_stories",
        label = "Selected Reels & Stories",
        summary = "Only download Reels or Stories you explicitly select",
    ),
    SELECTED_REELS_ONLY(
        storageKey = "selected_reels_only",
        label = "Selected Reels only",
        summary = "Allow downloading selected Reels; block Story downloads",
    ),
    SELECTED_STORIES_ONLY(
        storageKey = "selected_stories_only",
        label = "Selected Stories only",
        summary = "Allow downloading selected Stories; block Reel downloads",
    ),
    DISABLED(
        storageKey = "disabled",
        label = "Downloads off",
        summary = "Stream or preview only — block all media downloads",
    );

    companion object {
        fun fromKey(key: String?): DownloadScope =
            entries.firstOrNull { it.storageKey == key } ?: SELECTED_REELS_AND_STORIES
    }
}

data class MediaDownloadPolicy(
    val scope: DownloadScope = DownloadScope.SELECTED_REELS_AND_STORIES,
    val autoPlayReels: Boolean = true,
    val wifiOnlyDownloads: Boolean = false,
) {
    fun allows(type: DownloadMediaType): Boolean = when (scope) {
        DownloadScope.SELECTED_REELS_AND_STORIES -> true
        DownloadScope.SELECTED_REELS_ONLY -> type == DownloadMediaType.REEL
        DownloadScope.SELECTED_STORIES_ONLY -> type == DownloadMediaType.STORY
        DownloadScope.DISABLED -> false
    }

    fun blockedReason(type: DownloadMediaType, isWifiConnected: Boolean): String? {
        if (scope == DownloadScope.DISABLED) {
            return "Downloads are turned off in Settings."
        }
        if (!allows(type)) {
            return "${type.displayName} downloads are disabled (preference: ${scope.label})."
        }
        if (wifiOnlyDownloads && !isWifiConnected) {
            return "Connect to Wi-Fi or turn off Wi-Fi-only downloads in Settings."
        }
        return null
    }

    fun filterAllowed(requests: List<SelectiveDownloadRequest>): Pair<List<SelectiveDownloadRequest>, List<SelectiveDownloadRequest>> {
        val allowed = mutableListOf<SelectiveDownloadRequest>()
        val blocked = mutableListOf<SelectiveDownloadRequest>()
        for (item in requests) {
            if (allows(item.type)) allowed += item else blocked += item
        }
        return allowed to blocked
    }
}

data class SelectiveDownloadRequest(
    val id: String,
    val mediaUrl: String,
    val kind: RemoteMediaKind,
    val type: DownloadMediaType,
)

data class SelectiveDownloadResult(
    val savedCount: Int,
    val blockedByPolicyCount: Int,
    val blockedByWifi: Boolean,
    val failedCount: Int,
    val message: String,
)

object MediaDownloadPreferencesStore {
    const val PREFS_NAME = "vista_media_prefs"
    private const val KEY_SCOPE = "download_scope"
    private const val KEY_AUTO_PLAY_REELS = "auto_play_reels"
    private const val KEY_WIFI_ONLY = "wifi_only_downloads"

    fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun read(prefs: SharedPreferences): MediaDownloadPolicy = MediaDownloadPolicy(
        scope = DownloadScope.fromKey(prefs.getString(KEY_SCOPE, null)),
        autoPlayReels = prefs.getBoolean(KEY_AUTO_PLAY_REELS, true),
        wifiOnlyDownloads = prefs.getBoolean(KEY_WIFI_ONLY, false),
    )

    fun write(context: Context, policy: MediaDownloadPolicy) {
        prefs(context).edit()
            .putString(KEY_SCOPE, policy.scope.storageKey)
            .putBoolean(KEY_AUTO_PLAY_REELS, policy.autoPlayReels)
            .putBoolean(KEY_WIFI_ONLY, policy.wifiOnlyDownloads)
            .apply()
    }

    fun isWifiConnected(context: Context): Boolean {
        val manager = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val active = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(active) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    suspend fun downloadSelected(
        context: Context,
        downloadMedia: DownloadMediaUseCase,
        policy: MediaDownloadPolicy,
        requests: List<SelectiveDownloadRequest>,
    ): SelectiveDownloadResult {
        if (requests.isEmpty()) {
            return SelectiveDownloadResult(0, 0, false, 0, "Select at least one Reel or Story first.")
        }
        val wifi = isWifiConnected(context)
        if (policy.scope == DownloadScope.DISABLED) {
            return SelectiveDownloadResult(
                savedCount = 0,
                blockedByPolicyCount = requests.size,
                blockedByWifi = false,
                failedCount = 0,
                message = "Downloads are turned off in Settings.",
            )
        }
        val (allowed, blocked) = policy.filterAllowed(requests)
        if (allowed.isEmpty()) {
            val firstReason = policy.blockedReason(requests.first().type, wifi)
                ?: "Selected items are excluded by your download preference (${policy.scope.label})."
            return SelectiveDownloadResult(
                savedCount = 0,
                blockedByPolicyCount = blocked.size,
                blockedByWifi = false,
                failedCount = 0,
                message = firstReason,
            )
        }
        if (policy.wifiOnlyDownloads && !wifi) {
            return SelectiveDownloadResult(
                savedCount = 0,
                blockedByPolicyCount = 0,
                blockedByWifi = true,
                failedCount = 0,
                message = "Connect to Wi-Fi or turn off Wi-Fi-only downloads in Settings.",
            )
        }

        val remote = allowed
            .filter { it.mediaUrl.isNotBlank() }
            .map { RemoteMedia(id = it.id, url = it.mediaUrl, kind = it.kind) }
        if (remote.isEmpty()) {
            return SelectiveDownloadResult(0, blocked.size, false, allowed.size, "No downloadable media URL found.")
        }
        val saved = downloadMedia(remote)
        val failed = (remote.size - saved).coerceAtLeast(0)
        val message = when {
            saved > 0 && blocked.isNotEmpty() ->
                "Saved $saved selected item(s) to Downloads/peek (${blocked.size} skipped by preference)."
            saved > 0 ->
                "Saved $saved selected item(s) to Downloads/peek."
            else ->
                "Could not download the selected media."
        }
        return SelectiveDownloadResult(
            savedCount = saved,
            blockedByPolicyCount = blocked.size,
            blockedByWifi = false,
            failedCount = failed,
            message = message,
        )
    }
}

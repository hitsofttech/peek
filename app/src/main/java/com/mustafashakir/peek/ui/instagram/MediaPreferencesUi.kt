package com.mustafashakir.peek.ui.instagram

import android.Manifest
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.mustafashakir.peek.PeekApplication
import com.mustafashakir.peek.data.instagram.FeaturedReels
import com.mustafashakir.peek.data.instagram.FeedItem
import com.mustafashakir.peek.data.instagram.InstagramDirectPageLoader
import com.mustafashakir.peek.data.instagram.Story
import com.mustafashakir.peek.data.media.DownloadMediaType
import com.mustafashakir.peek.data.media.MediaDownloadPolicy
import com.mustafashakir.peek.data.media.MediaDownloadPreferencesStore
import com.mustafashakir.peek.data.media.SelectiveDownloadRequest
import com.mustafashakir.peek.data.media.SelectiveDownloadResult
import com.mustafashakir.peek.domain.model.RemoteMediaKind
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine

@Composable
internal fun rememberMediaDownloadPolicy(): Pair<MediaDownloadPolicy, (MediaDownloadPolicy) -> Unit> {
    val context = LocalContext.current
    val prefs = remember(context) { MediaDownloadPreferencesStore.prefs(context) }
    var policy by remember(prefs) { mutableStateOf(MediaDownloadPreferencesStore.read(prefs)) }

    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { shared, _ ->
            policy = MediaDownloadPreferencesStore.read(shared)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    val updatePolicy: (MediaDownloadPolicy) -> Unit = remember(context) {
        { updated ->
            policy = updated
            MediaDownloadPreferencesStore.write(context, updated)
        }
    }
    return policy to updatePolicy
}

internal class SelectiveMediaDownloader(
    private val policyProvider: () -> MediaDownloadPolicy,
    private val execute: suspend (List<SelectiveDownloadRequest>) -> SelectiveDownloadResult,
    private val showMessage: (String) -> Unit,
) {
    suspend fun downloadReel(post: FeedItem, resolvedVideoUrl: String = post.video): SelectiveDownloadResult {
        val policy = policyProvider()
        val quickBlock = policy.blockedReason(DownloadMediaType.REEL, isWifiConnected = true)
        if (quickBlock != null) {
            showMessage(quickBlock)
            return SelectiveDownloadResult(0, 1, false, 0, quickBlock)
        }
        val mediaUrl = resolvedVideoUrl.ifBlank { resolveVideoUrlForLink(post.url) }.ifBlank { post.image }
        val kind = if (resolvedVideoUrl.isNotBlank() || mediaUrl != post.image) {
            RemoteMediaKind.Video
        } else {
            RemoteMediaKind.Image
        }
        val request = SelectiveDownloadRequest(
            id = "reel_${post.code}",
            mediaUrl = mediaUrl,
            kind = kind,
            type = DownloadMediaType.REEL,
        )
        return execute(listOf(request)).also { showMessage(it.message) }
    }

    suspend fun downloadStory(owner: String, story: Story): SelectiveDownloadResult {
        val mediaUrl = story.video.ifBlank { story.image }
        val kind = if (story.video.isNotBlank()) RemoteMediaKind.Video else RemoteMediaKind.Image
        val request = SelectiveDownloadRequest(
            id = "story_${owner}_${story.id}",
            mediaUrl = mediaUrl,
            kind = kind,
            type = DownloadMediaType.STORY,
        )
        return execute(listOf(request)).also { showMessage(it.message) }
    }

    suspend fun downloadDirectMedia(
        id: String,
        url: String,
        isVideo: Boolean,
        type: DownloadMediaType,
    ): SelectiveDownloadResult {
        val request = SelectiveDownloadRequest(
            id = id,
            mediaUrl = url,
            kind = if (isVideo) RemoteMediaKind.Video else RemoteMediaKind.Image,
            type = type,
        )
        return execute(listOf(request)).also { showMessage(it.message) }
    }

    suspend fun downloadBatch(requests: List<SelectiveDownloadRequest>): SelectiveDownloadResult =
        execute(requests).also { showMessage(it.message) }

    suspend fun resolveVideoUrlForLink(pageUrl: String): String {
        if (FeaturedReels.supports(pageUrl)) {
            return runCatching { FeaturedReels.resolve(pageUrl).videoVersions.firstOrNull()?.url.orEmpty() }
                .getOrDefault("")
        }
        return try {
            InstagramDirectPageLoader().resolve(pageUrl).videoVersions.firstOrNull()?.url.orEmpty()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            ""
        }
    }
}

@Composable
internal fun rememberSelectiveMediaDownloader(policy: MediaDownloadPolicy): SelectiveMediaDownloader {
    val context = LocalContext.current
    val container = (context.applicationContext as? PeekApplication)?.container
    var pendingPermissionContinuation by remember {
        mutableStateOf<CancellableContinuation<Boolean>?>(null)
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        pendingPermissionContinuation
            ?.takeIf(CancellableContinuation<Boolean>::isActive)
            ?.resume(granted)
        pendingPermissionContinuation = null
    }

    suspend fun ensureWritePermission(): Boolean {
        val needsLegacyPermission =
            Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE,
                ) != PackageManager.PERMISSION_GRANTED
        if (!needsLegacyPermission) return true
        return suspendCancellableCoroutine { continuation ->
            pendingPermissionContinuation?.cancel()
            pendingPermissionContinuation = continuation
            continuation.invokeOnCancellation {
                if (pendingPermissionContinuation === continuation) {
                    pendingPermissionContinuation = null
                }
            }
            permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }

    return remember(context, container, policy) {
        SelectiveMediaDownloader(
            policyProvider = { policy },
            execute = { requests ->
                val downloadUseCase = container?.downloadMedia
                    ?: return@SelectiveMediaDownloader SelectiveDownloadResult(
                        0,
                        0,
                        false,
                        requests.size,
                        "Download service unavailable.",
                    )
                if (!ensureWritePermission()) {
                    return@SelectiveMediaDownloader SelectiveDownloadResult(
                        0,
                        0,
                        false,
                        requests.size,
                        "Storage permission is required to save downloads.",
                    )
                }
                MediaDownloadPreferencesStore.downloadSelected(
                    context = context,
                    downloadMedia = downloadUseCase,
                    policy = policy,
                    requests = requests,
                )
            },
            showMessage = { message ->
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            },
        )
    }
}

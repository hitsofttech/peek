package com.mustafashakir.peek.ui.instagram

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mustafashakir.peek.data.instagram.AndroidInstagramPageLoader
import com.mustafashakir.peek.data.instagram.InstagramDirectPageLoader
import com.mustafashakir.peek.data.instagram.ParsedInstagramMedia
import com.mustafashakir.peek.data.instagram.PublicFeed
import com.mustafashakir.peek.data.instagram.PublishedFeed
import com.mustafashakir.peek.data.instagram.Story
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull

internal fun postedTime(seconds: Long): String {
    if (seconds !in 1L..(System.currentTimeMillis() / 1000)) return "Posting time unavailable"
    return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withZone(ZoneId.systemDefault()).format(Instant.ofEpochSecond(seconds))
}

internal class VideoSource(private val initial: String) {
    var video by mutableStateOf(initial)
        private set
    var failed by mutableStateOf(false)
        private set
    var generation by mutableStateOf(0)
        private set
    var media by mutableStateOf<ParsedInstagramMedia?>(null)
        private set
    var refreshedStory by mutableStateOf<Story?>(null)
        private set
    private var refreshed = false

    fun onPlaybackError() {
        video = ""
        if (refreshed) failed = true
    }

    fun retry() {
        failed = false
        refreshed = false
        video = initial
        generation++
    }

    suspend fun resolve(context: Context, url: String, story: Story?, userId: String?) {
        if (failed || video.isNotBlank()) return
        val fresh = withTimeoutOrNull(30_000L) {
            if (story != null && !story.isHighlight) {
                if (userId.isNullOrBlank()) return@withTimeoutOrNull null
                refreshedStory = attempt { PublicFeed.stories(userId).firstOrNull { it.id == story.id } }
                refreshedStory?.video
            } else {
                val slide = Uri.parse(url).getQueryParameter("img_index")?.toIntOrNull()
                val canonical = url.substringBefore('?')
                val expectedCode = Uri.parse(canonical).lastPathSegment
                for (loader in listOf(PublishedFeed, InstagramDirectPageLoader(), AndroidInstagramPageLoader(context))) {
                    if (loader === PublishedFeed && !PublishedFeed.supports(canonical)) continue
                    val post = attempt {
                        if (loader === PublishedFeed) PublishedFeed.profile()
                        loader.resolve(canonical)
                    } ?: continue
                    if (post.code.isNotBlank() && post.code != expectedCode) continue
                    val target = if (slide == null) post else post.carouselMedia.getOrNull(slide - 1) ?: continue
                    val stream = target.videoVersions.firstOrNull { it.url.startsWith("https://") } ?: continue
                    media = post.copy(videoVersions = listOf(stream), imageVersions = target.imageVersions ?: post.imageVersions)
                    return@withTimeoutOrNull stream.url
                }
                null
            }
        }
        currentCoroutineContext().ensureActive()
        refreshed = true
        video = fresh.orEmpty()
        failed = video.isBlank()
    }

    private suspend fun <T> attempt(load: suspend () -> T): T? = try {
        load()
    } catch (e: CancellationException) {
        currentCoroutineContext().ensureActive()
        null
    } catch (_: Exception) {
        null
    }
}

@Composable
internal fun rememberVideoSource(
    url: String,
    initial: String,
    active: Boolean,
    story: Story? = null,
    userId: String? = null,
): VideoSource {
    val context = LocalContext.current
    val source = remember(url, initial, active) { VideoSource(initial) }
    LaunchedEffect(source, source.video, source.generation, userId) {
        if (active) source.resolve(context, url, story, userId)
    }
    return source
}

@Composable
internal fun VideoStatus(source: VideoSource, modifier: Modifier = Modifier) {
    if (source.failed) {
        Box(modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.8f))
            .clickable(role = Role.Button, onClick = source::retry).padding(horizontal = 18.dp, vertical = 12.dp)) {
            Text("Video unavailable · Retry", color = Color.White, fontSize = 14.sp)
        }
    } else if (source.video.isBlank()) {
        CircularProgressIndicator(modifier.size(34.dp), color = Color.White, strokeWidth = 2.dp)
    }
}

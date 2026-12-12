package com.mustafashakir.peek.ui.instagram

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mustafashakir.peek.PeekApplication
import com.mustafashakir.peek.data.instagram.FeaturedReels
import com.mustafashakir.peek.data.instagram.PublishedFeed
import com.mustafashakir.peek.ui.components.CommentThread
import com.mustafashakir.peek.ui.model.ViewerPostUiModel
import com.mustafashakir.peek.ui.theme.Inter
import com.mustafashakir.peek.ui.theme.LocalInstagramColors
import kotlinx.coroutines.CancellationException

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InstagramCommentsSheet(url: String, onDismiss: () -> Unit) {
    val colors = LocalInstagramColors.current
    val container = (LocalContext.current.applicationContext as PeekApplication).container
    var post by remember(url) { mutableStateOf<ViewerPostUiModel?>(null) }
    var loading by remember(url) { mutableStateOf(true) }
    var failed by remember(url) { mutableStateOf(false) }
    var request by remember(url) { mutableIntStateOf(0) }
    LaunchedEffect(url, request) {
        loading = true
        failed = false
        try {
            val result = if (post == null) container.openLink(url) else container.loadMoreComments(url)
            post = container.viewerUiMapper.map(result.getOrThrow())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Keep earlier pages visible while the reader retries the failed page.
            failed = true
        } finally {
            loading = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.background,
        contentColor = colors.textPrimary,
    ) {
        val current = post
        val count = current?.commentCount ?: 0
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.75f)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (count > 0) "Comments ($count)" else "Comments",
                    fontFamily = Inter,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterEnd)) {
                    Text("Done", color = colors.accentBlue)
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                itemsIndexed(current?.comments.orEmpty()) { index, comment ->
                    CommentThread(comment, accentLine = index == 0)
                }
                if (current != null && current.comments.isEmpty() && !current.canLoadMoreComments) {
                    item {
                        val reason = when {
                            FeaturedReels.supports(url) -> "This featured video source does not provide comments."
                            PublishedFeed.supports(url) || current.authorName.removePrefix("@") == PublishedFeed.account ->
                                "This publisher does not provide comment text."
                            count > 0 -> "Instagram did not return these comments for public viewing."
                            else -> "No public comments available."
                        }
                        Text(reason, color = colors.textSecondary, modifier = Modifier.padding(20.dp))
                    }
                }
                item {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (failed) {
                            Text("Couldn’t load comments.", color = colors.textSecondary)
                        }
                        if (loading) {
                            CircularProgressIndicator(Modifier.size(26.dp), color = colors.accentBlue)
                        } else if (failed || current?.canLoadMoreComments == true) {
                            TextButton(onClick = { request++ }) {
                                Text(if (failed) "Retry" else "Load more comments", color = colors.accentBlue)
                            }
                        }
                    }
                }
            }
        }
    }
}

package com.mustafashakir.peek.ui.facebook

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.mustafashakir.peek.data.facebook.FacebookPublicPost

internal class FacebookDesktopRequest(val query: String) {
    val scrollState = LazyListState()
    var posts by mutableStateOf<List<FacebookPublicPost>>(emptyList())
    var loading by mutableStateOf(true)
    var failed by mutableStateOf(false)
}

@Composable
internal fun FacebookDesktopResults(
    request: FacebookDesktopRequest,
    palette: FacebookPalette,
    onRetry: () -> Unit,
    onOpen: (FacebookPublicPost) -> Unit,
    onPlay: (FacebookPublicPost) -> Unit,
) {
    LazyColumn(
        state = request.scrollState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (request.loading) {
                    CircularProgressIndicator(Modifier.size(24.dp), color = palette.metaBlue, strokeWidth = 2.dp)
                }
                Text(
                    text = when {
                        request.loading -> "Searching public Facebook posts…"
                        request.failed -> "Desktop search couldn’t load results."
                        request.posts.isEmpty() -> "No public Facebook posts were available for this search."
                        else -> "Public results for “${request.query}”"
                    },
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!request.loading && request.posts.isEmpty()) {
                    TextButton(onClick = onRetry) { Text("Retry", color = palette.metaBlue) }
                }
            }
        }
        items(request.posts, key = { it.permalink }) { post ->
            Column(
                modifier = Modifier.fillMaxWidth().background(palette.surface)
                    .clickable(role = Role.Button) { onOpen(post) }
                    .padding(start = 14.dp, end = 14.dp, top = 14.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (post.imageUrl.startsWith("https://")) {
                        AsyncImage(
                            model = post.imageUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(78.dp).clip(RoundedCornerShape(8.dp)),
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            post.pageName.ifBlank { post.title },
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(post.publicationTime, color = palette.textSecondary, fontSize = 12.sp)
                        if (post.body.isNotBlank() && post.body != post.pageName) {
                            Text(
                                post.body,
                                color = palette.textPrimary,
                                fontSize = 14.sp,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { onOpen(post) }) {
                        Text("Open on Facebook", color = palette.metaBlue)
                    }
                    if (post.videoUrl.isNotBlank()) {
                        TextButton(onClick = { onPlay(post) }) {
                            Text("Play video", color = palette.metaBlue, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

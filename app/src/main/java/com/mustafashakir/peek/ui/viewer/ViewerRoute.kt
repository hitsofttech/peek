package com.mustafashakir.peek.ui.viewer

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mustafashakir.peek.domain.usecase.DownloadMediaUseCase
import com.mustafashakir.peek.domain.usecase.PrepareMediaForSharingUseCase
import com.mustafashakir.peek.ui.actions.rememberPostActionCallbacks
import com.mustafashakir.peek.ui.model.ViewerUiState

@Composable
fun ViewerRoute(
    viewModel: ViewerViewModel,
    prepareMediaForSharing: PrepareMediaForSharingUseCase,
    downloadMedia: DownloadMediaUseCase,
    onBack: () -> Unit,
    onOpenMedia: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewerUiState by viewModel.uiState.collectAsStateWithLifecycle()
    val callbacks = rememberPostActionCallbacks(prepareMediaForSharing, downloadMedia)
    val context = LocalContext.current
    val store = remember(context) { context.getSharedPreferences("vista_ui_state", 0) }
    val url = (viewerUiState as? ViewerUiState.Content)?.post?.sourceUrl.orEmpty()
    val code = remember(url) {
        url.substringBefore('?').substringBefore('#').trimEnd('/').substringAfterLast('/')
    }
    fun codes(key: String) = store.getStringSet(key, emptySet()).orEmpty()
    fun toggle(key: String): Boolean {
        if (code.isBlank()) return false
        val current = codes(key)
        val enabled = code !in current
        store.edit().putStringSet(key, if (enabled) current + code else current - code).apply()
        return enabled
    }
    var liked by remember(code) { mutableStateOf(code in codes("liked_codes")) }
    var saved by remember(code) { mutableStateOf(code in codes("saved_codes")) }

    ViewerView(
        uiState = viewerUiState,
        onBack = onBack,
        onRefresh = viewModel::onRefresh,
        onLoadMoreComments = viewModel::onLoadMoreComments,
        onOpenMedia = onOpenMedia,
        onCopyLink = callbacks.onCopyLink,
        onCopyMedia = callbacks.onCopyMedia,
        onDownload = callbacks.onDownload,
        onShare = callbacks.onShare,
        liked = liked,
        saved = saved,
        onToggleLike = { liked = toggle("liked_codes") },
        onToggleSave = { saved = toggle("saved_codes") },
        modifier = modifier.fillMaxSize(),
    )
}

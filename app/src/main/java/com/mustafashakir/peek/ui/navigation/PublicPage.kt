package com.mustafashakir.peek.ui.navigation

import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

/** Open a public Instagram page when an incoming URL has no native screen yet. */
@Composable
internal fun PublicPage(url: String, back: () -> Unit, open: (String) -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        TextButton(onClick = back) { Text("Back") }
        AndroidView(modifier = Modifier.fillMaxSize(), factory = { context ->
            WebView(context).apply {
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.javaScriptEnabled = true
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        if (!request.isForMainFrame) return false
                        val next = request.url.toString()
                        return when (instagramDestination(next)) {
                            null -> true
                            is PublicPageKey -> false
                            else -> { open(next); true }
                        }
                    }
                }
                loadUrl(url)
            }
        }, onRelease = { it.stopLoading(); it.destroy() }, update = {})
    }
}

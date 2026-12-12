package com.mustafashakir.peek.ui.facebook

import android.webkit.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.mustafashakir.peek.data.facebook.isFacebookPage
import com.mustafashakir.peek.data.facebook.publicPageUrl
import com.mustafashakir.peek.ui.theme.LocalInstagramColors

@Composable
internal fun FacebookPublicPage(initial: String, back: () -> Unit) {
    val colors = LocalInstagramColors.current
    var page by rememberSaveable(initial) { mutableStateOf(initial.takeUnless { it == "https://www.facebook.com/" }) }
    var input by rememberSaveable(initial) { mutableStateOf(page.orEmpty()) }
    var invalid by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    fun submit() {
        val url = publicPageUrl(input)
        invalid = url == null
        if (url != null) {
            page = url
            reload++
        }
    }
    Column(Modifier.fillMaxSize().background(colors.background).safeDrawingPadding().imePadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = colors.textPrimary) }
            Text("Facebook public pages", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(input, { input = it; invalid = false }, modifier = Modifier.weight(1f),
                label = { Text("Page name or Facebook URL") }, isError = invalid, singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { submit() }))
            TextButton(onClick = ::submit) { Text("Open") }
        }
        Text(if (invalid) "Enter a page name or an HTTPS facebook.com link."
            else "Facebook controls which posts are visible without signing in.",
            modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        val url = page ?: return@Column
        key(url, reload) {
            var loading by remember { mutableStateOf(true) }
            var failed by remember { mutableStateOf(false) }
            var restricted by remember { mutableStateOf(false) }
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (failed) {
                Text(if (restricted) "Facebook requires sign-in for this page." else "Could not load the public page.", color = colors.textPrimary, modifier = Modifier.padding(12.dp))
                TextButton(onClick = { reload++ }) { Text("Retry") }
            } else AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    WebView(context).apply {
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.javaScriptEnabled = true
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                if (!request.isForMainFrame) return false
                                val external = !isFacebookPage(request.url.toString())
                                val login = !external && request.url.path.orEmpty().startsWith("/login")
                                if (login || (external && !request.hasGesture())) {
                                    restricted = login
                                    loading = false
                                    failed = true
                                }
                                return external || login
                            }
                            override fun onPageFinished(view: WebView, url: String) { loading = false }
                            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                                if (request.isForMainFrame) { loading = false; failed = true }
                            }
                            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                                if (request.isForMainFrame) {
                                    restricted = response.statusCode == 401 || response.statusCode == 403
                                    loading = false
                                    failed = true
                                }
                            }
                        }
                        if (isFacebookPage(url)) loadUrl(url)
                    }
                },
                onRelease = { it.stopLoading(); it.destroy() },
                update = {},
            )
        }
    }
}

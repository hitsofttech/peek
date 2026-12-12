package com.mustafashakir.peek

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.mustafashakir.peek.ui.navigation.PeekNavigation
import com.mustafashakir.peek.ui.theme.LocalInstagramColors
import com.mustafashakir.peek.ui.theme.PeekTheme
import com.mustafashakir.peek.ui.theme.ThemeMode

class MainActivity : ComponentActivity() {
    private val viewIntentUrl = mutableStateOf<String?>(null)
    private val viewIntentNonce = mutableStateOf(0L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        if (savedInstanceState == null) {
            extractViewUrl(intent)?.let {
                viewIntentUrl.value = it
                viewIntentNonce.value += 1L
            }
        }
        val container = (application as PeekApplication).container
        val uiPrefs = getSharedPreferences("vista_ui_state", MODE_PRIVATE)
        val initialMode = runCatching {
            ThemeMode.valueOf(uiPrefs.getString("theme_mode", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name)
        }.getOrDefault(ThemeMode.SYSTEM)

        setContent {
            var themeMode by remember { mutableStateOf(initialMode) }
            PeekTheme(
                themeMode = themeMode,
                onThemeModeChange = { next ->
                    themeMode = next
                    uiPrefs.edit().putString("theme_mode", next.name).apply()
                },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(LocalInstagramColors.current.background),
                ) {
                    PeekNavigation(container, viewIntentUrl, viewIntentNonce)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractViewUrl(intent)?.let {
            viewIntentUrl.value = it
            viewIntentNonce.value += 1L
        }
    }

    private fun extractViewUrl(intent: Intent?): String? {
        val extractor = com.mustafashakir.peek.domain.usecase.ExtractUrlFromTextUseCase()
        val raw = when (intent?.action) {
            Intent.ACTION_VIEW -> intent.dataString?.trim()
            Intent.ACTION_SEND -> extractor(intent.getStringExtra(Intent.EXTRA_TEXT))
                ?: extractor(intent.getStringExtra(Intent.EXTRA_SUBJECT))
            else -> null
        } ?: return null
        // Upgrade plain http:// instagram share links received from external apps to https://.
        return if (raw.startsWith("http://", ignoreCase = true) &&
            Regex("^http://(www\\.|m\\.)?(instagram\\.com|instagr\\.am)(/|$)", RegexOption.IGNORE_CASE).containsMatchIn(raw)
        ) {
            "https://" + raw.substringAfter("://")
        } else {
            raw
        }
    }
}

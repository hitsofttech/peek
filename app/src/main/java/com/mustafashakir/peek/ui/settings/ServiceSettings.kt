package com.mustafashakir.peek.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mustafashakir.peek.data.discovery.DiscoveryFeed
import com.mustafashakir.peek.data.discovery.Interests
import com.mustafashakir.peek.data.security.LocalKeys
import com.mustafashakir.peek.data.discovery.DesktopSearch
import com.mustafashakir.peek.data.discovery.SearchSite
import com.mustafashakir.peek.data.update.GithubUpdates
import com.mustafashakir.peek.data.update.Release
import com.mustafashakir.peek.data.update.UpdateError
import com.mustafashakir.peek.PeekApplication
import com.mustafashakir.peek.ui.theme.LocalInstagramColors
import java.io.File
import kotlinx.coroutines.*

internal enum class SettingsSection { GITHUB, RECOMMENDATIONS }

@Composable
internal fun ServiceSettings(service: SettingsSection, dismiss: () -> Unit) {
    val context = LocalContext.current
    val colors = LocalInstagramColors.current
    val keys = remember { LocalKeys(context) }
    val updates = service == SettingsSection.GITHUB
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(keys.has()) }
    // Never put a token in SavedState, navigation arguments or logs.
    var input by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }
    var release by remember { mutableStateOf<Release?>(null) }
    var verified by remember { mutableStateOf<File?>(null) }
    var scheduled by remember { mutableStateOf(DiscoveryFeed.enabled(context)) }
    var topics by remember { mutableStateOf(emptyList<String>()) }
    val status by DiscoveryFeed.status.collectAsStateWithLifecycle()

    fun runTask(task: suspend () -> Unit) {
        if (busy) return
        busy = true
        notice = ""
        scope.launch {
            try {
                task()
            } catch (e: CancellationException) {
                throw e
            } catch (e: UpdateError) {
                notice = e.reason
            } catch (_: java.security.GeneralSecurityException) {
                notice = "Could not open device storage. Remove and re-enter the key."
            } catch (_: Exception) {
                notice = "Could not finish. Check the network and try again."
            } finally {
                busy = false
            }
        }
    }

    suspend fun checkRelease() {
        release = null
        verified = null
        release = GithubUpdates.check(context)
        notice = release?.let { "Vista ${it.tag} available · ${it.size / 1_000_000} MB" } ?: "Vista is up to date."
    }
    LaunchedEffect(service) {
        if (updates && saved) runTask { checkRelease() }
        if (!updates) {
            val history = (context.applicationContext as PeekApplication).library.rankingHistory()
            topics = Interests.signals(history, System.currentTimeMillis()).entries
                .filter { it.value > 0 }.sortedByDescending { it.value }.take(5).map { it.key }
        }
    }

    Dialog(onDismissRequest = dismiss, properties = DialogProperties(
        usePlatformDefaultWidth = false, securePolicy = SecureFlagPolicy.SecureOn)) {
        Column(Modifier.fillMaxSize().background(colors.background).safeDrawingPadding().imePadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = dismiss) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = colors.textPrimary) }
                Text(if (updates) "App updates" else "Recommendations",
                    color = colors.textPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            HorizontalDivider(color = colors.divider)
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (updates) {
                    Text("Vista ${GithubUpdates.current(context)}", color = colors.textPrimary, fontWeight = FontWeight.Bold)
                    Text("Private releases from ${GithubUpdates.REPO}. Use a fine-grained token with read-only Contents access for this repository only.",
                        color = colors.textSecondary)
                    Text("Vista verifies the download, package name, signing certificate and upgrade version. Android asks before installing.",
                        color = colors.textSecondary)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Background refresh", Modifier.weight(1f), color = colors.textPrimary, fontWeight = FontWeight.Bold)
                        Switch(scheduled, onCheckedChange = {
                            scheduled = it
                            DiscoveryFeed.schedule(context, it)
                        })
                    }
                    Text("Every six hours when Android allows, Vista checks followed pages and Google Trends for your device region. Refresh also uses mobile data.",
                        color = colors.textSecondary)
                    Text("Topics on this device", color = colors.textPrimary, fontWeight = FontWeight.Bold)
                    Text(if (topics.isEmpty()) "Watch Reels to build your topic list." else topics.joinToString(" · "),
                        color = colors.textPrimary)
                    Text("Local ordering uses follows, likes, saves, watch duration and time of day. Clear watch history in your library to reset viewing signals.",
                        color = colors.textSecondary)
                    HorizontalDivider(color = colors.divider)
                    DesktopSearchOptions()
                }
                if (updates) {
                OutlinedTextField(
                    value = input, onValueChange = { input = it.take(512) },
                    label = { Text("GitHub token") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    enabled = !busy, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                    colors = OutlinedTextFieldDefaults.colors(unfocusedTextColor = colors.textPrimary,
                        focusedTextColor = colors.textPrimary, unfocusedLabelColor = colors.textSecondary),
                )
                if (saved) Text("A key is encrypted on this device.", color = colors.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(enabled = !busy && input.isNotBlank(), onClick = {
                        runTask {
                            val secret = input
                            if (!secret.trim().all { it.code in 33..126 }) {
                                notice = "Check the key for spaces or unsupported characters."
                                return@runTask
                            }
                            keys.save(secret)
                            input = ""
                            saved = true
                            checkRelease()
                        }
                    }) { Text(if (saved) "Replace key" else "Save key") }
                    if (saved) TextButton(enabled = !busy, onClick = {
                        runTask {
                            keys.save("")
                            verified = null
                            release = null
                            saved = false
                            input = ""
                            notice = "Key removed."
                        }
                    }) { Text("Remove key") }
                }
                }
                if (!updates) Text(status, color = colors.textSecondary)
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (notice.isNotEmpty()) Text(notice, color = colors.textPrimary)
                val candidate = release
                val apk = verified
                if (updates && candidate != null) {
                    Button(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = {
                        runTask {
                            if (apk == null) {
                                verified = GithubUpdates.download(context, candidate)
                                notice = "Verified Vista ${candidate.tag}. Ready to install."
                            } else if (!GithubUpdates.install(context, apk)) {
                                notice = "After allowing updates from Vista, return here and tap Install again."
                            }
                        }
                    }) { Text(if (apk == null) "Download update" else "Install update") }
                }
                Button(modifier = Modifier.fillMaxWidth(), enabled = !busy && (!updates || saved), onClick = {
                    runTask { if (updates) checkRelease() else DiscoveryFeed.refresh(context) }
                }) { Text(if (updates) "Check for updates" else "Refresh now") }
            }
        }
    }
}

@Composable
private fun DesktopSearchOptions() {
    val context = LocalContext.current
    val colors = LocalInstagramColors.current
    val prefs = remember { context.getSharedPreferences("vista_discovery", 0) }
    var search by remember { mutableStateOf(prefs.getBoolean("search", true)) }
    var selected by remember { mutableStateOf(DesktopSearch.site(context)) }
    var custom by remember { mutableStateOf(DesktopSearch.template(context)) }
    var message by remember { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Search for new videos", Modifier.weight(1f), color = colors.textPrimary, fontWeight = FontWeight.Bold)
        Switch(search, onCheckedChange = {
            search = it
            prefs.edit().putBoolean("search", it).apply()
        })
    }
    Text("Explore, Facebook and feed refresh use desktop browser results. Video discovery sends a topic, a trend or a followed name to the selected site. Your watch log stays on the device.",
        color = colors.textSecondary)
    Text("Desktop search site", fontWeight = FontWeight.Bold, color = colors.textPrimary)
    SearchSite.entries.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { site ->
                FilterChip(selected == site, onClick = {
                    selected = site
                    message = ""
                    if (site != SearchSite.CUSTOM) DesktopSearch.select(context, site, "")
                }, label = { Text(site.label) }, modifier = Modifier.weight(1f))
            }
        }
    }
    if (selected == SearchSite.CUSTOM) {
        OutlinedTextField(custom, { custom = it.take(2048) }, label = { Text("HTTPS search URL") },
            placeholder = { Text("https://example.org/search?q={query}") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Text("Use {query} where the search text goes. Choose a site you trust.", color = colors.textSecondary)
        OutlinedButton(onClick = {
            message = if (DesktopSearch.select(context, selected, custom)) "Search site saved."
                else "Enter a valid HTTPS URL with one {query}."
        }) { Text("Save site") }
        if (message.isNotEmpty()) Text(message, color = colors.textSecondary)
    }
}

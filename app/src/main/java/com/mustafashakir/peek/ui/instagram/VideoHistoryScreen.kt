package com.mustafashakir.peek.ui.instagram

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.mustafashakir.peek.PeekApplication
import com.mustafashakir.peek.ui.theme.LocalInstagramColors
import java.text.DateFormat
import java.util.Date

@Composable
internal fun VideoHistoryScreen(owner: String?, back: () -> Unit, open: (String) -> Unit) {
    val colors = LocalInstagramColors.current
    val library = (LocalContext.current.applicationContext as PeekApplication).library
    var history by rememberSaveable(owner) { mutableStateOf(owner == null) }
    var confirming by remember { mutableStateOf(false) }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text("Clear watch history?") },
            text = { Text("This removes local viewing times" + (owner?.let { " for @$it" } ?: "") +
                ". Account video links stay in your library.") },
            confirmButton = { TextButton(onClick = {
                library.clearHistory(owner)
                confirming = false
            }) { Text("Clear") } },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text("Cancel") } },
        )
    }
    val date = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.MEDIUM) }
    Column(Modifier.fillMaxSize().background(colors.background).safeDrawingPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = colors.textPrimary) }
            Text(owner?.let { "@$it" } ?: "Video history", style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f))
            if (history) TextButton(onClick = { confirming = true }) { Text("Clear") }
        }
        TabRow(selectedTabIndex = if (history) 0 else 1) {
            Tab(selected = history, onClick = { history = true }, text = { Text("Watched") })
            Tab(selected = !history, onClick = { history = false }, text = { Text("Video links") })
        }
        key(owner, history) {
            val flow = remember { library.videos(history, owner) }
            val records by flow.collectAsStateWithLifecycle(initialValue = null)
            val rows = records
            when {
                rows == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                rows.isEmpty() -> Text(
                    if (history) "Videos appear here when they start playing." else "No public video links have been found yet.",
                    color = colors.textSecondary, modifier = Modifier.padding(18.dp))
                else -> LazyColumn {
                    items(rows, key = { it.id }) { row ->
                        Row(Modifier.fillMaxWidth().clickable { open(row.url) }.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            AsyncImage(row.image, null, Modifier.size(68.dp, 84.dp).clip(RoundedCornerShape(8.dp))
                                .background(colors.surfaceVariant), contentScale = ContentScale.Crop)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("@${row.owner}", fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                                Text(row.title.ifBlank { row.url }, maxLines = 2, overflow = TextOverflow.Ellipsis, color = colors.textPrimary,
                                    style = MaterialTheme.typography.bodyMedium)
                                Text((if (history) "Watched " else "Indexed ") + date.format(Date(row.time)),
                                    style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

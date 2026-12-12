package com.mustafashakir.peek.ui.instagram

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.mustafashakir.peek.PeekApplication
import com.mustafashakir.peek.data.instagram.VideoRecord
import com.mustafashakir.peek.data.media.DownloadMediaType
import com.mustafashakir.peek.data.media.SelectiveDownloadRequest
import com.mustafashakir.peek.domain.model.RemoteMediaKind
import com.mustafashakir.peek.ui.theme.Inter
import com.mustafashakir.peek.ui.theme.LocalInstagramColors
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

@Composable
internal fun VideoHistoryScreen(owner: String?, back: () -> Unit, open: (String) -> Unit) {
    val colors = LocalInstagramColors.current
    val library = (LocalContext.current.applicationContext as? PeekApplication)?.library
    val scope = rememberCoroutineScope()
    val (mediaPolicy, _) = rememberMediaDownloadPolicy()
    val downloader = rememberSelectiveMediaDownloader(mediaPolicy)

    var history by rememberSaveable(owner) { mutableStateOf(owner == null) }
    var confirming by remember { mutableStateOf(false) }
    var selectionMode by rememberSaveable(owner) { mutableStateOf(false) }
    var selectedIds by remember(owner, history) { mutableStateOf(emptySet<Long>()) }
    var downloadingBatch by remember { mutableStateOf(false) }

    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            containerColor = colors.surfaceElevated,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = {
                Text(
                    text = "Clear watch history?",
                    fontFamily = Inter,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                )
            },
            text = {
                Text(
                    text = "This removes local viewing times" + (owner?.let { " for @$it" } ?: "") +
                        ". Account video links stay in your library.",
                    fontFamily = Inter,
                    fontSize = 14.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        library?.clearHistory(owner)
                        confirming = false
                    },
                ) {
                    Text("Clear", color = colors.likeRed, fontFamily = Inter, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) {
                    Text("Cancel", color = colors.textPrimary, fontFamily = Inter, fontWeight = FontWeight.Medium)
                }
            },
        )
    }

    val date = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.MEDIUM) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Instagram-styled Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = back)
                    .semantics { contentDescription = "Back" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (selectionMode) {
                    "${selectedIds.size} selected"
                } else {
                    owner?.let { "@$it" } ?: "Reels & Stories library"
                },
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = Inter, fontSize = 18.sp, fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = {
                    if (selectionMode) {
                        selectionMode = false
                        selectedIds = emptySet()
                    } else {
                        selectionMode = true
                    }
                },
            ) {
                Text(
                    text = if (selectionMode) "Cancel" else "Select",
                    color = colors.accentBlue,
                    fontFamily = Inter,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (history && !selectionMode) {
                TextButton(onClick = { confirming = true }) {
                    Text(
                        text = "Clear",
                        color = colors.textSecondary,
                        fontFamily = Inter,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Authentic Instagram Two-Tab Strip
        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
        Row(modifier = Modifier.fillMaxWidth().height(44.dp)) {
            listOf("Watched" to true, "Video links" to false).forEach { (title, isWatchedTab) ->
                val selected = history == isWatchedTab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                            onClick = {
                                history = isWatchedTab
                                selectedIds = emptySet()
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = title,
                        color = if (selected) colors.textPrimary else colors.textSecondary,
                        style = TextStyle(
                            fontFamily = Inter,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                    )
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(1.8.dp)
                                .background(colors.textPrimary),
                        )
                    }
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)

        // Compact active preference summary banner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surfaceElevated)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Download rule: ${mediaPolicy.scope.label}" +
                    if (mediaPolicy.wifiOnlyDownloads) " · Wi-Fi only" else "",
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                modifier = Modifier.weight(1f),
            )
            if (selectionMode) {
                Text(
                    text = "Tap items to select",
                    color = colors.accentBlue,
                    style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)

        key(owner, history) {
            val flow = remember(library) { library?.videos(history, owner) }
            val records by (flow?.collectAsStateWithLifecycle(initialValue = null)
                ?: remember { mutableStateOf(emptyList()) })
            val rows = records
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    rows == null -> LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(2.5.dp),
                        color = colors.accentBlue,
                        trackColor = colors.surfaceVariant,
                    )

                    rows.isEmpty() -> Box(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (history) {
                                "Watched Reels and Stories appear here when playback starts."
                            } else {
                                "No public Reel or Story links have been indexed yet."
                            },
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center,
                            style = TextStyle(fontFamily = Inter, fontSize = 14.sp, lineHeight = 20.sp),
                        )
                    }

                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 6.dp, bottom = if (selectionMode) 84.dp else 16.dp),
                    ) {
                        items(rows, key = { it.id }) { row ->
                            val isStory = row.url.contains("/stories/")
                            val mediaType = if (isStory) DownloadMediaType.STORY else DownloadMediaType.REEL
                            val allowedByPolicy = mediaPolicy.allows(mediaType)
                            val isChecked = row.id in selectedIds
                            VideoLibraryRow(
                                row = row,
                                history = history,
                                isStory = isStory,
                                allowedByPolicy = allowedByPolicy,
                                selectionMode = selectionMode,
                                isSelected = isChecked,
                                formattedTime = date.format(Date(row.time)),
                                onClick = {
                                    if (selectionMode) {
                                        selectedIds = if (isChecked) selectedIds - row.id else selectedIds + row.id
                                    } else {
                                        open(row.url)
                                    }
                                },
                            )
                        }
                    }
                }

                // Bottom Selective Download Bar when items are being selected
                if (selectionMode && !rows.isNullOrEmpty()) {
                    val selectedRows = rows.filter { it.id in selectedIds }
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(colors.surfaceElevated)
                            .border(0.5.dp, colors.divider)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selectedRows.isNotEmpty() && !downloadingBatch) colors.accentBlue else colors.surfaceVariant,
                                )
                                .clickable(
                                    enabled = selectedRows.isNotEmpty() && !downloadingBatch,
                                    role = Role.Button,
                                ) {
                                    downloadingBatch = true
                                    scope.launch {
                                        try {
                                            val requests = selectedRows.map { rec ->
                                                val isStory = rec.url.contains("/stories/")
                                                val resolvedVideo = downloader.resolveVideoUrlForLink(rec.url)
                                                val mediaUrl = resolvedVideo.ifBlank { rec.image }
                                                SelectiveDownloadRequest(
                                                    id = "lib_${rec.id}",
                                                    mediaUrl = mediaUrl,
                                                    kind = if (resolvedVideo.isNotBlank()) RemoteMediaKind.Video else RemoteMediaKind.Image,
                                                    type = if (isStory) DownloadMediaType.STORY else DownloadMediaType.REEL,
                                                )
                                            }
                                            val result = downloader.downloadBatch(requests)
                                            if (result.savedCount > 0) {
                                                selectedIds = emptySet()
                                                selectionMode = false
                                            }
                                        } finally {
                                            downloadingBatch = false
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (downloadingBatch) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Downloading selected…",
                                        color = Color.White,
                                        style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                                    )
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = null,
                                        tint = if (selectedRows.isNotEmpty()) colors.onAccentBlue else colors.textSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = if (selectedRows.isEmpty()) {
                                            "Select Reels or Stories to download"
                                        } else {
                                            "Download selected (${selectedRows.size})"
                                        },
                                        color = if (selectedRows.isNotEmpty()) colors.onAccentBlue else colors.textSecondary,
                                        style = TextStyle(fontFamily = Inter, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoLibraryRow(
    row: VideoRecord,
    history: Boolean,
    isStory: Boolean,
    allowedByPolicy: Boolean,
    selectionMode: Boolean,
    isSelected: Boolean,
    formattedTime: String,
    onClick: () -> Unit,
) {
    val colors = LocalInstagramColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isSelected) colors.accentBlueContainer.copy(alpha = 0.45f) else Color.Transparent)
            .clickable(role = if (selectionMode) Role.Checkbox else Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selectionMode) {
            Icon(
                imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = if (isSelected) "Selected" else "Not selected",
                tint = if (isSelected) colors.accentBlue else colors.textSecondary,
                modifier = Modifier.size(22.dp),
            )
        }
        Box(
            modifier = Modifier
                .size(66.dp, 86.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.shimmerBase),
            contentAlignment = Alignment.Center,
        ) {
            ShimmerBox(Modifier.fillMaxSize())
            AsyncImage(
                model = row.image,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        if (isStory) Color(0xFFD62976).copy(alpha = 0.88f)
                        else Color.Black.copy(alpha = 0.68f),
                    )
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            ) {
                Text(
                    text = if (isStory) "STORY" else "REEL",
                    color = Color.White,
                    style = TextStyle(fontFamily = Inter, fontSize = 9.sp, fontWeight = FontWeight.Bold),
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.58f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "@${row.owner}",
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        fontFamily = Inter,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                if (selectionMode && !allowedByPolicy) {
                    Text(
                        text = "Blocked by prefs",
                        color = colors.likeRed,
                        style = TextStyle(fontFamily = Inter, fontSize = 10.5.sp, fontWeight = FontWeight.Medium),
                    )
                }
            }
            Text(
                text = row.title.ifBlank { row.url },
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = Inter, fontSize = 13.sp, lineHeight = 17.5.sp),
            )
            Text(
                text = (if (history) "Watched " else "Indexed ") + formattedTime,
                color = colors.textSecondary,
                style = TextStyle(fontFamily = Inter, fontSize = 11.5.sp),
            )
        }
    }
}

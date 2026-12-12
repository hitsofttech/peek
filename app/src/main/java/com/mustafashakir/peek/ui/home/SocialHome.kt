package com.mustafashakir.peek.ui.home

import com.mustafashakir.peek.domain.model.*
import com.mustafashakir.peek.data.instagram.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.People
import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil3.compose.AsyncImage
import kotlinx.coroutines.*
import java.io.IOException

private val ink = Color(0xff1b2422)
private val paper = Color(0xfffafaf7)
private val accent = Color(0xff006951)

@Composable
internal fun SocialHome(recents: List<RecentContent>, profile: String?, storyOwner: String?, storyId: String?, open: (String) -> Unit, back: () -> Unit,
    loadProfile: suspend (String) -> Profile = PublicFeed::profile,
    loadStories: suspend (String) -> List<Story> = PublicFeed::stories,
) {
    val context = LocalContext.current
    val store = remember { context.getSharedPreferences("local_following", 0) }
    var follows by remember { mutableStateOf(store.getStringSet("accounts", emptySet()).orEmpty().toSet()) }
    DisposableEffect(store) {
        val observer = android.content.SharedPreferences.OnSharedPreferenceChangeListener { prefs, changed ->
            if (changed == "accounts") follows = prefs.getStringSet(changed, emptySet()).orEmpty().toSet()
        }
        store.registerOnSharedPreferenceChangeListener(observer)
        onDispose { store.unregisterOnSharedPreferenceChangeListener(observer) }
    }
    val clipboard = androidx.compose.ui.platform.LocalClipboard.current
    val scope = rememberCoroutineScope()
    var pasteError by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf("Home") }
    var query by rememberSaveable { mutableStateOf("") }
    var generation by remember { mutableIntStateOf(0) }
    val names = when {
        storyOwner != null -> (listOf(storyOwner) + follows.sorted() + PublicFeed.suggestions).distinct()
        profile != null -> listOf(profile)
        else -> (follows.sorted() + PublicFeed.suggestions).distinct()
    }
    val profiles = remember(names, generation) { mutableStateMapOf<String, Profile>() }
    val stories = remember(names, generation) { mutableStateMapOf<String, List<Story>>() }
    val failedStories = remember(names, generation) { mutableStateListOf<String>() }
    LaunchedEffect(names, generation) {
        names.chunked(3).forEach { group ->
            coroutineScope { group.forEach { name -> launch {
                val user = loadProfile(name)
                profiles[name] = user
                if (user.accessible && user.id.matches(Regex("[0-9]+"))) {
                    try { stories[name] = loadStories(user.id) }
                    catch (e: IOException) { failedStories.add(name) }
                    catch (e: org.json.JSONException) { failedStories.add(name) }
                } else failedStories.add(name)
            } } }
        }
    }
    val accounts = names.mapNotNull { profiles[it] }
    val liveFeed = (0 until (accounts.maxOfOrNull { it.items.size } ?: 0)).flatMap { i ->
        accounts.mapNotNull { a -> a.items.getOrNull(i)?.let { a to it } }
    }
    val cached = recents.mapNotNull { recent ->
        val content = recent.content ?: return@mapNotNull null
        val meta = content.sourceMetadata as? InstagramMetadata ?: return@mapNotNull null
        if (profile != null && !profile.equals(meta.authorUsername, true)) return@mapNotNull null
        val picture = (content.thumbnail as? MediaLocation.Remote)?.url.orEmpty()
        val post = FeedItem(meta.code, picture, content.title, content.kind == LinkKind.Video,
            meta.videoVariants.firstOrNull()?.url.orEmpty())
        Profile(meta.authorUsername, meta.authorProfilePictureUrl.orEmpty(), emptyList(), meta.authorId, true) to post
    }
    val featured = FeaturedReels.entries.filter { profile == null || profile == it.first.name }
    val feed = (liveFeed + cached + featured).distinctBy { it.second.code }
        .sortedByDescending { it.first.name in follows }
    val storyList = names.flatMap { name -> stories[name].orEmpty().map { name to it } }
    Surface(color = paper, contentColor = ink, modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
        Column {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (profile != null || storyOwner != null) TextButton(onClick = back) { Text("Back") }
                Text(profile?.let { "@$it" } ?: "Vista", Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
                if (profile != null) TextButton(onClick = {
                    follows = if (profile in follows) follows - profile else follows + profile
                    store.edit().putStringSet("accounts", follows).apply()
                }) { Text(if (profile in follows) "Following" else "Follow") }
                if (profile == null && storyOwner == null) IconButton(onClick = {
                    scope.launch {
                        val data = clipboard.getClipEntry()?.clipData
                        val raw = data?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)
                        val link = com.mustafashakir.peek.domain.usecase.ExtractUrlFromTextUseCase()(raw)
                        pasteError = link == null || Uri.parse(link).host !in setOf("instagram.com", "www.instagram.com")
                        if (!pasteError && link != null) open(link)
                    }
                }) { Icon(Icons.Outlined.ContentPaste, contentDescription = "Paste from clipboard") }
                TextButton(onClick = { generation++ }) { Text("Refresh") }
            }
            if (pasteError) Text("Copy a valid web link, then try again", Modifier.padding(horizontal = 12.dp))
            if (storyOwner != null) {
                val start = storyList.indexOfFirst { it.first == storyOwner && (storyId == null || it.second.id == storyId) }
                if (start < 0) {
                    Text(if (storyOwner !in stories && storyOwner !in failedStories) "Loading stories…" else "This story is unavailable without login.", Modifier.padding(16.dp))
                } else key(storyOwner, storyId) {
                    val pager = rememberPagerState(initialPage = start) { storyList.size }
                    HorizontalPager(pager, key = { storyList[it].first + "/" + storyList[it].second.id }) { i ->
                        val (name, item) = storyList[i]
                        Column { Text("@$name · ${i + 1} / ${storyList.size}"); Media(item.image, item.video, i == pager.settledPage, Modifier.fillMaxSize()) }
                    }
                }
            } else {
                Box(Modifier.weight(1f)) { Column {
                if (profile == null && tab == "Accounts") {
                    if (android.os.Build.VERSION.SDK_INT >= 31) TextButton(onClick = {
                        val settings = android.content.Intent(android.provider.Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS,
                            Uri.parse("package:" + context.packageName))
                        context.startActivity(settings)
                    }) { Text("Set up Instagram links") }
                    val name = query.trim().removePrefix("@").lowercase()
                    OutlinedTextField(query, { query = it }, label = { Text("Instagram username") }, singleLine = true, modifier = Modifier.padding(12.dp))
                    TextButton(enabled = PublicFeed.handle.matches(name), onClick = { open("https://www.instagram.com/$name/") }) { Text("Open profile") }
                    LazyColumn { items(names) { n -> TextButton(onClick = { open("https://www.instagram.com/$n/") }) { Text("@$n" + if (n in follows) " · Following" else "") } } }
                } else if (profile == null && tab == "Reels") {
                    val reels = feed.filter { it.second.reel }
                    if (reels.isEmpty()) Text(if (accounts.size < names.size) "Loading reels…" else "No public reels available.", Modifier.padding(16.dp))
                    else {
                        val pager = rememberPagerState { reels.size }
                        VerticalPager(pager, key = { reels[it].second.code }) { i ->
                            val (author, post) = reels[i]
                            Column { TextButton(onClick = { open(post.url) }) { Text("@${author.name} · Open reel") }
                                Text(post.caption, Modifier.padding(horizontal = 12.dp), maxLines = 3)
                                val active = pager.settledPage == i
                                var video by remember(post.url, post.video) { mutableStateOf(post.video) }
                                LaunchedEffect(active, post.url) {
                                    if (active && video.isBlank()) {
                                        try {
                                            video = com.mustafashakir.peek.data.instagram.InstagramDirectPageLoader()
                                                .resolve(post.url).videoVersions.firstOrNull()?.url.orEmpty()
                                        } catch (e: CancellationException) { throw e }
                                        catch (e: Exception) { /* The preview and post viewer remain available. */ }
                                    }
                                }
                                Media(post.image, video, active, Modifier.fillMaxSize()) }
                        }
                    }
                } else LazyColumn {
                    item { Text("Stories", Modifier.padding(12.dp), style = MaterialTheme.typography.titleMedium) }
                    item { LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(names.filter { stories[it].orEmpty().isNotEmpty() }) { n ->
                            Column(Modifier.clickable { open("https://www.instagram.com/stories/$n/") }, horizontalAlignment = Alignment.CenterHorizontally) {
                                AsyncImage(profiles[n]?.avatar, n, Modifier.size(58.dp).clip(CircleShape).background(accent), contentScale = ContentScale.Crop)
                                Text(n)
                            }
                        }
                    } }
                    if (storyList.isEmpty()) item { Text(if (stories.size + failedStories.size < names.size) "Checking public stories…" else "No stories available without login.", Modifier.padding(horizontal = 12.dp)) }
                    item { Text(if (profile == null) "For you" else "Posts", Modifier.padding(12.dp), style = MaterialTheme.typography.headlineSmall) }
                    if (feed.isEmpty()) item { Text(if (accounts.size < names.size) "Loading public posts…" else profiles[profile]?.message ?: "No public posts available. Try another account or refresh.", Modifier.padding(12.dp)) }
                    items(feed, key = { it.first.name + it.second.code }) { (author, post) ->
                        TextButton(onClick = { open("https://www.instagram.com/${author.name}/") }) { Text(if (author.name == PublishedFeed.account) "@${author.name} · Publisher feed" else "@${author.name}") }
                        AsyncImage(post.image, post.caption.ifBlank { "Open post" }, Modifier.fillMaxWidth().aspectRatio(1f).clickable { open(post.url) }, contentScale = ContentScale.Crop)
                        Text(post.caption, Modifier.padding(12.dp), maxLines = 3)
                    }
                }
                } }
                if (profile == null) NavigationBar(containerColor = paper) {
                    listOf("Home" to Icons.Outlined.Home, "Reels" to Icons.Outlined.Movie, "Accounts" to Icons.Outlined.People).forEach { (title, icon) ->
                        NavigationBarItem(selected = tab == title, onClick = { tab = title },
                            icon = { Icon(icon, contentDescription = null) }, label = { Text(title) })
                    }
                }
            }
        }
    }
}

@Composable
private fun Media(image: String, video: String, active: Boolean, modifier: Modifier) {
    var failed by remember(video) { mutableStateOf(false) }
    if (failed) {
        Box(modifier, contentAlignment = Alignment.Center) { Text("Video unavailable") }
        return
    }
    if (video.isBlank() || !active) AsyncImage(image, "Media preview", modifier, contentScale = ContentScale.Fit)
    else key(video) { AndroidView(factory = { ctx ->
        VideoView(ctx).apply {
            setOnErrorListener { _, _, _ -> failed = true; true }
            setVideoURI(Uri.parse(video))
            setOnPreparedListener { it.isLooping = true; start() }
        }
    }, modifier = modifier, onRelease = { it.stopPlayback() }, update = {}) }
}

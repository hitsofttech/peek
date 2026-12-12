package com.mustafashakir.peek.data.instagram

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.StateFlow

internal data class VideoRecord(
    val id: Long,
    val owner: String,
    val url: String,
    val title: String,
    val image: String,
    val time: Long,
)

/** Permanent post links outlive signed media URLs. Playback events are separate from discovery. */
internal class VideoLibrary(context: Context, database: String? = "vista.db") : SQLiteOpenHelper(context, database, null, 3) {
    private val appContext = context.applicationContext
    private val desktopWebLoader by lazy { DesktopWebProfileLoader(appContext) }
    private val io = Dispatchers.IO.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + io)
    private val changes = MutableStateFlow(0L)

    // Each account has one in-flight crawl, even when the user opens its library mid-sync.
    // Only the first page blocks Story discovery. Completed crawls expire from RAM shortly.
    private val sessions = mutableMapOf<String, MutableStateFlow<Profile?>>()
    private val fullSync = mutableSetOf<String>()
    private val running = mutableSetOf<String>()
    private val scanningWeb = MutableStateFlow<Set<String>>(emptySet())
    private val network = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())

    val activeDesktopScans: StateFlow<Set<String>> get() = scanningWeb

    @androidx.annotation.MainThread
    fun sync(name: String, refresh: Boolean, includeOlder: Boolean): StateFlow<Profile?> {
        val cleanName = name.trim().removePrefix("@").lowercase()
        sessions[cleanName]?.let { if ((!includeOlder || cleanName in fullSync) && (cleanName in running || !refresh)) return it }
        val state = MutableStateFlow<Profile?>(null)
        sessions[cleanName] = state
        if (includeOlder) fullSync += cleanName else fullSync -= cleanName
        running += cleanName
        network.launch {
            try {
                val posts = linkedMapOf<String, FeedItem>()
                var latestProfile = PublicFeed.sync(cleanName, includeOlder) { page ->
                    index(page.items.map { page to it })
                    page.items.forEach { posts[it.code] = it }
                    state.value = page.copy(items = posts.values.toList())
                }

                // Merge any locally indexed items already stored in vista.db for this owner
                val cachedEntries = runCatching { cached(setOf(cleanName), emptySet()) }.getOrDefault(emptyList())
                var fallbackAvatar = latestProfile.avatar
                cachedEntries.forEach { (cachedAuthor, cachedItem) ->
                    if (fallbackAvatar.isBlank() && cachedAuthor.avatar.isNotBlank()) {
                        fallbackAvatar = cachedAuthor.avatar
                    }
                    val existing = posts[cachedItem.code]
                    if (existing == null) {
                        posts[cachedItem.code] = cachedItem
                    }
                }
                if (posts.isNotEmpty() && (!latestProfile.accessible || latestProfile.items.size < posts.size)) {
                    latestProfile = latestProfile.copy(
                        avatar = fallbackAvatar,
                        items = posts.values.toList(),
                        accessible = true,
                    )
                }
                state.value = latestProfile

                // If bare HTTP failed or returned zero Reels for a non-private account, run Desktop WebView extraction!
                val hasReels = posts.values.any { it.reel || it.video.isNotBlank() || it.children.isNotEmpty() }
                val shouldRunDesktopWeb = cleanName != PublishedFeed.account &&
                    !latestProfile.privateAccount &&
                    (includeOlder || refresh || !latestProfile.accessible || !hasReels)
                if (shouldRunDesktopWeb) {
                    scanningWeb.update { it + cleanName }
                    try {
                        val desktopProfile = desktopWebLoader.loadProfile(cleanName)
                        if (desktopProfile != null) {
                            if (desktopProfile.privateAccount && posts.isEmpty()) {
                                latestProfile = desktopProfile
                                state.value = latestProfile
                            } else if (desktopProfile.items.isNotEmpty()) {
                                index(desktopProfile.items.map { desktopProfile to it })
                                val merged = DesktopWebProfileLoader.mergeProfiles(
                                    latestProfile.copy(items = posts.values.toList()),
                                    desktopProfile,
                                )
                                latestProfile = merged
                                state.value = merged
                            }
                        }
                    } finally {
                        scanningWeb.update { it - cleanName }
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w("VideoLibrary", "Public sync failed", error)
                if (state.value == null) state.value = Profile(cleanName, "", emptyList(), "", false, "Could not load this profile.")
            } finally {
                scanningWeb.update { it - cleanName }
                if (sessions[cleanName] === state) running -= cleanName
            }
            delay(90_000)
            if (sessions[cleanName] === state) {
                sessions.remove(cleanName)
                fullSync -= cleanName
            }
        }
        return state
    }

    fun clearHistory(owner: String?) = write { db ->
        if (owner == null) db.delete("watches", null, null)
        else db.delete("watches", "owner = ?", arrayOf(owner))
    }

    suspend fun rankingHistory(): List<ReelRanking.History> = withContext(io) {
        readableDatabase.rawQuery(
            """SELECT owner, url, watched, title, played_ms, finished FROM watches
               WHERE url NOT LIKE '%/stories/%' ORDER BY watched DESC, id DESC LIMIT 500""", null,
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val url = cursor.getString(1)
                    val code = url.substringBefore('?').trimEnd('/').substringAfterLast('/') +
                        url.substringAfter("?img_index=", "").toIntOrNull()?.let { "_slide_$it" }.orEmpty()
                    add(ReelRanking.History(cursor.getString(0).lowercase(), code, cursor.getLong(2),
                        cursor.getString(3).orEmpty(), cursor.getLong(4), cursor.getInt(5) == 1, url))
                }
            }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE media (
            owner TEXT COLLATE NOCASE NOT NULL, code TEXT NOT NULL, url TEXT NOT NULL,
            avatar TEXT, image TEXT, title TEXT, video TEXT, reel INTEGER NOT NULL,
            discovered INTEGER NOT NULL, PRIMARY KEY(owner,code))""")
        db.execSQL("""CREATE TABLE watches (
            id INTEGER PRIMARY KEY, owner TEXT COLLATE NOCASE NOT NULL,
            url TEXT NOT NULL, title TEXT, image TEXT, watched INTEGER NOT NULL)""")
        db.execSQL("CREATE INDEX watch_time ON watches(watched DESC)")
        addCarouselTable(db)
        addPlaybackFields(db)
    }

    private fun addPlaybackFields(db: SQLiteDatabase) {
        db.execSQL("ALTER TABLE media ADD COLUMN posted INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE watches ADD COLUMN played_ms INTEGER NOT NULL DEFAULT -1")
        db.execSQL("ALTER TABLE watches ADD COLUMN finished INTEGER NOT NULL DEFAULT 0")
    }

    private fun addCarouselTable(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE carousel_videos (
            owner TEXT COLLATE NOCASE NOT NULL, url TEXT NOT NULL, title TEXT, image TEXT, video TEXT,
            discovered INTEGER NOT NULL, PRIMARY KEY(owner,url))""")
        db.execSQL("CREATE INDEX media_url ON media(url)")
        db.execSQL("CREATE INDEX carousel_url ON carousel_videos(url)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) addCarouselTable(db)
        if (oldVersion < 3) addPlaybackFields(db)
    }

    private fun write(operation: (SQLiteDatabase) -> Unit) {
        scope.launch {
            try {
                val db = writableDatabase
                db.beginTransaction()
                try {
                    operation(db)
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
                changes.update { it + 1 }
            } catch (error: android.database.SQLException) {
                Log.e("VideoLibrary", "Unable to store media", error)
            }
        }
    }

    fun index(entries: List<Pair<Profile, FeedItem>>) {
        if (entries.isEmpty()) return
        val now = System.currentTimeMillis()
        write { db ->
            entries.forEach { (author, post) ->
                val values = ContentValues().apply {
                    put("owner", author.name.lowercase())
                    put("code", post.code)
                    put("url", post.url)
                    put("title", post.caption)
                    put("image", post.image)
                    put("video", post.video)
                    put("avatar", author.avatar)
                    put("reel", if (post.reel || post.video.isNotBlank()) 1 else 0)
                    put("discovered", now)
                }
                if (post.postedAtSeconds > 0) values.put("posted", post.postedAtSeconds)
                if (db.insertWithOnConflict("media", null, values, SQLiteDatabase.CONFLICT_IGNORE) == -1L) {
                    // A thin discovery link must not overwrite a working stream or publication date.
                    if (post.video.isBlank()) values.remove("video")
                    if (post.image.isBlank()) values.remove("image")
                    if (post.caption.isBlank()) values.remove("title")
                    if (author.avatar.isBlank()) values.remove("avatar")
                    if (post.video.isBlank() && !post.reel) {
                        values.remove("reel")
                        values.remove("url")
                    }
                    db.update("media", values, "owner=? AND code=?", arrayOf(author.name, post.code))
                }
                for (child in post.children) {
                    val childValues = ContentValues().apply {
                        put("owner", author.name.lowercase())
                        put("url", "${post.url}?img_index=${child.position}")
                        put("title", post.caption)
                        put("image", child.image.ifBlank { post.image })
                        put("video", child.video)
                        put("discovered", now)
                    }
                    db.insertWithOnConflict("carousel_videos", null, childValues, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }
        }
    }

    fun watched(owner: String, url: String, title: String, image: String): Long {
        if (url.isBlank()) return 0L
        val now = System.currentTimeMillis()
        write { db ->
            db.insertOrThrow("watches", null, ContentValues().apply {
                put("owner", owner.removePrefix("@"))
                put("url", url)
                put("title", title)
                put("image", image)
                put("watched", now)
            })
        }
        return now
    }

    fun finishPlayback(url: String, started: Long, played: Long, complete: Boolean) {
        if (started <= 0) return
        write { db ->
            db.update("watches", ContentValues().apply {
                put("played_ms", played.coerceAtLeast(0))
                put("finished", if (complete) 1 else 0)
            }, "url=? AND watched=?", arrayOf(url, started.toString()))
        }
    }

    suspend fun cached(owners: Set<String>, marks: Set<String>): List<Pair<Profile, FeedItem>> = withContext(io) {
        val normalizedOwners = owners.map { it.lowercase() }.toSet()
        if (normalizedOwners.isEmpty() && marks.isEmpty()) return@withContext emptyList()
        readableDatabase.rawQuery(
            "SELECT owner, avatar, code, image, title, reel, video, posted, url FROM media ORDER BY discovered DESC, rowid ASC",
            null,
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val name = cursor.getString(0).lowercase()
                    val code = cursor.getString(2)
                    if (name !in normalizedOwners && code !in marks) continue
                    val author = Profile(name, cursor.getString(1).orEmpty(), emptyList(), "", true)
                    val item = FeedItem(
                        code = code,
                        image = cursor.getString(3).orEmpty(),
                        caption = cursor.getString(4).orEmpty(),
                        reel = cursor.getInt(5) == 1,
                        video = cursor.getString(6).orEmpty(),
                        postedAtSeconds = cursor.getLong(7),
                        linkOverride = cursor.getString(8).orEmpty(),
                    )
                    add(author to item)
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeCached(owners: Set<String>, marks: Set<String>) = changes.mapLatest {
        cached(owners, marks)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeIndexedOwners() = changes.mapLatest {
        withContext(io) {
            readableDatabase.rawQuery(
                "SELECT DISTINCT owner FROM media WHERE owner != '' ORDER BY discovered DESC",
                null,
            ).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        val owner = cursor.getString(0)?.trim()?.lowercase().orEmpty()
                        if (PublicFeed.handle.matches(owner)) add(owner)
                    }
                }
            }
        }
    }

    /**
     * Imports discovered Reels/posts from the Discovery Browser, search results, or clipboard
     * directly into `vista.db` and updates any active profile session immediately.
     */
    fun importDiscoveredMedia(
        mediaLinks: List<DiscoveredMediaLink>,
        fallbackOwner: String? = null,
    ): Int {
        if (mediaLinks.isEmpty()) return 0
        val cleanFallback = fallbackOwner?.trim()?.removePrefix("@")?.lowercase()
            ?.takeIf { PublicFeed.handle.matches(it) }
        val entries = mediaLinks.mapNotNull { link ->
            val owner = (link.ownerHint ?: cleanFallback ?: "discovered")
                .trim()
                .removePrefix("@")
                .lowercase()
            if (owner.isBlank()) return@mapNotNull null
            val profile = Profile(owner, "", emptyList(), "", true)
            val feedItem = FeedItem(
                code = link.code,
                image = link.thumbnailUrl,
                caption = link.title,
                reel = link.isReel,
                video = "",
            )
            profile to feedItem
        }
        if (entries.isEmpty()) return 0
        index(entries)
        network.launch {
            entries.groupBy { it.first.name }.forEach { (owner, ownerEntries) ->
                val activeFlow = sessions[owner]
                if (activeFlow != null) {
                    val importedProfile = Profile(
                        name = owner,
                        avatar = activeFlow.value?.avatar.orEmpty(),
                        items = ownerEntries.map { it.second },
                        id = activeFlow.value?.id.orEmpty(),
                        accessible = true,
                    )
                    activeFlow.value = DesktopWebProfileLoader.mergeProfiles(activeFlow.value, importedProfile)
                }
            }
        }
        return entries.size
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun videos(history: Boolean, owner: String?) = changes.mapLatest {
        withContext(io) {
            val query = if (history) {
                "SELECT id, owner, url, title, image, watched FROM watches"
            } else {
                """SELECT * FROM (
                    SELECT rowid, owner, url, title, image, discovered FROM media WHERE reel = 1
                    UNION ALL
                    SELECT -rowid*2+1, owner, url, title, image, discovered FROM carousel_videos
                    UNION ALL
                    SELECT -max(id)*2, owner, url, title, image, max(watched) FROM watches w
                    WHERE NOT EXISTS (SELECT 1 FROM media m WHERE m.reel = 1 AND m.url = w.url)
                    AND NOT EXISTS (SELECT 1 FROM carousel_videos c WHERE c.url = w.url)
                    GROUP BY url
                )"""
            }
            val filter = if (owner == null) "" else " WHERE owner = ?"
            readableDatabase.rawQuery(query + filter + " ORDER BY 6 DESC, 1 DESC", owner?.let { arrayOf(it) }).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        add(VideoRecord(cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                            cursor.getString(3), cursor.getString(4), cursor.getLong(5)))
                    }
                }
            }
        }
    }
}

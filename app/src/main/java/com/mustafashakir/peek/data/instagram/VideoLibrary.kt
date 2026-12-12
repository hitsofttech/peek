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
internal class VideoLibrary(context: Context, database: String? = "vista.db") : SQLiteOpenHelper(context, database, null, 2) {
    private val io = Dispatchers.IO.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + io)
    private val changes = MutableStateFlow(0L)

    // Each account has one in-flight crawl, even when the user opens its library mid-sync.
    // Only the first page blocks Story discovery. Completed crawls expire from RAM shortly.
    private val sessions = mutableMapOf<String, MutableStateFlow<Profile?>>()
    private val fullSync = mutableSetOf<String>()
    private val running = mutableSetOf<String>()
    private val network = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())

    @androidx.annotation.MainThread
    fun sync(name: String, refresh: Boolean, includeOlder: Boolean): StateFlow<Profile?> {
        sessions[name]?.let { if ((!includeOlder || name in fullSync) && (name in running || !refresh)) return it }
        val state = MutableStateFlow<Profile?>(null)
        sessions[name] = state
        if (includeOlder) fullSync += name else fullSync -= name
        running += name
        network.launch {
            try {
                val posts = linkedMapOf<String, FeedItem>()
                state.value = PublicFeed.sync(name, includeOlder) { page ->
                    index(page.items.map { page to it })
                    page.items.forEach { posts[it.code] = it }
                    state.value = page.copy(items = posts.values.toList())
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w("VideoLibrary", "Public sync failed", error)
                if (state.value == null) state.value = Profile(name, "", emptyList(), "", false, "Could not load this profile.")
            } finally {
                if (sessions[name] === state) running -= name
            }
            delay(90_000)
            if (sessions[name] === state) {
                sessions.remove(name)
                fullSync -= name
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
            """SELECT owner, url, max(watched) FROM watches WHERE url NOT LIKE '%/stories/%'
               GROUP BY url ORDER BY 3 DESC""", null,
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val code = cursor.getString(1).substringBefore('?').trimEnd('/').substringAfterLast('/')
                    add(ReelRanking.History(cursor.getString(0).lowercase(), code, cursor.getLong(2)))
                }
            }.distinctBy { it.code }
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
                db.insertWithOnConflict("media", null, values, SQLiteDatabase.CONFLICT_REPLACE)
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

    fun watched(owner: String, url: String, title: String, image: String) {
        if (url.isBlank()) return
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
    }

    suspend fun cached(owners: Set<String>, marks: Set<String>): List<Pair<Profile, FeedItem>> = withContext(io) {
        if (owners.isEmpty() && marks.isEmpty()) return@withContext emptyList()
        readableDatabase.rawQuery(
            "SELECT owner, avatar, code, image, title, reel, video FROM media ORDER BY discovered DESC, rowid ASC",
            null,
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val name = cursor.getString(0)
                    val code = cursor.getString(2)
                    if (name !in owners && code !in marks) continue
                    val author = Profile(name, cursor.getString(1), emptyList(), "", false)
                    val item = FeedItem(code, cursor.getString(3), cursor.getString(4), cursor.getInt(5) == 1, cursor.getString(6))
                    add(author to item)
                }
            }
        }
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

package com.mustafashakir.peek.data.discovery

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Xml
import com.mustafashakir.peek.PeekApplication
import com.mustafashakir.peek.data.facebook.*
import com.mustafashakir.peek.data.instagram.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.IOException
import java.io.StringReader
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Uses a desktop WebView to read public results without opening an Activity or starting video. */
class DiscoveryJob : JobService() {
    private var task: Job? = null
    override fun onStartJob(params: JobParameters): Boolean {
        task = CoroutineScope(Dispatchers.Main).launch {
            try {
                DiscoveryFeed.refresh(applicationContext)
            } finally {
                if (isActive) jobFinished(params, false)
            }
        }
        return true
    }
    override fun onStopJob(params: JobParameters): Boolean {
        task?.cancel()
        return false
    }
}

internal object DiscoveryFeed {
    const val JOB_ID = 13001
    private const val INTERVAL = 6 * 60 * 60 * 1000L
    private val gate = Mutex()
    private val client = OkHttpClient.Builder().followRedirects(false).callTimeout(14, TimeUnit.SECONDS).build()
    private val posts = MutableStateFlow<List<FacebookPublicPost>>(emptyList())
    val facebook: StateFlow<List<FacebookPublicPost>> = posts
    private val report = MutableStateFlow("No background refresh yet.")
    val status: StateFlow<String> = report
    @Volatile var trends: List<String> = emptyList()
        private set
    private fun prefs(context: Context) = context.getSharedPreferences("vista_discovery", 0)
    fun enabled(context: Context) = prefs(context).getBoolean("enabled", true)

    fun initialize(context: Context) {
        val settings = prefs(context)
        report.value = settings.getString("status", report.value) ?: report.value
        if (System.currentTimeMillis() - settings.getLong("trend_time", 0) < INTERVAL * 4)
            trends = settings.getStringSet("trends", emptySet()).orEmpty().toList()
        val json = settings.getString("fb", null)
        if (json != null) posts.value = runCatching { Json.decodeFromString<List<FacebookPublicPost>>(json) }
            .getOrDefault(emptyList())
        schedule(context, enabled(context))
    }

    fun schedule(context: Context, active: Boolean) {
        prefs(context).edit().putBoolean("enabled", active).apply()
        val jobs = context.getSystemService(JobScheduler::class.java) ?: return
        if (!active) {
            jobs.cancel(JOB_ID)
        } else if (jobs.getPendingJob(JOB_ID) == null) {
            val job = JobInfo.Builder(JOB_ID, ComponentName(context, DiscoveryJob::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setRequiresBatteryNotLow(true)
                .setPersisted(true)
                .setPeriodic(INTERVAL)
                .build()
            if (jobs.schedule(job) != JobScheduler.RESULT_SUCCESS) report.value = "Android could not schedule refresh."
        }
    }

    private fun body(request: Request): String = client.newCall(request).execute().use { response ->
        if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
        val source = response.body?.source() ?: throw IOException("Empty response")
        if (source.request(2_000_000)) throw IOException("Result too large")
        source.readUtf8()
    }

    internal fun parseTrends(xml: String): List<String> {
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xml))
        var item = false
        val result = mutableListOf<String>()
        while (parser.next() != XmlPullParser.END_DOCUMENT && result.size < 16) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> when {
                    parser.name == "item" -> item = true
                    item && parser.name == "title" -> {
                        val title = parser.nextText().trim()
                        if (title.length in 2..70) result.add(title)
                        item = false
                    }
                }
                XmlPullParser.END_TAG -> if (parser.name == "item") item = false
            }
        }
        return result.distinct()
    }

    private fun topSearches(): List<String> {
        val country = Locale.getDefault().country.takeIf { it.matches(Regex("[A-Z]{2}")) } ?: "IN"
        return parseTrends(body(Request.Builder().url("https://trends.google.com/trending/rss?geo=$country").build()))
    }

    // Do not assign a search result to an account on the basis of its snippet or query.
    private suspend fun resolveInstagram(url: String): Pair<Profile, FeedItem>? {
        val result = InstagramDirectPageLoader().resolve(url)
        val video = result.videoVersions.firstOrNull { it.url.startsWith("https://") }?.url ?: return null
        val owner = result.owner.username.lowercase()
        if (owner == "unknown" || !PublicFeed.handle.matches(owner) ||
            result.code != url.trimEnd('/').substringAfterLast('/')) return null
        val author = Profile(owner, result.owner.profile_pic_url.orEmpty(), emptyList(), result.owner.pk, true)
        return author to FeedItem(result.code, result.imageVersions?.candidates?.firstOrNull()?.url.orEmpty(),
            result.caption?.text.orEmpty(), true, video, postedAtSeconds = result.takenAt)
    }

    private suspend fun <T> optional(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    suspend fun refresh(context: Context) = withContext(Dispatchers.IO) {
        gate.withLock {
            val old = report.value
            report.value = "Refreshing feeds and trends…"
            try {
                val message = withTimeoutOrNull(180_000L) { refreshBatch(context) }
                    ?: "Refresh timed out. Previous results are still available."
                val stamp = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,
                    java.text.DateFormat.SHORT).format(java.util.Date())
                report.value = "$stamp · $message"
                prefs(context).edit().putString("status", report.value).apply()
            } catch (e: CancellationException) {
                report.value = old
                throw e
            } catch (_: Exception) {
                report.value = "Could not refresh. Previous results are still available."
            }
        }
    }

    private suspend fun refreshBatch(context: Context): String {
        val library = (context.applicationContext as PeekApplication).library
        val settings = prefs(context)
        val now = System.currentTimeMillis()
        val topics = optional { topSearches() }.orEmpty()
        if (topics.isNotEmpty()) {
            trends = topics
            settings.edit().putStringSet("trends", topics.toSet()).putLong("trend_time", now).apply()
        } else if (now - settings.getLong("trend_time", 0) > 4 * INTERVAL) trends = emptyList()
        val tick = (now / INTERVAL).toInt()
        fun rotate(names: Collection<String>): List<String> {
            val valid = names.filter { PublicFeed.handle.matches(it) }.sorted()
            if (valid.isEmpty()) return emptyList()
            val from = tick % valid.size
            return valid.drop(from) + valid.take(from)
        }
        val igFollows = rotate(context.getSharedPreferences("local_following", 0).getStringSet("accounts", emptySet()).orEmpty())
        val fbFollows = rotate(FacebookLocalStore.readFollowed(FacebookLocalStore.prefs(context)))
        val newIg = mutableListOf<Pair<Profile, FeedItem>>()
        val newFb = mutableListOf<FacebookPublicPost>()
        for (handle in igFollows.take(4)) {
            currentCoroutineContext().ensureActive()
            val profile = optional { PublicFeed.sync(handle, false) {} } ?: continue
            if (profile.accessible && !profile.privateAccount) newIg.addAll(profile.items.map { profile to it })
        }
        for (handle in fbFollows.take(3)) {
            currentCoroutineContext().ensureActive()
            optional { FacebookPublicFeed.loadPagePosts(handle) }?.let { newFb.addAll(it) }
            optional { FacebookPublicFeed.loadPostsForHandle(handle) }?.let { newFb.addAll(it) }
        }
        // Commit the direct refresh before launching any search. A blocked search must never
        // discard an already fetched page or the last successful batch.
        fun persist() {
            if (newIg.isNotEmpty()) library.index(newIg.distinctBy { it.second.code })
            if (newFb.isNotEmpty()) {
                val merged = (newFb + posts.value).distinctBy { it.id }.take(60)
                settings.edit().putString("fb", Json.encodeToString(merged)).apply()
                posts.value = merged
            }
        }
        persist()
        var searchStatus = "Desktop discovery off."
        if (settings.getBoolean("search", true)) {
            val interests = Interests.signals(library.rankingHistory(), now).entries
                .filter { it.value > 0 }.sortedByDescending { it.value }.take(3).map { it.key }
            val trend = topics.firstOrNull { topic -> Interests.topics(topic).any { it in interests } }
                ?: topics.firstOrNull().orEmpty()
            val topic = interests.getOrNull(tick % interests.size.coerceAtLeast(1)) ?: "popular"
            var matched = 0
            var found = 0
            for (facebook in listOf(false, true)) {
                val owner = (if (facebook) fbFollows else igFollows).firstOrNull()
                val terms = listOf(topic, trend, owner.orEmpty()).filter { it.isNotBlank() }.distinct()
                for (term in terms) {
                    currentCoroutineContext().ensureActive()
                    val links = DesktopSearch.media(context, term, facebook)
                    found += links.size
                    if (links.isEmpty()) break
                    for (link in links.take(2)) {
                        if (facebook) {
                            optional { FacebookPublicFeed.discoverPost(link) }?.let { newFb.add(it); matched++ }
                        } else {
                            optional { resolveInstagram(link) }?.let { newIg.add(it); matched++ }
                        }
                    }
                }
            }
            currentCoroutineContext().ensureActive()
            if (matched > 0) persist()
            searchStatus = when {
                found == 0 -> "No public desktop results. Try another search site."
                else -> "$matched usable items from $found desktop links."
            }
        }
        return "${topics.size} trends, ${newIg.size} Instagram and ${newFb.size} Facebook feed items. $searchStatus"
    }
}

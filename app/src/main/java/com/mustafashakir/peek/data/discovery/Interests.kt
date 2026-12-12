package com.mustafashakir.peek.data.discovery

import android.content.Context
import com.mustafashakir.peek.PeekApplication
import com.mustafashakir.peek.data.facebook.FacebookPublicPost
import com.mustafashakir.peek.data.facebook.FacebookReaction
import com.mustafashakir.peek.data.instagram.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

/** The fixed vocabulary keeps message text, personal names and watch URLs out of search queries. */
internal object Interests {
    private val categories = mapOf(
        "sports" to "sports football soccer cricket ipl tennis basketball athlete stadium hockey racing मैच क्रिकेट",
        "space" to "nasa space stars astronomy rocket moon galaxy astronaut planet solar orbit",
        "travel" to "travel trip beach mountains adventure tourism hike trekking vacation hotel destination घूमना",
        "wildlife" to "animal wildlife nature forest safari birds ocean dog cat puppy natgeo tiger",
        "music" to "music dance songs concert singing guitar cover remix dj piano गीत",
        "food" to "recipe cooking food chef kitchen restaurant baking dinner streetfood खाना",
        "technology" to "android apple tech technology coding programming ai gadgets robot smartphone software",
        "science" to "physics experiment science chemistry engineering aviation flight airplane aircraft balloon",
        "fitness" to "health yoga exercise workout gym running fitness training",
        "art" to "photography drawing painting design art craft creative handmade camera",
        "comedy" to "comedy funny meme memes jokes हास्य humor laugh prank",
        "movies" to "movie cinema film bollywood trailer actor movies hollywood",
    )
    private val words = Regex("[\\p{L}\\p{M}\\p{N}]+")
    private val topicByWord = buildMap {
        categories.forEach { (topic, values) -> (values + " " + topic).split(' ').forEach { put(it, topic) } }
    }
    fun topics(text: String) = words.findAll(text.take(1200).lowercase()).mapNotNull { topicByWord[it.value] }.toSet()
    private fun period(millis: Long) = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).hour / 6

    fun signals(history: List<ReelRanking.History>, now: Long): Map<String, Int> {
        val currentPeriod = period(now)
        return buildMap {
            for (view in history.take(100)) {
                val weight = when {
                    view.completed -> 5
                    view.playedMs >= 10_000 -> 4
                    view.playedMs in 0..1499 -> -2
                    else -> 1
                }
                val factor = if (now - view.watched in 0..604_800_000L) 2 else 1
                val timeMatch = if (period(view.watched) == currentPeriod) 1 else 0
                for (topic in topics(view.title)) {
                    put(topic, ((get(topic) ?: 0) + weight * (factor + timeMatch)).coerceIn(-30, 50))
                }
            }
        }
    }
}

internal suspend fun rankFacebook(
    context: Context,
    posts: List<FacebookPublicPost>,
    follows: List<String>,
    reactions: Map<String, FacebookReaction>,
    saved: Set<String>,
): List<FacebookPublicPost> = withContext(Dispatchers.Default) {
    val history = (context.applicationContext as? PeekApplication)?.library?.rankingHistory().orEmpty()
    val byId = posts.associateBy { it.id }
    val byLink = posts.associateBy { it.permalink }
    val mapped = posts.map {
        Profile(it.pageHandle, it.pageAvatarUrl, emptyList(), "", true) to
            FeedItem(it.id, it.imageUrl, it.title + " " + it.body, it.videoUrl.isNotEmpty(),
                it.videoUrl, linkOverride = it.permalink, postedAtSeconds = it.publishedSeconds)
    }
    val watched = history.map { event ->
        byLink[event.url]?.let { event.copy(code = it.id, owner = it.pageHandle.lowercase()) } ?: event
    }
    ReelRanking.rank(mapped, follows.toSet(), reactions.keys, saved, watched, false)
        .mapNotNull { byId[it.second.code] }
}

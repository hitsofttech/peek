package com.mustafashakir.peek.data.instagram

import com.mustafashakir.peek.data.discovery.Interests
import com.mustafashakir.peek.data.discovery.DiscoveryFeed

/** Scores are calculated locally. Following and unseen tiers take precedence over scores. */
internal object ReelRanking {
    data class History(val owner: String, val code: String, val watched: Long,
        val title: String = "", val playedMs: Long = -1, val completed: Boolean = false, val url: String = "")
    private val featured = FeaturedReels.entries.map { it.second.code }.toSet()

    fun rank(
        candidates: List<Pair<Profile, FeedItem>>,
        follows: Set<String>,
        likes: Set<String>,
        saves: Set<String>,
        history: List<History>,
        onlyFollowing: Boolean,
    ): List<Pair<Profile, FeedItem>> {
        val now = System.currentTimeMillis()
        val lastWatch = history.groupingBy { it.code }.fold(0L) { last, view -> maxOf(last, view.watched) }
        val interests = Interests.signals(history, now).toMutableMap()
        val trendTopics = DiscoveryFeed.trends.flatMap { Interests.topics(it) }.toSet()
        val affinity = mutableMapOf<String, Int>()
        history.take(80).forEachIndexed { i, view ->
            val points = when {
                view.completed || view.playedMs >= 10000 -> 4
                view.playedMs in 0..1499 -> -1
                i < 20 -> 2
                else -> 1
            }
            val name = view.owner.lowercase()
            affinity[name] = ((affinity[name] ?: 0) + points).coerceIn(-6, 12)
        }
        val normalizedFollows = follows.map { it.lowercase() }.toSet()
        val eligible = candidates.distinctBy { it.second.code }.filter { (author, _) ->
            !onlyFollowing || author.name.lowercase() in normalizedFollows
        }
        eligible.forEach { (author, item) ->
            val points = (if (item.code in saves) 5 else 0) + (if (item.code in likes) 3 else 0)
            val name = author.name.lowercase()
            affinity[name] = ((affinity[name] ?: 0) + points).coerceAtMost(28)
            if (points > 0) Interests.topics(item.caption).forEach {
                interests[it] = ((interests[it] ?: 0) + points).coerceAtMost(50)
            }
        }
        val scores = eligible.associate { (owner, clip) ->
            val topics = Interests.topics(clip.caption + " " + owner.name)
            val topical = topics.sumOf { interests[it] ?: 0 }.coerceIn(-18, 30)
            val trend = if (topics.any { it in trendTopics }) 4 else 0
            val fresh = when (now / 1000 - clip.postedAtSeconds) {
                in 0L..86_400L -> 6
                in 0L..604_800L -> 3
                else -> 0
            }
            val stream = if (clip.video.isNotBlank()) 2 else 0
            clip.code to ((affinity[owner.name.lowercase()] ?: 0) + topical + trend + fresh + stream)
        }
        // Tier first, then each creator's next clip. Followed accounts always surface first
        // (tier 0/1), followed by suggested public clips (tier 2/3) and unfollowed featured (4/5).
        val tiers = eligible.groupBy { (owner, item) ->
            val source = when {
                owner.name.lowercase() in normalizedFollows -> 0
                item.code in featured -> 4
                else -> 2
            }
            source + if (item.code in lastWatch) 1 else 0
        }
        return buildList {
            tiers.toSortedMap().values.forEach { tier ->
                val ordered = tier.sortedWith(compareByDescending<Pair<Profile, FeedItem>> {
                    scores[it.second.code] ?: 0
                }.thenBy { lastWatch[it.second.code] ?: 0L })
                val creators = ordered.groupBy { it.first.name.lowercase() }.values
                val rounds = creators.flatMap { clips -> clips.mapIndexed { round, clip -> round to clip } }
                rounds.sortedBy { it.first }.forEach { add(it.second) }
            }
        }
    }
}

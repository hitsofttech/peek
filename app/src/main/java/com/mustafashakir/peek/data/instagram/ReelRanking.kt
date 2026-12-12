package com.mustafashakir.peek.data.instagram

/** A local, deterministic feed. No engagement data leaves this device. */
internal object ReelRanking {
    data class History(val owner: String, val code: String, val watched: Long)
    private val featured = FeaturedReels.entries.map { it.second.code }.toSet()

    fun rank(
        candidates: List<Pair<Profile, FeedItem>>,
        follows: Set<String>,
        likes: Set<String>,
        saves: Set<String>,
        history: List<History>,
        onlyFollowing: Boolean,
    ): List<Pair<Profile, FeedItem>> {
        val lastWatch = history.associate { it.code to it.watched }
        val affinity = mutableMapOf<String, Int>()
        history.take(80).forEachIndexed { i, view ->
            val points = if (i < 20) 2 else 1
            affinity[view.owner] = ((affinity[view.owner] ?: 0) + points).coerceAtMost(8)
        }
        val normalizedFollows = follows.map { it.lowercase() }.toSet()
        val eligible = candidates.distinctBy { it.second.code }.filter { (author, _) ->
            !onlyFollowing || author.name.lowercase() in normalizedFollows
        }
        eligible.forEach { (author, item) ->
            val points = (if (item.code in saves) 5 else 0) + (if (item.code in likes) 3 else 0)
            affinity[author.name] = ((affinity[author.name] ?: 0) + points).coerceAtMost(28)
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
                val creators = tier.groupBy { it.first.name }.entries
                    .sortedByDescending { affinity[it.key] ?: 0 }
                    .map { creator -> creator.value.sortedBy { lastWatch[it.second.code] ?: 0L } }
                val rounds = creators.flatMap { clips -> clips.mapIndexed { round, clip -> round to clip } }
                rounds.sortedBy { it.first }.forEach { add(it.second) }
            }
        }
    }
}

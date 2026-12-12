package com.mustafashakir.peek.data.instagram

/** Creator-licensed copies of identifiable Instagram reels. Provenance and license links are in README. */
internal object FeaturedReels : InstagramPageLoader {
    private fun entry(name: String, code: String, path: String, width: Int, caption: String): Pair<Profile, FeedItem> {
        val file = path.substringAfterLast('/')
        val item = FeedItem(code,
            "https://thumb.wikimedia.org/wikipedia/commons/thumb/$path/${width}px-$file.jpg",
            caption, true, "https://upload.wikimedia.org/wikipedia/commons/$path")
        return Profile(name, "", listOf(item), "", true) to item
    }

    val entries = listOf(
        entry("golfierballons", "C_D4p1yOZE8", "c/c2/BR-MEA3_Ballon_Video.webm", 500,
            "The BR-MEA3 balloon · golfierballons · CC0 · Wikimedia Commons"),
        entry("wikipedia", "DZVaWrRtSy-", "e/ee/British_Airways_Flight_5390_by_Zac_Naoum_and_PunkeyDoodles8_for_the_Wikimedia_Foundation.webm", 960,
            "British Airways Flight 5390 · Zac Naoum and PunkeyDoodles8 for the Wikimedia Foundation · CC BY-SA 4.0 · Wikimedia Commons")
    )
    override val resolverId = "licensed-reels"
    override fun supports(url: String) = entries.any { it.second.url.trimEnd('/') == url.trimEnd('/') }
    override suspend fun resolve(url: String): ParsedInstagramMedia {
        val (author, item) = entries.first { it.second.url.trimEnd('/') == url.trimEnd('/') }
        return ParsedInstagramMedia(pk = item.code, code = item.code, videoVersions = listOf(VideoVersion(url = item.video)),
            imageVersions = ImageVersions(listOf(ImageCandidate(item.image))), caption = Caption(item.caption),
            likeCount = 0, commentCount = 0, takenAt = 0, owner = Owner(username = author.name), comments = emptyList())
    }
}

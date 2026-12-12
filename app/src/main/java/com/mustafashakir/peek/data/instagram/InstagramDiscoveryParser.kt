package com.mustafashakir.peek.data.instagram

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

internal data class DiscoveredAccountLink(
    val username: String,
    val title: String = "",
    val avatarUrl: String = "",
)

internal data class DiscoveredMediaLink(
    val code: String,
    val canonicalUrl: String,
    val ownerHint: String? = null,
    val isReel: Boolean = true,
    val title: String = "",
    val thumbnailUrl: String = "",
)

internal data class DiscoveryScanResult(
    val accounts: List<DiscoveredAccountLink>,
    val media: List<DiscoveredMediaLink>,
) {
    val reelsCount: Int get() = media.count { it.isReel }
    val isEmpty: Boolean get() = accounts.isEmpty() && media.isEmpty()
}

/**
 * Pure parser that extracts public Instagram accounts, Reels, and posts from:
 * - Search engine result pages (Google `/url?q=...`, DuckDuckGo `?uddg=...`, Bing, etc.)
 * - Instagram Desktop/Mobile web DOM anchor snapshots
 * - Free-form copied text blocks containing one or multiple URLs
 *
 * Never bypasses login walls, access controls, or CAPTCHAs; only normalizes public links.
 */
internal object InstagramDiscoveryParser {
    private val INSTAGRAM_HOSTS = setOf(
        "instagram.com",
        "www.instagram.com",
        "m.instagram.com",
        "instagr.am",
    )

    private val REDIRECT_PARAM_KEYS = listOf("uddg", "q", "url", "u", "ru", "target", "dest")

    private val RESERVED_SEGMENTS = setOf(
        "explore",
        "reels",
        "accounts",
        "direct",
        "stories",
        "share",
        "p",
        "reel",
        "tv",
        "about",
        "legal",
        "developer",
        "privacy",
        "help",
        "press",
        "api",
        "graphql",
        "web",
        "challenge",
        "sem",
        "topics",
        "ar",
        " static",
        "static",
        "blog",
        "directory",
    )

    private val PROFILE_SUBTABS = setOf("reels", "tagged", "channel", "feed")
    private val MEDIA_SEGMENTS = setOf("reel", "reels", "p", "tv")
    private val SHORTCODE_REGEX = Regex("[A-Za-z0-9_-]{5,32}")
    private val URL_IN_TEXT_REGEX = Regex("""https?://[^\s"'<>()\[\]]+""", RegexOption.IGNORE_CASE)
    private val HANDLE_IN_TITLE_REGEX = Regex("""@([A-Za-z0-9._]{2,30})\b""")
    private val TITLE_PAREN_HANDLE_REGEX = Regex("""\(\s*@([A-Za-z0-9._]{2,30})\s*\)""")

    /**
     * Unwraps search-engine redirect URLs (such as Google `/url?q=...` or DuckDuckGo `/?uddg=...`)
     * into a clean `https://www.instagram.com/...` URL when the target is an Instagram link.
     */
    fun unwrapInstagramUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim().trimEnd('.', ',', ';', ')', ']')
        if (trimmed.isBlank()) return null
        val normalizedInput = when {
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.substring(7)
            else -> trimmed
        }
        val uri = runCatching { URI(normalizedInput) }.getOrNull() ?: return null
        val host = uri.host?.lowercase() ?: return null

        if (host in INSTAGRAM_HOSTS) {
            val path = uri.rawPath?.takeIf { it.isNotBlank() } ?: "/"
            val imgIndex = extractQueryParam(uri.rawQuery, "img_index")
                ?.toIntOrNull()
                ?.takeIf { it > 0 }
            val querySuffix = imgIndex?.let { "?img_index=$it" }.orEmpty()
            return "https://www.instagram.com$path$querySuffix"
        }

        // Check query parameters on search-engine redirect links (Google, DuckDuckGo, etc.)
        val rawQuery = uri.rawQuery.orEmpty()
        if (rawQuery.isNotBlank()) {
            for (key in REDIRECT_PARAM_KEYS) {
                val candidate = extractQueryParam(rawQuery, key) ?: continue
                if (candidate.contains("instagram.com", ignoreCase = true) ||
                    candidate.contains("instagr.am", ignoreCase = true)
                ) {
                    unwrapInstagramUrl(candidate)?.let { return it }
                }
            }
        }
        return null
    }

    private val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /**
     * Parses a JSON payload emitted by the Discovery Browser DOM scanner:
     * `{ "pageUrl": "...", "links": [ { "href": "...", "text": "...", "img": "..." } ] }`
     */
    fun parseDomScanJson(
        rawJson: String,
        defaultOwner: String? = null,
    ): DiscoveryScanResult {
        val root = runCatching { lenientJson.parseToJsonElement(rawJson) as? JsonObject }.getOrNull()
            ?: return DiscoveryScanResult(emptyList(), emptyList())
        val entries = mutableListOf<RawLinkCandidate>()
        val pageUrl = root["pageUrl"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val pageTitle = root["pageTitle"]?.jsonPrimitive?.contentOrNull.orEmpty()
        if (pageUrl.isNotBlank()) {
            entries += RawLinkCandidate(href = pageUrl, text = pageTitle, img = "")
        }
        val links = root["links"] as? JsonArray
        if (links != null) {
            for (el in links) {
                val item = el as? JsonObject ?: continue
                val href = item["href"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (href.isBlank()) continue
                entries += RawLinkCandidate(
                    href = href,
                    text = item["text"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    img = item["img"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                )
            }
        }
        return classifyCandidates(entries, defaultOwner)
    }

    /**
     * Extracts all public Instagram accounts and Reel/post links from free-form text
     * (e.g., multi-link clipboard paste, shared search snippets, or URL lists).
     */
    fun extractAllFromFreeText(
        rawText: String,
        defaultOwner: String? = null,
    ): DiscoveryScanResult {
        if (rawText.isBlank()) return DiscoveryScanResult(emptyList(), emptyList())
        val candidates = URL_IN_TEXT_REGEX.findAll(rawText)
            .map { match -> RawLinkCandidate(href = match.value, text = "", img = "") }
            .toList()
        return classifyCandidates(candidates, defaultOwner)
    }

    fun classifySingleUrl(
        rawUrl: String,
        title: String = "",
        thumbnailUrl: String = "",
        defaultOwner: String? = null,
    ): DiscoveryScanResult = classifyCandidates(
        listOf(RawLinkCandidate(rawUrl, title, thumbnailUrl)),
        defaultOwner,
    )

    private data class RawLinkCandidate(
        val href: String,
        val text: String,
        val img: String,
    )

    private fun classifyCandidates(
        candidates: List<RawLinkCandidate>,
        defaultOwner: String?,
    ): DiscoveryScanResult {
        val normalizedDefaultOwner = defaultOwner
            ?.trim()
            ?.removePrefix("@")
            ?.lowercase()
            ?.takeIf { PublicFeed.handle.matches(it) }

        val accounts = linkedMapOf<String, DiscoveredAccountLink>()
        val media = linkedMapOf<String, DiscoveredMediaLink>()

        for (candidate in candidates) {
            val unwrapped = unwrapInstagramUrl(candidate.href) ?: continue
            val uri = runCatching { URI(unwrapped) }.getOrNull() ?: continue
            val parts = uri.path.orEmpty().trim('/').split('/').filter { it.isNotBlank() }
            if (parts.isEmpty()) continue

            val cleanText = candidate.text
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(180)
            val cleanImg = candidate.img.trim().takeIf { it.startsWith("https://") }.orEmpty()

            // Case 1: /<owner>/(reel|reels|p|tv)/<code> OR /(reel|reels|p|tv)/<code>
            val hasOwnerPrefix = parts.size >= 3 &&
                parts[0].lowercase() !in RESERVED_SEGMENTS &&
                PublicFeed.handle.matches(parts[0]) &&
                parts[1].lowercase() in MEDIA_SEGMENTS
            val mediaParts = if (hasOwnerPrefix) parts.drop(1) else parts
            if (mediaParts.size >= 2 &&
                mediaParts[0].lowercase() in MEDIA_SEGMENTS &&
                SHORTCODE_REGEX.matches(mediaParts[1])
            ) {
                val kind = mediaParts[0].lowercase()
                val code = mediaParts[1]
                val isReel = kind == "reel" || kind == "reels" || kind == "tv"
                val route = if (isReel) "reel" else "p"
                val imgIndex = extractQueryParam(uri.rawQuery, "img_index")
                    ?.toIntOrNull()
                    ?.takeIf { it > 0 }
                val suffix = imgIndex?.let { "?img_index=$it" }.orEmpty()
                val canonicalUrl = "https://www.instagram.com/$route/$code/$suffix"

                val ownerFromUrl = if (hasOwnerPrefix) parts[0].lowercase() else null
                val ownerFromText = extractHandleFromSnippet(cleanText)
                val resolvedOwner = ownerFromUrl ?: ownerFromText ?: normalizedDefaultOwner
                if (resolvedOwner != null && resolvedOwner !in accounts) {
                    accounts[resolvedOwner] = DiscoveredAccountLink(
                        username = resolvedOwner,
                        title = cleanText,
                    )
                }

                val existing = media[code]
                if (existing == null) {
                    media[code] = DiscoveredMediaLink(
                        code = code,
                        canonicalUrl = canonicalUrl,
                        ownerHint = resolvedOwner,
                        isReel = isReel,
                        title = cleanText,
                        thumbnailUrl = cleanImg,
                    )
                } else {
                    media[code] = existing.copy(
                        isReel = existing.isReel || isReel,
                        canonicalUrl = if (existing.isReel || !isReel) existing.canonicalUrl else canonicalUrl,
                        ownerHint = existing.ownerHint ?: resolvedOwner,
                        title = existing.title.ifBlank { cleanText },
                        thumbnailUrl = existing.thumbnailUrl.ifBlank { cleanImg },
                    )
                }
                continue
            }

            // Case 2: /<username>/ or /<username>/reels/
            val first = parts[0].lowercase()
            val validAccountRoute = (parts.size == 1 || (parts.size == 2 && parts[1].lowercase() in PROFILE_SUBTABS)) &&
                first !in RESERVED_SEGMENTS &&
                first != "." &&
                first != ".." &&
                PublicFeed.handle.matches(first)
            if (validAccountRoute) {
                val existing = accounts[first]
                if (existing == null) {
                    accounts[first] = DiscoveredAccountLink(
                        username = first,
                        title = cleanText,
                        avatarUrl = cleanImg,
                    )
                } else {
                    accounts[first] = existing.copy(
                        title = existing.title.ifBlank { cleanText },
                        avatarUrl = existing.avatarUrl.ifBlank { cleanImg },
                    )
                }
            }
        }

        return DiscoveryScanResult(
            accounts = accounts.values.toList(),
            media = media.values.toList(),
        )
    }

    private fun extractHandleFromSnippet(text: String): String? {
        if (text.isBlank()) return null
        val paren = TITLE_PAREN_HANDLE_REGEX.find(text)?.groupValues?.get(1)?.lowercase()
        if (paren != null && paren !in RESERVED_SEGMENTS && PublicFeed.handle.matches(paren)) {
            return paren
        }
        val atMatch = HANDLE_IN_TITLE_REGEX.find(text)?.groupValues?.get(1)?.lowercase()
        if (atMatch != null && atMatch !in RESERVED_SEGMENTS && PublicFeed.handle.matches(atMatch)) {
            return atMatch
        }
        // Google/DuckDuckGo result titles often start with "Username on Instagram:" or "username (@handle)"
        val prefix = Regex("""^([A-Za-z0-9._]{2,30})\s+on\s+Instagram""", RegexOption.IGNORE_CASE)
            .find(text)
            ?.groupValues
            ?.get(1)
            ?.lowercase()
        if (prefix != null && prefix !in RESERVED_SEGMENTS && PublicFeed.handle.matches(prefix)) {
            return prefix
        }
        return null
    }

    private fun extractQueryParam(rawQuery: String?, key: String): String? {
        if (rawQuery.isNullOrBlank()) return null
        for (pair in rawQuery.split('&')) {
            val eq = pair.indexOf('=')
            if (eq <= 0) continue
            val k = pair.substring(0, eq)
            if (k.equals(key, ignoreCase = true)) {
                val v = pair.substring(eq + 1)
                return runCatching { URLDecoder.decode(v, StandardCharsets.UTF_8.name()) }
                    .getOrDefault(v)
            }
        }
        return null
    }
}

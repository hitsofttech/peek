package com.mustafashakir.peek.data.instagram

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener

/** Reads a public profile card. Do not treat a login wall or suggested accounts as the owner. */
internal object PublicProfileEmbed {
    private val script = Regex("""(?is)<script\b[^>]*>(.*?)</script>""")
    private val context = Regex(""""contextJSON"\s*:\s*""")
    private val anchor = Regex("""(?is)<a\b[^>]*?\bhref=["'](?:https://(?:www\.|m\.)?instagram\.com)?/([^"'?#]*)(?:[?#][^"']*)?["'][^>]*>(.*?)</a>""")
    private val image = Regex("""(?is)<img\b[^>]*?\ssrc=["'](https://[^"']+)["']""")
    private val post = Regex("""(?:[A-Za-z0-9._]+/)?(p|reel|reels|tv)/([A-Za-z0-9_-]+)/?""")
    private val videoHint = Regex("""(?i)(video|reel|clip|play_icon|videosprite|mediavideo)""")

    fun parse(name: String, html: String): Pair<Profile, Boolean>? {
        for (match in script.findAll(html)) {
            val body = match.groupValues[1].trim()
            if ("edge_owner_to_timeline_media" !in body && "edge_felix_video_timeline" !in body) continue
            val root = decode(body)
            findOwner(name, root, 0)?.let { return it }
            for (field in context.findAll(body)) {
                val nested = decode(body.substring(field.range.last + 1)) as? String ?: continue
                findOwner(name, decode(nested), 0)?.let { return it }
            }
        }

        var verified = false
        var avatar = ""
        val items = linkedMapOf<String, FeedItem>()
        for (link in anchor.findAll(html)) {
            val path = link.groupValues[1]
            val innerHtml = link.groupValues[2]
            val src = image.find(innerHtml)?.groupValues?.get(1)?.replace("&amp;", "&").orEmpty()
            if (path.trimEnd('/').equals(name, true)) {
                verified = true
                if (src.isNotBlank()) avatar = src
                continue
            }
            val route = post.matchEntire(path) ?: continue
            val code = route.groupValues[2]
            val isReelOrVideo = route.groupValues[1] != "p" || videoHint.containsMatchIn(innerHtml)
            if (src.isNotBlank()) items[code] = FeedItem(code, src, "", isReelOrVideo, "")
        }
        if (!verified || items.isEmpty()) return null
        return Profile(name, avatar, items.values.toList(), "", true, "Showing the public profile preview.") to false
    }

    private fun decode(json: String): Any? = try {
        JSONTokener(json).nextValue()
    } catch (_: JSONException) {
        null
    }

    private fun findOwner(name: String, node: Any?, depth: Int): Pair<Profile, Boolean>? {
        if (depth > 40) return null
        when (node) {
            is JSONObject -> {
                node.timeline(name)?.let { return it }
                for (key in node.keys()) findOwner(name, node.opt(key), depth + 1)?.let { return it }
            }
            is JSONArray -> for (i in 0 until node.length()) {
                findOwner(name, node.opt(i), depth + 1)?.let { return it }
            }
        }
        return null
    }
}

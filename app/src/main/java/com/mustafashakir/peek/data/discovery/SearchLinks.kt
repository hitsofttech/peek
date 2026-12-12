package com.mustafashakir.peek.data.discovery

import com.mustafashakir.peek.data.facebook.isFacebookPage
import java.net.URI
import java.net.URLDecoder
import java.util.Base64

/** Read redirect targets locally. Never fetch the intermediate tracking URL to discover its target. */
internal object SearchLinks {
    private val fields = setOf("url","q","u","uddg","target","dest","destination","redirect","redirect_url","to","r","ru","href","link")
    private val instagram = setOf("instagram.com","www.instagram.com","m.instagram.com","instagr.am")
    private val yahoo = Regex("/RU=([^/]+)", RegexOption.IGNORE_CASE)

    private fun decode(value: String) = runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)

    fun social(input: String, depth: Int = 0): URI? {
        if (depth > 3 || input.length !in 1..8192) return null
        val raw = input.trim().trimEnd('.', ',', ';', ')', ']').replace("&amp;", "&")
        val normalized = when {
            raw.startsWith("//") -> "https:$raw"
            raw.startsWith("http://") -> "https://" + raw.drop(7)
            else -> raw
        }
        val uri = runCatching { URI(normalized) }.getOrNull() ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (uri.scheme != "https" || uri.userInfo != null || uri.port !in listOf(-1, 443)) return null
        if (host in instagram || isFacebookPage(normalized)) return uri
        if (host == "yahoo.com" || host.endsWith(".yahoo.com")) {
            yahoo.find(uri.rawPath)?.groupValues?.get(1)?.let { encoded ->
                social(decode(encoded), depth + 1)?.let { return it }
            }
        }
        for (part in uri.rawQuery.orEmpty().split('&').take(32)) {
            if (part.substringBefore('=').lowercase() !in fields) continue
            var value = decode(part.substringAfter('=', ""))
            if (value.startsWith("a1") && (host == "bing.com" || host.endsWith(".bing.com"))) {
                value = runCatching { String(Base64.getUrlDecoder().decode(value.drop(2)), Charsets.UTF_8) }
                    .getOrDefault("")
            }
            if (value.startsWith("https%3A", true)) value = decode(value)
            if (value.startsWith("https://") || value.startsWith("http://") || value.startsWith("//")) {
                social(value, depth + 1)?.let { return it }
            }
        }
        return null
    }
}

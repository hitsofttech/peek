package com.mustafashakir.peek.data.instagram

import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

internal data class PublicSearchAccount(
    val username: String,
    val displayName: String,
    val description: String,
    val avatarUrl: String = "",
    val sourceLabel: String = "Desktop search",
)

/** Parsers for saved legacy directory payloads. All network searches use DesktopSearch. */
internal object PublicAccountSearch {
    private val lenientJson = Json { isLenient = true }

    internal fun parseSparqlResults(rawJson: String, limit: Int = 12): List<PublicSearchAccount> {
        val root = runCatching { lenientJson.parseToJsonElement(rawJson) as? JsonObject }.getOrNull()
            ?: return emptyList()
        val bindings = (root["results"] as? JsonObject)?.get("bindings") as? JsonArray ?: return emptyList()
        val accounts = linkedMapOf<String, PublicSearchAccount>()
        for (el in bindings) {
            if (accounts.size >= limit) break
            val row = el as? JsonObject ?: continue
            val rawHandle = ((row["ig"] as? JsonObject)?.get("value")?.jsonPrimitive?.contentOrNull).orEmpty()
                .trim()
                .removePrefix("@")
                .substringBefore('/')
                .substringBefore('?')
                .lowercase()
            if (!PublicFeed.handle.matches(rawHandle) || rawHandle == "." || rawHandle == "..") continue
            if (rawHandle in accounts) continue

            val label = ((row["itemLabel"] as? JsonObject)?.get("value")?.jsonPrimitive?.contentOrNull).orEmpty().trim()
            val description = ((row["itemDescription"] as? JsonObject)?.get("value")?.jsonPrimitive?.contentOrNull).orEmpty().trim()
            val rawImage = ((row["image"] as? JsonObject)?.get("value")?.jsonPrimitive?.contentOrNull).orEmpty().trim()
            val avatarUrl = toWikimediaRasterThumbnail(rawImage)

            accounts[rawHandle] = PublicSearchAccount(
                username = rawHandle,
                displayName = label.ifBlank { rawHandle },
                description = description.ifBlank { "Public Instagram account" },
                avatarUrl = avatarUrl,
            )
        }
        return accounts.values.toList()
    }

    internal fun parseWbGetClaimsHandle(rawJson: String): String? {
        val root = runCatching { lenientJson.parseToJsonElement(rawJson) as? JsonObject }.getOrNull()
            ?: return null
        val p2003 = (root["claims"] as? JsonObject)?.get("P2003") as? JsonArray ?: return null
        for (el in p2003) {
            val claim = el as? JsonObject ?: continue
            val value = (((claim["mainsnak"] as? JsonObject)
                ?.get("datavalue") as? JsonObject)
                ?.get("value")?.jsonPrimitive?.contentOrNull)
                .orEmpty()
                .trim()
                .removePrefix("@")
                .lowercase()
            if (PublicFeed.handle.matches(value) && value != "." && value != "..") {
                return value
            }
        }
        return null
    }

    internal fun toWikimediaRasterThumbnail(rawImageUri: String, widthPx: Int = 250): String {
        if (rawImageUri.isBlank()) return ""
        val marker = "Special:FilePath/"
        val idx = rawImageUri.indexOf(marker, ignoreCase = true)
        if (idx >= 0) {
            val filePart = rawImageUri.substring(idx + marker.length).substringBefore('?')
            if (filePart.isNotBlank()) {
                return "https://commons.wikimedia.org/wiki/Special:FilePath/$filePart?width=$widthPx"
            }
        }
        return if (rawImageUri.startsWith("http://")) {
            "https://" + rawImageUri.removePrefix("http://")
        } else if (rawImageUri.startsWith("https://")) {
            rawImageUri
        } else {
            val encoded = URLEncoder.encode(rawImageUri, StandardCharsets.UTF_8.name()).replace("+", "%20")
            "https://commons.wikimedia.org/wiki/Special:FilePath/$encoded?width=$widthPx"
        }
    }

    internal fun escapeSparqlLiteral(input: String): String =
        input
            .replace("\\", " ")
            .replace("\"", " ")
            .replace("\n", " ")
            .replace("\r", " ")
            .replace("\t", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(80)
}

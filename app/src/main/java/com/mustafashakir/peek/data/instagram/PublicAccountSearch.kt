package com.mustafashakir.peek.data.instagram

import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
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
    val sourceLabel: String = "Verified public directory",
)

/**
 * Multi-method signed-out public Instagram account discovery.
 *
 * Since Meta restricts unauthenticated `/web/search/topsearch/` (HTTP 404 without login cookies),
 * Vista resolves natural-language creator, brand, media, club, and organization searches via
 * Wikidata's open public APIs (`P2003` = Instagram username, `P18`/`P154` = Wikimedia Commons
 * rasterized thumbnail), with zero credentials, zero scraping of gated endpoints, and zero CAPTCHAs.
 */
internal object PublicAccountSearch {
    private const val USER_AGENT = "Vista/1.2.4 (Android; https://github.com/hitsofttech/peek)"
    private val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }
    private val client = OkHttpClient.Builder()
        .callTimeout(8, TimeUnit.SECONDS)
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun search(query: String, limit: Int = 12): List<PublicSearchAccount> = withContext(Dispatchers.IO) {
        val cleaned = query.trim().removePrefix("@")
        if (cleaned.length < 2) return@withContext emptyList()

        val sparqlResults = runCatching { queryWikidataSparql(cleaned, limit) }.getOrDefault(emptyList())
        if (sparqlResults.isNotEmpty()) return@withContext sparqlResults

        runCatching { queryWikidataMediaWikiFallback(cleaned, limit) }.getOrDefault(emptyList())
    }

    private suspend fun queryWikidataSparql(query: String, limit: Int): List<PublicSearchAccount> {
        val escaped = escapeSparqlLiteral(query)
        if (escaped.isBlank()) return emptyList()
        val sparql = """
            SELECT ?item ?itemLabel ?itemDescription ?ig ?image WHERE {
              SERVICE wikibase:mwapi {
                bd:serviceParam wikibase:api "EntitySearch" .
                bd:serviceParam wikibase:endpoint "www.wikidata.org" .
                bd:serviceParam mwapi:search "$escaped" .
                bd:serviceParam mwapi:language "en" .
                ?item wikibase:apiOutputItem mwapi:item .
                ?num wikibase:apiOrdinal true .
              }
              ?item wdt:P2003 ?ig .
              OPTIONAL { ?item wdt:P18 ?img18 }
              OPTIONAL { ?item wdt:P154 ?img154 }
              BIND(COALESCE(?img154, ?img18) AS ?image)
              SERVICE wikibase:label { bd:serviceParam wikibase:language "en". }
            }
            ORDER BY ?num
            LIMIT ${limit * 2}
        """.trimIndent()

        val url = "https://query.wikidata.org/sparql".toHttpUrl().newBuilder()
            .addQueryParameter("query", sparql)
            .build()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/sparql-results+json")
            .build()

        val body = executeString(request)
        return parseSparqlResults(body, limit)
    }

    private suspend fun queryWikidataMediaWikiFallback(query: String, limit: Int): List<PublicSearchAccount> {
        val searchUrl = "https://www.wikidata.org/w/api.php".toHttpUrl().newBuilder()
            .addQueryParameter("action", "wbsearchentities")
            .addQueryParameter("search", query)
            .addQueryParameter("language", "en")
            .addQueryParameter("limit", "7")
            .addQueryParameter("format", "json")
            .build()
        val searchBody = executeString(
            Request.Builder()
                .url(searchUrl)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .build(),
        )
        val searchJson = runCatching { lenientJson.parseToJsonElement(searchBody) as? JsonObject }.getOrNull()
            ?: return emptyList()
        val hits = searchJson["search"] as? JsonArray ?: return emptyList()
        val orderedIds = mutableListOf<String>()
        val metaById = linkedMapOf<String, Pair<String, String>>()
        for (el in hits) {
            val hit = el as? JsonObject ?: continue
            val id = hit["id"]?.jsonPrimitive?.contentOrNull.orEmpty()
            if (!id.matches(Regex("Q[0-9]+"))) continue
            orderedIds += id
            val lbl = hit["label"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val dsc = hit["description"]?.jsonPrimitive?.contentOrNull.orEmpty()
            metaById[id] = lbl to dsc
        }
        if (orderedIds.isEmpty()) return emptyList()

        val results = linkedMapOf<String, PublicSearchAccount>()
        for (entityId in orderedIds) {
            if (results.size >= limit) break
            val claimsUrl = "https://www.wikidata.org/w/api.php".toHttpUrl().newBuilder()
                .addQueryParameter("action", "wbgetclaims")
                .addQueryParameter("entity", entityId)
                .addQueryParameter("property", "P2003")
                .addQueryParameter("format", "json")
                .build()
            val claimsBody = runCatching {
                executeString(
                    Request.Builder()
                        .url(claimsUrl)
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "application/json")
                        .build(),
                )
            }.getOrNull() ?: continue
            val handle = parseWbGetClaimsHandle(claimsBody) ?: continue
            if (handle !in results) {
                val (label, desc) = metaById[entityId] ?: (handle to "")
                results[handle] = PublicSearchAccount(
                    username = handle,
                    displayName = label.ifBlank { handle },
                    description = desc.ifBlank { "Verified public Instagram account" },
                )
            }
        }
        return results.values.toList()
    }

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

    private suspend fun executeString(request: Request): String =
        suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) continuation.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    try {
                        val text = response.use {
                            if (!it.isSuccessful) throw IOException("HTTP ${it.code}")
                            it.body?.string().orEmpty()
                        }
                        if (continuation.isActive) continuation.resume(text)
                    } catch (e: IOException) {
                        if (continuation.isActive) continuation.resumeWithException(e)
                    }
                }
            })
        }
}

package com.mustafashakir.peek

import com.mustafashakir.peek.data.instagram.DesktopWebProfileLoader
import com.mustafashakir.peek.data.instagram.InstagramDiscoveryParser
import com.mustafashakir.peek.data.instagram.PublicAccountSearch
import com.mustafashakir.peek.ui.instagram.DiscoverySearchEngine
import com.mustafashakir.peek.ui.instagram.buildDiscoverySearchUrl
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountReelsAndSearchTest {

    @Test
    fun desktopWebExtractorParsesDomAnchorsRelayScriptsAndFiltersForeignOwners() {
        val relayScript = buildJsonObject {
            put(
                "data",
                buildJsonObject {
                    put(
                        "user",
                        buildJsonObject {
                            put("username", "nasa")
                            put("pk", "528817151")
                            put("profile_pic_url_hd", "https://cdn.example.invalid/nasa_avatar.jpg")
                            put(
                                "xdt_api__v1__clips__user__connection_v2",
                                buildJsonObject {
                                    put(
                                        "edges",
                                        buildJsonArray {
                                            add(
                                                buildJsonObject {
                                                    put(
                                                        "node",
                                                        buildJsonObject {
                                                            put(
                                                                "media",
                                                                buildJsonObject {
                                                                    put("code", "C_RelayClip01")
                                                                    put("product_type", "clips")
                                                                    put("media_type", 2)
                                                                    put(
                                                                        "image_versions2",
                                                                        buildJsonObject {
                                                                            put(
                                                                                "candidates",
                                                                                buildJsonArray {
                                                                                    add(
                                                                                        buildJsonObject {
                                                                                            put("url", "https://cdn.example.invalid/clip01.jpg")
                                                                                        },
                                                                                    )
                                                                                },
                                                                            )
                                                                        },
                                                                    )
                                                                    put(
                                                                        "video_versions",
                                                                        buildJsonArray {
                                                                            add(
                                                                                buildJsonObject {
                                                                                    put("url", "https://cdn.example.invalid/clip01.mp4")
                                                                                },
                                                                            )
                                                                        },
                                                                    )
                                                                    put(
                                                                        "caption",
                                                                        buildJsonObject {
                                                                            put("text", "Artemis lunar flyby")
                                                                        },
                                                                    )
                                                                },
                                                            )
                                                        },
                                                    )
                                                },
                                            )
                                        },
                                    )
                                },
                            )
                        },
                    )
                },
            )
        }.toString()

        val payload = buildJsonObject {
            put("href", "https://www.instagram.com/nasa/reels/")
            put("title", "NASA (@nasa) • Instagram reels")
            put("ogImage", "https://cdn.example.invalid/og_nasa.jpg")
            put("loginWall", false)
            put("privatePage", false)
            put(
                "anchors",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("href", "/nasa/reel/C_DomReel02/")
                            put("img", "https://cdn.example.invalid/reel02.jpg")
                            put("alt", "Hubble deep field zoom")
                            put("text", "")
                            put("videoHint", true)
                        },
                    )
                    add(
                        buildJsonObject {
                            put("href", "/reel/C_DomReel03/")
                            put("img", "https://cdn.example.invalid/reel03.jpg")
                            put("alt", "Mars rover panorama")
                            put("text", "")
                            put("videoHint", true)
                        },
                    )
                    add(
                        buildJsonObject {
                            put("href", "/other_account/reel/C_Foreign99/")
                            put("img", "https://cdn.example.invalid/foreign.jpg")
                            put("alt", "Should be ignored")
                            put("text", "")
                            put("videoHint", true)
                        },
                    )
                },
            )
            put(
                "scripts",
                buildJsonArray {
                    add(relayScript)
                },
            )
        }.toString()

        val profile = DesktopWebProfileLoader.parseExtractedProfileJson(
            username = "nasa",
            rawJson = payload,
            defaultReelRoute = true,
        )
        assertNotNull(profile)
        requireNotNull(profile)
        assertTrue(profile.accessible)
        assertEquals("nasa", profile.name)
        assertEquals("528817151", profile.id)
        assertEquals("https://cdn.example.invalid/nasa_avatar.jpg", profile.avatar)
        assertEquals(
            listOf("C_RelayClip01", "C_DomReel02", "C_DomReel03"),
            profile.items.map { it.code },
        )
        assertTrue(profile.items.all { it.reel })
        assertEquals("https://cdn.example.invalid/clip01.mp4", profile.items.first().video)
        assertEquals("Hubble deep field zoom", profile.items[1].caption)
    }

    @Test
    fun desktopWebExtractorDetectsPrivateAccountsAndMergesScrollPages() {
        val privateJson = """{"href":"https://www.instagram.com/secret/","privatePage":true,"anchors":[],"scripts":[]}"""
        val privateProfile = DesktopWebProfileLoader.parseExtractedProfileJson("secret", privateJson, false)
        assertNotNull(privateProfile)
        assertTrue(privateProfile!!.privateAccount)
        assertFalse(privateProfile.accessible)

        val page1 = DesktopWebProfileLoader.parseExtractedProfileJson(
            "natgeo",
            """{"anchors":[{"href":"/natgeo/reel/ReelA1/","img":"","alt":"First","videoHint":true}],"scripts":[]}""",
            true,
        )!!
        val page2 = DesktopWebProfileLoader.parseExtractedProfileJson(
            "natgeo",
            """{"ogImage":"https://cdn.example.invalid/natgeo.jpg","anchors":[
                {"href":"/natgeo/reel/ReelA1/","img":"https://cdn.example.invalid/a1.jpg","alt":"First HD","videoHint":true},
                {"href":"/natgeo/reel/ReelB2/","img":"https://cdn.example.invalid/b2.jpg","alt":"Second","videoHint":true}
            ],"scripts":[]}""",
            true,
        )!!
        val merged = DesktopWebProfileLoader.mergeProfiles(page1, page2)
        assertEquals(listOf("ReelA1", "ReelB2"), merged.items.map { it.code })
        assertEquals("https://cdn.example.invalid/a1.jpg", merged.items.first().image)
        assertEquals("https://cdn.example.invalid/natgeo.jpg", merged.avatar)
    }

    @Test
    fun discoveryParserUnwrapsGoogleAndDuckDuckGoSearchResults() {
        val googleRedirect =
            "https://www.google.com/url?q=https%3A%2F%2Fwww.instagram.com%2Fnasa%2Freel%2FC_Space01%2F%3Figsh%3Dxyz&sa=U&ved=2ah"
        val ddgRedirect =
            "https://duckduckgo.com/l/?uddg=https%3A%2F%2Fwww.instagram.com%2Freel%2FD_Ocean02%2F&rut=123"

        assertEquals(
            "https://www.instagram.com/nasa/reel/C_Space01/",
            InstagramDiscoveryParser.unwrapInstagramUrl(googleRedirect),
        )
        assertEquals(
            "https://www.instagram.com/reel/D_Ocean02/",
            InstagramDiscoveryParser.unwrapInstagramUrl(ddgRedirect),
        )

        val domJson = buildJsonObject {
            put("pageUrl", "https://duckduckgo.com/?q=site:instagram.com+natgeo")
            put("pageTitle", "Search")
            put(
                "links",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("href", googleRedirect)
                            put("text", "NASA (@nasa) Spacewalk Reel")
                            put("img", "")
                        },
                    )
                    add(
                        buildJsonObject {
                            put("href", ddgRedirect)
                            put("text", "National Geographic (@natgeo) Ocean Reel")
                            put("img", "")
                        },
                    )
                    add(
                        buildJsonObject {
                            put("href", "https://www.instagram.com/natgeotravel/reels/")
                            put("text", "NatGeo Travel")
                            put("img", "")
                        },
                    )
                    add(
                        buildJsonObject {
                            put("href", "https://www.instagram.com/accounts/login/")
                            put("text", "Login")
                            put("img", "")
                        },
                    )
                    add(
                        buildJsonObject {
                            put("href", "https://www.instagram.com/explore/")
                            put("text", "Explore")
                            put("img", "")
                        },
                    )
                },
            )
        }.toString()

        val result = InstagramDiscoveryParser.parseDomScanJson(domJson)
        assertEquals(listOf("nasa", "natgeo", "natgeotravel"), result.accounts.map { it.username })
        assertEquals(listOf("C_Space01", "D_Ocean02"), result.media.map { it.code })
        assertEquals("nasa", result.media[0].ownerHint)
        assertEquals("natgeo", result.media[1].ownerHint)
        assertTrue(result.media.all { it.isReel })
    }

    @Test
    fun multiLinkClipboardExtractionCollectsAllReelsAndAccounts() {
        val copiedBlock = """
            Check out these Reels:
            1) https://www.instagram.com/reel/AbCdEf123/
            2) https://instagram.com/nasa/reels/XyZ987_65/?igsh=abc
            3) https://www.instagram.com/natgeo/
        """.trimIndent()

        val extracted = InstagramDiscoveryParser.extractAllFromFreeText(copiedBlock)
        assertEquals(listOf("AbCdEf123", "XyZ987_65"), extracted.media.map { it.code })
        assertEquals(listOf("nasa", "natgeo"), extracted.accounts.map { it.username })
    }

    @Test
    fun publicAccountSearchParsesWikidataSparqlAndRasterizesWikimediaImages() {
        val sparqlJson = """
            {
              "results": {
                "bindings": [
                  {
                    "ig": { "type": "literal", "value": "natgeo" },
                    "itemLabel": { "type": "literal", "value": "National Geographic" },
                    "itemDescription": { "type": "literal", "value": "monthly geography and science magazine" },
                    "image": { "type": "uri", "value": "http://commons.wikimedia.org/wiki/Special:FilePath/Natgeologo.svg" }
                  },
                  {
                    "ig": { "type": "literal", "value": "natgeo" },
                    "itemLabel": { "type": "literal", "value": "Duplicate Entry" }
                  },
                  {
                    "ig": { "type": "literal", "value": "nasa" },
                    "itemLabel": { "type": "literal", "value": "NASA" },
                    "itemDescription": { "type": "literal", "value": "United States space agency" }
                  }
                ]
              }
            }
        """.trimIndent()

        val results = PublicAccountSearch.parseSparqlResults(sparqlJson)
        assertEquals(2, results.size)
        assertEquals("natgeo", results[0].username)
        assertEquals("National Geographic", results[0].displayName)
        assertEquals(
            "https://commons.wikimedia.org/wiki/Special:FilePath/Natgeologo.svg?width=250",
            results[0].avatarUrl,
        )
        assertEquals("nasa", results[1].username)

        val claimsJson = """
            {"claims":{"P2003":[{"mainsnak":{"datavalue":{"value":"NatGeoChannel"}}}]}}
        """.trimIndent()
        assertEquals("natgeochannel", PublicAccountSearch.parseWbGetClaimsHandle(claimsJson))

        val ddgUrl = buildDiscoverySearchUrl(DiscoverySearchEngine.DDG_REELS, "national geographic")
        assertTrue(ddgUrl.startsWith("https://duckduckgo.com/?q="))
        assertTrue(ddgUrl.contains("instagram.com"))
    }
}

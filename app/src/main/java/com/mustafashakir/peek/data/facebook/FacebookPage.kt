package com.mustafashakir.peek.data.facebook

import java.net.URI

private val hosts = setOf(
    "facebook.com",
    "www.facebook.com",
    "m.facebook.com",
    "web.facebook.com",
    "mbasic.facebook.com",
)

internal fun isFacebookPage(url: String): Boolean {
    val uri = runCatching { URI(url) }.getOrNull() ?: return false
    return uri.scheme == "https" && uri.userInfo == null && uri.port in setOf(-1, 443) &&
        uri.host?.lowercase() in hosts
}

internal fun publicPageUrl(input: String): String? {
    val value = input.trim().removePrefix("@")
    if (value.matches(Regex("[a-zA-Z0-9][a-zA-Z0-9._-]{0,99}"))) return "https://www.facebook.com/$value/"
    return value.takeIf(::isFacebookPage)
}

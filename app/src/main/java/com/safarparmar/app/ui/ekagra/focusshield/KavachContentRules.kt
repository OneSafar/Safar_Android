package com.safarparmar.app.ui.ekagra.focusshield

import java.net.IDN
import java.net.URI
import java.util.Locale

enum class KavachContentFeature(val targetPackage: String) {
    INSTAGRAM_REELS("com.instagram.android"),
    WEBSITES("com.android.chrome"),
}

data class KavachContentRules(
    val reelsEnabled: Boolean = false,
    val websitesEnabled: Boolean = false,
    val reelsConsent: Boolean = false,
    val websitesConsent: Boolean = false,
    val domains: Set<String> = emptySet(),
) {
    fun enabled(feature: KavachContentFeature): Boolean = when (feature) {
        KavachContentFeature.INSTAGRAM_REELS -> reelsEnabled
        KavachContentFeature.WEBSITES -> websitesEnabled
    }

    fun consented(feature: KavachContentFeature): Boolean = when (feature) {
        KavachContentFeature.INSTAGRAM_REELS -> reelsConsent
        KavachContentFeature.WEBSITES -> websitesConsent
    }

    fun canInspect(feature: KavachContentFeature): Boolean =
        enabled(feature) && consented(feature) &&
            (feature != KavachContentFeature.WEBSITES || domains.isNotEmpty())
}

internal object KavachWebsiteHost {
    fun parse(input: String): String? {
        val value = input.trim()
        if (value.isEmpty() || value.any { it.isWhitespace() || it.isISOControl() || it == '\\' }) return null
        val url = if ("://" in value) value else "https://$value"
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        if (uri.scheme.lowercase(Locale.ROOT) !in setOf("http", "https")) return null
        val authority = uri.rawAuthority ?: return null
        if ('@' in authority || '%' in authority || '[' in authority || ']' in authority) return null
        val hostname = authority.substringBefore(':').removeSuffix(".")
        val port = authority.substringAfter(':', missingDelimiterValue = "")
        if (':' in authority && port.toIntOrNull()?.let { it in 1..65535 } != true) return null
        val host = runCatching { IDN.toASCII(hostname, IDN.USE_STD3_ASCII_RULES) }
            .getOrNull()?.lowercase(Locale.ROOT) ?: return null
        if (host.length > 253 || '.' !in host || host.split('.').any(String::isEmpty)) return null
        return host
    }

    fun isBlocked(host: String, domains: Set<String>): Boolean =
        domains.any { host == it || host.endsWith(".$it") }
}

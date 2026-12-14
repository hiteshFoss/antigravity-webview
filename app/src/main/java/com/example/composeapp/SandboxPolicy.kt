package com.example.composeapp

import java.io.ByteArrayOutputStream

/**
 * Pure security and navigation policy helpers for the sandboxed WebView.
 */
object SandboxPolicy {
    private val INTENT_FALLBACK_REGEX = Regex("(?:^|;|#Intent;)S\\.browser_fallback_url=([^;]+)")
    private val HOST_LABEL_REGEX = Regex("^[a-z0-9](?:[a-z0-9-]*[a-z0-9])?$")

    /**
     * Strips the '; wv' WebView token so Google Sign-In works directly inside this
     * isolated sandbox instead of rejecting the embedded WebView or handing off to Chrome.
     */
    fun sanitizeUserAgent(userAgent: String): String =
        userAgent.replace("; wv)", ")").replace("; wv;", ";")

    /**
     * Returns true only for google.com and valid subdomains (used to scope privileged origins).
     */
    fun isAllowedGoogleHost(host: String?): Boolean {
        val raw = host?.trim()?.lowercase() ?: return false
        val normalized = if (raw.endsWith('.') && !raw.endsWith("..")) {
            raw.dropLast(1)
        } else {
            raw
        }
        if (normalized.isEmpty() || normalized.startsWith('.')) return false
        if (normalized != "google.com" && !normalized.endsWith(".google.com")) return false

        val labels = normalized.split('.')
        return labels.all { HOST_LABEL_REGEX.matches(it) }
    }

    /**
     * Extracts a valid HTTPS fallback URL from an Android intent:// URI, preserving '+' characters.
     */
    fun extractHttpsFallback(rawUrl: String): String? {
        if (!rawUrl.startsWith("intent:", ignoreCase = true)) return null

        val fragmentStart = rawUrl.indexOf('#')
        val queryStart = rawUrl.indexOf('?')
        if (queryStart != -1 && (fragmentStart == -1 || queryStart < fragmentStart)) {
            val queryEnd = if (fragmentStart != -1) fragmentStart else rawUrl.length
            if (queryStart + 1 < queryEnd) {
                for (pair in rawUrl.substring(queryStart + 1, queryEnd).split('&')) {
                    val eq = pair.indexOf('=')
                    if (eq > 0 && pair.substring(0, eq) == "browser_fallback_url") {
                        val decoded = percentDecode(pair.substring(eq + 1))
                        if (isValidHttpsUrl(decoded)) return decoded
                    }
                }
            }
        }

        if (fragmentStart == -1) return null
        val fragment = rawUrl.substring(fragmentStart)
        val match = INTENT_FALLBACK_REGEX.find(fragment)?.groupValues?.get(1) ?: return null
        val decoded = percentDecode(match)
        return decoded?.takeIf(::isValidHttpsUrl)
    }

    /**
     * Validates that [url] uses the https:// scheme with a non-empty host without failing on
     * unencoded characters (e.g., '[', ']', spaces) inside query strings or fragments.
     */
    fun isValidHttpsUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        if (!url.startsWith("https://", ignoreCase = true)) return false

        val afterScheme = url.substring(8)
        val endOfAuthority = afterScheme.indexOfAny(charArrayOf('/', '?', '#')).let {
            if (it == -1) afterScheme.length else it
        }
        if (endOfAuthority <= 0) return false

        val authority = afterScheme.substring(0, endOfAuthority)
        if (authority.contains('@') || authority.any { it.isWhitespace() }) return false

        val host = if (authority.startsWith('[')) {
            val closeBracket = authority.indexOf(']')
            if (closeBracket <= 1) return false
            val afterBracket = authority.substring(closeBracket + 1)
            if (afterBracket.isNotEmpty() && !isValidPortSuffix(afterBracket)) return false
            authority.substring(1, closeBracket)
        } else {
            val colon = authority.indexOf(':')
            if (colon != -1) {
                if (!isValidPortSuffix(authority.substring(colon))) return false
                authority.substring(0, colon)
            } else {
                authority
            }
        }
        return host.isNotEmpty()
    }

    private fun isValidPortSuffix(suffix: String): Boolean {
        if (!suffix.startsWith(':') || suffix.length <= 1) return false
        val port = suffix.substring(1).toIntOrNull() ?: return false
        return port in 1..65535
    }

    /**
     * Strict RFC-3986 percent-decoder that preserves literal '+' (unlike URLDecoder).
     */
    private fun percentDecode(input: String): String? {
        val out = ByteArrayOutputStream(input.length)
        var i = 0
        while (i < input.length) {
            val c = input[i]
            if (c == '%') {
                if (i + 2 >= input.length) return null
                val hi = input[i + 1].digitToIntOrNull(16) ?: return null
                val lo = input[i + 2].digitToIntOrNull(16) ?: return null
                out.write((hi shl 4) or lo)
                i += 3
            } else {
                val bytes = c.toString().toByteArray(Charsets.UTF_8)
                out.write(bytes, 0, bytes.size)
                i++
            }
        }
        return out.toString(Charsets.UTF_8.name())
    }
}

package com.example.composeapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SandboxPolicyTest {

    @Test
    fun sanitizeUserAgent_removesWebViewTokensOnly() {
        val parenToken = "Mozilla/5.0 (Linux; Android 14; Pixel 8; wv) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36"
        assertEquals(
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36",
            SandboxPolicy.sanitizeUserAgent(parenToken)
        )

        val semiToken = "Mozilla/5.0 (Linux; Android 14; wv; Pixel 8) AppleWebKit/537.36"
        assertEquals(
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36",
            SandboxPolicy.sanitizeUserAgent(semiToken)
        )

        val cleanUa = "Mozilla/5.0 (Linux; Android 14; WvPhone) Chrome/120.0"
        assertEquals(cleanUa, SandboxPolicy.sanitizeUserAgent(cleanUa))
        assertEquals("", SandboxPolicy.sanitizeUserAgent(""))
    }

    @Test
    fun isAllowedGoogleHost_validatesLabelsAndTrailingDots() {
        assertTrue(SandboxPolicy.isAllowedGoogleHost("antigravity.google.com"))
        assertTrue(SandboxPolicy.isAllowedGoogleHost("GEMINI.GOOGLE.COM"))
        assertTrue(SandboxPolicy.isAllowedGoogleHost("  google.com  "))
        assertTrue(SandboxPolicy.isAllowedGoogleHost("google.com."))
        assertTrue(SandboxPolicy.isAllowedGoogleHost("a.b.google.com"))

        assertFalse(SandboxPolicy.isAllowedGoogleHost(".google.com"))
        assertFalse(SandboxPolicy.isAllowedGoogleHost("..google.com"))
        assertFalse(SandboxPolicy.isAllowedGoogleHost("evil..google.com"))
        assertFalse(SandboxPolicy.isAllowedGoogleHost("google.com.."))
        assertFalse(SandboxPolicy.isAllowedGoogleHost("evilgoogle.com"))
        assertFalse(SandboxPolicy.isAllowedGoogleHost("google.com.attacker.org"))
        assertFalse(SandboxPolicy.isAllowedGoogleHost(null))
        assertFalse(SandboxPolicy.isAllowedGoogleHost(""))
        assertFalse(SandboxPolicy.isAllowedGoogleHost("   "))
    }

    @Test
    fun extractHttpsFallback_parsesIntentAndQueryAndPreservesPlus() {
        val intentFragment = "intent://accounts.google.com/Login#Intent;scheme=https;package=com.android.chrome;S.browser_fallback_url=https%3A%2F%2Faccounts.google.com%2FServiceLogin%3Fq%3Da%2Bb;end"
        assertEquals(
            "https://accounts.google.com/ServiceLogin?q=a+b",
            SandboxPolicy.extractHttpsFallback(intentFragment)
        )

        val intentQuery = "INTENT://open?browser_fallback_url=https%3A%2F%2Fgemini.google.com%2Fapp%3Fx%3D1%2B2#Intent;end"
        assertEquals(
            "https://gemini.google.com/app?x=1+2",
            SandboxPolicy.extractHttpsFallback(intentQuery)
        )
    }

    @Test
    fun extractHttpsFallback_rejectsBadKeysSchemesAndMalforms() {
        assertNull(SandboxPolicy.extractHttpsFallback("https://gemini.google.com"))
        assertNull(SandboxPolicy.extractHttpsFallback("intent://foo#Intent;S.browser_fallback_url=javascript%3Aalert(1);end"))
        assertNull(SandboxPolicy.extractHttpsFallback("intent://foo#Intent;S.browser_fallback_url=http%3A%2F%2Fexample.com;end"))
        assertNull(SandboxPolicy.extractHttpsFallback("intent://foo#Intent;S.browser_fallback_url=file%3A%2F%2F%2Fetc%2Fpasswd;end"))
        assertNull(SandboxPolicy.extractHttpsFallback("intent://foo#Intent;fooS.browser_fallback_url=https%3A%2F%2Fgoogle.com;end"))
        assertNull(SandboxPolicy.extractHttpsFallback("intent://foo#Intent;S.browser_fallback_url=https%ZZbroken;end"))
        assertNull(SandboxPolicy.extractHttpsFallback("intent://foo#Intent;end?browser_fallback_url=https%3A%2F%2Fgoogle.com"))
    }

    @Test
    fun isValidHttpsUrl_handlesModernQueryCharsPortsIpv6AndRejectsInvalid() {
        assertTrue(SandboxPolicy.isValidHttpsUrl("HTTPS://antigravity.google.com/chat?filter=[a|b]&s=1 2"))
        assertTrue(SandboxPolicy.isValidHttpsUrl("https://antigravity.google.com:8443/path"))
        assertTrue(SandboxPolicy.isValidHttpsUrl("https://[::1]:8443/test"))

        assertFalse(SandboxPolicy.isValidHttpsUrl("http://antigravity.google.com"))
        assertFalse(SandboxPolicy.isValidHttpsUrl("javascript:alert(1)"))
        assertFalse(SandboxPolicy.isValidHttpsUrl("data:text/html,<script>"))
        assertFalse(SandboxPolicy.isValidHttpsUrl("about:blank"))
        assertFalse(SandboxPolicy.isValidHttpsUrl("https:"))
        assertFalse(SandboxPolicy.isValidHttpsUrl("https://"))
        assertFalse(SandboxPolicy.isValidHttpsUrl("https:///no-host"))
        assertFalse(SandboxPolicy.isValidHttpsUrl("https://:443/path"))
        assertFalse(SandboxPolicy.isValidHttpsUrl("https://user@antigravity.google.com"))
        assertFalse(SandboxPolicy.isValidHttpsUrl("//google.com/relative"))
        assertFalse(SandboxPolicy.isValidHttpsUrl("/relative"))
        assertFalse(SandboxPolicy.isValidHttpsUrl("   "))
        assertFalse(SandboxPolicy.isValidHttpsUrl(null))
    }
}

package com.sxsbsxs.biliandyt.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeLogTest {
    @Test
    fun redactsCookieHeaderAndAuthorization() {
        val result = SafeLog.redact("Cookie: SESSDATA=secret; Authorization: Bearer token-secret")
        assertFalse(result.contains("secret"))
        assertFalse(result.contains("token-secret"))
        assertTrue(result.contains("[REDACTED]"))
    }

    @Test
    fun redactsPasswordAndGenericTokens() {
        val result = SafeLog.redact("password=hunter2 access_token=abc123")
        assertFalse(result.contains("hunter2"))
        assertFalse(result.contains("abc123"))
    }

    @Test
    fun redactsNamedBilibiliAndGoogleSessionCookiesOutsideHeaders() {
        val input = "SESSDATA=bili-secret bili_jct=csrf-secret " +
            "__Secure-1PSID=google-secret HSID=another-secret"
        val result = SafeLog.redact(input)
        listOf("bili-secret", "csrf-secret", "google-secret", "another-secret").forEach {
            assertFalse("Credential leaked: $it", result.contains(it))
        }
    }
}

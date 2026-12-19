package com.sxsbsxs.biliandyt.security
import org.junit.Assert.*
import org.junit.Test
class SafeLogTest {
 @Test fun redactsCookieAndAuthorization() {
  val result=SafeLog.redact("Cookie: SESSDATA=secret; Authorization: Bearer token-secret")
  assertFalse(result.contains("secret")); assertFalse(result.contains("token-secret")); assertTrue(result.contains("[REDACTED]"))
 }
 @Test fun redactsPasswordAndToken() {
  val result=SafeLog.redact("password=hunter2 access_token=abc123")
  assertFalse(result.contains("hunter2")); assertFalse(result.contains("abc123"))
 }
}

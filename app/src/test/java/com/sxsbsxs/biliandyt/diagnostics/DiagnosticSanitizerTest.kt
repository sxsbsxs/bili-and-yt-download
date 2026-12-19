package com.sxsbsxs.biliandyt.diagnostics
import org.junit.Assert.*;import org.junit.Test
class DiagnosticSanitizerTest {
 @Test fun redactsSecrets(){val s=DiagnosticSanitizer.redact("Cookie: SESSDATA=secret; Authorization: Bearer abc123");assertFalse(s.contains("secret"));assertFalse(s.contains("abc123"));assertTrue(s.contains("[REDACTED]"))}
}
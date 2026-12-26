package com.sxsbsxs.biliandyt.diagnostics
import com.sxsbsxs.biliandyt.security.SafeLog
object DiagnosticSanitizer {
 fun redact(input: String): String = SafeLog.redact(input).take(20000)
}

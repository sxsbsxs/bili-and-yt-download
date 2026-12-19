package com.sxsbsxs.biliandyt.diagnostics
object DiagnosticSanitizer {
 private val patterns=listOf(Regex("""(?i)(cookie\s*[:=]\s*)[^\r\n]+"""),Regex("""(?i)(authorization\s*[:=]\s*)(?:bearer\s+)?[^\s,;]+"""),Regex("""(?i)(SESSDATA|bili_jct|DedeUserID|sid|token|access_token)=([^;\s&]+)"""),Regex("""(?i)(password|passwd|密钥)\s*[:=]\s*[^\s,;]+"""))
 fun redact(input:String):String{var out=input;patterns.forEach{p->out=p.replace(out){m->m.groupValues.getOrNull(1).orEmpty()+"[REDACTED]"}};return out.take(20000)}
}
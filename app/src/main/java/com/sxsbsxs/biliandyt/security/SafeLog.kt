package com.sxsbsxs.biliandyt.security
import android.util.Log
object SafeLog {
 private val rules=listOf(
  Regex("(?im)(cookie\\s*[:=]\\s*)[^\\r\\n]+"),
  Regex("(?im)(set-cookie\\s*[:=]\\s*)[^\\r\\n]+"),
  Regex("(?i)(authorization\\s*[:=]\\s*)(?:bearer\\s+)?[^\\s,]+"),
  Regex("(?i)(access[_-]?token|refresh[_-]?token|token|sessdata|bili_jct)(\\s*[:=]\\s*)[^&;\\s,]+"),
  Regex("(?i)(password|passwd|pwd)(\\s*[:=]\\s*)[^&;\\s,]+")
 )
 fun redact(message:String):String=rules.fold(message) { text,regex ->
  regex.replace(text) { m -> "${m.groupValues.getOrElse(1){""}}${m.groupValues.getOrElse(2){""}}[REDACTED]" }
 }
 fun d(tag:String,message:String)=Log.d(tag,redact(message))
 fun i(tag:String,message:String)=Log.i(tag,redact(message))
 fun w(tag:String,message:String)=Log.w(tag,redact(message))
 fun e(tag:String,message:String,error:Throwable?=null)=Log.e(tag,redact(message),error?.let { RuntimeException(redact(it.message.orEmpty())) })
}

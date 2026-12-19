package com.sxsbsxs.biliandyt.security
data class NetscapeCookie(val domain:String,val includeSubdomains:Boolean,val path:String,val secure:Boolean,val expiresEpochSeconds:Long,val name:String,val value:String)
object NetscapeCookieCodec {
 fun parse(text:String):List<NetscapeCookie> = text.lineSequence().mapNotNull{line->val row=line.trim();if(row.isEmpty()||(row.startsWith("#")&&!row.startsWith("#HttpOnly_")))return@mapNotNull null;val f=row.removePrefix("#HttpOnly_").split('\t');if(f.size!=7)return@mapNotNull null;val exp=f[4].toLongOrNull()?:return@mapNotNull null;if(f[0].isBlank()||f[5].isBlank())return@mapNotNull null;NetscapeCookie(f[0],f[1].equals("TRUE",true),f[2],f[3].equals("TRUE",true),exp,f[5],f[6])}.toList()
 fun serialize(cookies:List<NetscapeCookie>):String {
  val rows = cookies.joinToString("\n"){c->
   require(c.name.none{it=='\t'||it=='\n'}&&c.value.none{it=='\t'||it=='\n'})
   listOf(c.domain,if(c.includeSubdomains)"TRUE" else "FALSE",c.path,if(c.secure)"TRUE" else "FALSE",c.expiresEpochSeconds.toString(),c.name,c.value).joinToString("\t")
  }
  return "# Netscape HTTP Cookie File\n$rows\n"
 }
}
package com.sxsbsxs.biliandyt.security
import org.junit.Assert.*;import org.junit.Test
class NetscapeCookieCodecTest {
 @Test fun roundTrips(){val c=NetscapeCookie(".example.com",true,"/",true,2000000000,"SID","cookie-value");assertEquals(c,NetscapeCookieCodec.parse(NetscapeCookieCodec.serialize(listOf(c))).single())}
 @Test fun serializedFileHasNetscapeHeader(){assertTrue(NetscapeCookieCodec.serialize(emptyList()).startsWith("# Netscape HTTP Cookie File\n"))}
 @Test fun ignoresMalformed(){assertTrue(NetscapeCookieCodec.parse("# comment\ninvalid").isEmpty())}
 @Test fun preservesHttpOnlyPrefixAndEmptyValues(){
  val source="# Netscape HTTP Cookie File\n#HttpOnly_.youtube.com\tTRUE\t/\tTRUE\t0\tSID\t\n"
  val parsed=NetscapeCookieCodec.parse(source).single()
  assertTrue(parsed.httpOnly)
  assertEquals("", parsed.value)
  assertTrue(NetscapeCookieCodec.serialize(listOf(parsed)).contains("#HttpOnly_.youtube.com"))
 }
}
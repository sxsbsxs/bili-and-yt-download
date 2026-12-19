package com.sxsbsxs.biliandyt.security
import org.junit.Assert.*;import org.junit.Test
class NetscapeCookieCodecTest {
 @Test fun roundTrips(){val c=NetscapeCookie(".example.com",true,"/",true,2000000000,"SID","cookie-value");assertEquals(c,NetscapeCookieCodec.parse(NetscapeCookieCodec.serialize(listOf(c))).single())}
 @Test fun serializedFileHasNetscapeHeader(){assertTrue(NetscapeCookieCodec.serialize(emptyList()).startsWith("# Netscape HTTP Cookie File\\n"))}
 @Test fun ignoresMalformed(){assertTrue(NetscapeCookieCodec.parse("# comment\ninvalid").isEmpty())}
}
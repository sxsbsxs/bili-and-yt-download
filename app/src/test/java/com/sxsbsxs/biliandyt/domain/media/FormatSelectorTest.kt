package com.sxsbsxs.biliandyt.domain.media
import org.junit.Assert.*;import org.junit.Test
class FormatSelectorTest {
 @Test fun excludesDrmFormats(){val a=FormatInfo("a","x","mp4",null,"avc","aac",720,720,30f,1000,null,"720p",MediaKind.VIDEO_AUDIO,"https");val b=a.copy(id="b",height=1080,drmProtected=true);assertEquals("a",FormatSelector.select(listOf(a,b),FormatPreference.BEST_VIDEO)?.id)}
 @Test fun selectsAudioOnly(){val a=FormatInfo("a","x","m4a",null,null,"aac",null,null,null,128,null,"128k",MediaKind.AUDIO_ONLY,"https");assertEquals("a",FormatSelector.select(listOf(a),FormatPreference.AUDIO_ONLY)?.id)}
}
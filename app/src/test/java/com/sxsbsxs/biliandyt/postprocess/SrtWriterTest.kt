package com.sxsbsxs.biliandyt.postprocess
import org.junit.Assert.*;import org.junit.Test
class SrtWriterTest {
 @Test fun sortsAndFormats(){val s=SrtWriter.write(listOf(SubtitleCue(1000,2000,"hello"),SubtitleCue(0,500,"first")));assertTrue(s.startsWith("1\n00:00:00,000 --> 00:00:00,500"));assertTrue(s.contains("2\n00:00:01,000 --> 00:00:02,000"))}
}
package com.sxsbsxs.biliandyt.engine.ytdlp
import org.junit.Assert.*;import org.junit.Test
class YtDlpArgumentPolicyTest {
 @Test fun allowsSafeFlags(){assertEquals(listOf("--no-playlist","--format","best"),YtDlpArgumentPolicy.validate(listOf("--no-playlist","--format","best")))}
 @Test(expected=IllegalArgumentException::class) fun blocksExec(){YtDlpArgumentPolicy.validate(listOf("--exec=touch /tmp/x"))}
}
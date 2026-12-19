package com.sxsbsxs.biliandyt.storage
import org.junit.Assert.*;import org.junit.Test
class FileNameTemplateTest {
 @Test fun sanitizesTokens(){assertEquals("UP - title_ - 1080P.mp4",FileNameTemplate.render("{uploader} - {title} - {quality}",FileNameContext("title/","UP",quality="1080P"),"mp4"))}
 @Test fun blankNameFallback(){assertEquals("video.mp4",FileNameTemplate.render("{uploader}",FileNameContext("x"),"mp4"))}
}
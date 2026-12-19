package com.sxsbsxs.biliandyt.storage
import org.junit.Assert.*;import org.junit.Test
class DownloadSizeEstimatorTest {
 @Test fun estimatesBitrate(){assertEquals(900000L,DownloadSizeEstimator.fromBitrateKbps(120,60))}
 @Test fun unknownIsNull(){assertNull(DownloadSizeEstimator.fromBitrateKbps(0,60))}
}
package com.sxsbsxs.biliandyt.engine.bilibili

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BiliDashTrackSelectorTest {
    @Test
    fun prefersExact1080pH264OverMoreEfficientCodecs() {
        val tracks = listOf(
            video(id = 80, codec = 12, bandwidth = 700_000),
            video(id = 80, codec = 7, bandwidth = 1_200_000),
            video(id = 64, codec = 7, bandwidth = 900_000)
        )

        val selected = BiliDashTrackSelector.selectVideoTrack(tracks, 80)

        assertNotNull(selected)
        assertEquals(80, selected!!.optInt("id"))
        assertEquals(7, selected.optInt("codecid"))
    }

    @Test
    fun prefersExactQualityEvenWhenH264IsUnavailable() {
        val tracks = listOf(
            video(id = 64, codec = 7, bandwidth = 900_000),
            video(id = 80, codec = 12, bandwidth = 1_300_000)
        )

        val selected = BiliDashTrackSelector.selectVideoTrack(tracks, 80)

        assertNotNull(selected)
        assertEquals(80, selected!!.optInt("id"))
        assertEquals(12, selected.optInt("codecid"))
    }

    @Test
    fun fallsBackToHighestAvailableQualityNotAboveRequested() {
        val tracks = listOf(
            video(id = 32, codec = 7, bandwidth = 400_000),
            video(id = 64, codec = 12, bandwidth = 800_000),
            video(id = 112, codec = 7, bandwidth = 2_000_000)
        )

        val selected = BiliDashTrackSelector.selectVideoTrack(tracks, 80)

        assertNotNull(selected)
        assertEquals(64, selected!!.optInt("id"))
    }

    @Test
    fun doesNotSelectQualityAboveRequested() {
        val selected = BiliDashTrackSelector.selectVideoTrack(
            listOf(video(id = 112, codec = 7, bandwidth = 2_000_000)),
            80
        )

        assertNull(selected)
    }

    @Test
    fun selectsHighestBandwidthAudio() {
        val selected = BiliDashTrackSelector.selectAudioTrack(
            listOf(audio(64_000), audio(192_000), audio(128_000))
        )

        assertNotNull(selected)
        assertEquals(192_000L, selected!!.optLong("bandwidth"))
    }

    private fun video(id: Int, codec: Int, bandwidth: Long) = JSONObject()
        .put("id", id)
        .put("codecid", codec)
        .put("bandwidth", bandwidth)

    private fun audio(bandwidth: Long) = JSONObject()
        .put("id", 30280)
        .put("bandwidth", bandwidth)
}

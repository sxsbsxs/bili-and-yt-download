package com.sxsbsxs.biliandyt.engine.bilibili

import org.json.JSONObject

/** Pure track selection policy for Bilibili DASH video/audio arrays. */
internal object BiliDashTrackSelector {
    const val H264_CODEC_ID = 7

    fun selectVideoTrack(
        tracks: List<JSONObject>,
        requestedQuality: Int
    ): JSONObject? {
        require(requestedQuality > 0)
        val exactH264 = tracks.firstOrNull {
            it.optInt("id") == requestedQuality && it.optInt("codecid") == H264_CODEC_ID
        }
        val exactQuality = tracks.firstOrNull { it.optInt("id") == requestedQuality }
        return exactH264
            ?: exactQuality
            ?: tracks
                .filter { it.optInt("id") in 1..requestedQuality }
                .maxByOrNull { it.optInt("id") }
    }

    fun selectAudioTrack(tracks: List<JSONObject>): JSONObject? =
        tracks.maxByOrNull { it.optLong("bandwidth") }
}

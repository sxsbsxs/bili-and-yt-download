package com.sxsbsxs.biliandyt.engine.bilibili

import org.json.JSONObject

/** Pure track selection policy for Bilibili DASH video/audio arrays. */
internal object BiliDashTrackSelector {
    const val H264_CODEC_ID = 7

    fun selectVideoTrack(
        tracks: List<JSONObject>,
        requestedQuality: Int,
        preferredCodecId: Int = H264_CODEC_ID
    ): JSONObject? {
        require(requestedQuality > 0)
        val usableTracks = tracks.filter(::hasUsableMediaUrl)
        val exactH264 = usableTracks.firstOrNull {
            it.optInt("id") == requestedQuality && it.optInt("codecid") == preferredCodecId
        }
        val exactQuality = usableTracks.firstOrNull { it.optInt("id") == requestedQuality }
        return exactH264
            ?: exactQuality
            ?: usableTracks
                .filter { it.optInt("id") in 1..requestedQuality }
                .maxByOrNull { it.optInt("id") }
    }

    fun selectAudioTrack(tracks: List<JSONObject>): JSONObject? =
        tracks.asSequence()
            .filter(::hasUsableMediaUrl)
            .maxByOrNull { it.optLong("bandwidth") }

    private fun hasUsableMediaUrl(track: JSONObject): Boolean {
        val primary = track.optString("base_url")
            .ifBlank { track.optString("baseUrl") }
            .ifBlank { track.optString("url") }
        if (isHttpUrl(primary)) return true
        val backups = track.optJSONArray("backup_url") ?: track.optJSONArray("backupUrl")
        return (0 until (backups?.length() ?: 0)).any { index ->
            isHttpUrl(backups?.optString(index).orEmpty())
        }
    }

    private fun isHttpUrl(value: String): Boolean =
        value.startsWith("https://", ignoreCase = true) ||
            value.startsWith("http://", ignoreCase = true)
}

package com.sxsbsxs.biliandyt.engine.ytdlp.potoken

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject

/** Small JSON/base64 adapters for the bundled YouTube BotGuard WebView script. */
object JavascriptUtil {
    fun parseChallengeData(rawChallengeData: String): String {
        val scrambled = JSONArray(rawChallengeData)
        val challenge = if (scrambled.length() > 1 && scrambled.opt(1) is String) {
            JSONArray(descramble(scrambled.getString(1)))
        } else {
            scrambled.getJSONArray(0)
        }

        val safeScript = firstString(challenge.optJSONArray(1))
        val trustedUrl = firstString(challenge.optJSONArray(2))
        return JSONObject()
            .put("messageId", challenge.getString(0))
            .put(
                "interpreterJavascript",
                JSONObject()
                    .put("privateDoNotAccessOrElseSafeScriptWrappedValue", safeScript ?: JSONObject.NULL)
                    .put("privateDoNotAccessOrElseTrustedResourceUrlWrappedValue", trustedUrl ?: JSONObject.NULL)
            )
            .put("interpreterHash", challenge.getString(3))
            .put("program", challenge.getString(4))
            .put("globalName", challenge.getString(5))
            .put("clientExperimentsStateBlob", challenge.getString(7))
            .toString()
    }

    fun parseIntegrityTokenData(rawIntegrityTokenData: String): Pair<String, Long> {
        val data = JSONArray(rawIntegrityTokenData)
        return bytesToJavascriptArray(decodeYoutubeBase64(data.getString(0))) to data.getLong(1)
    }

    fun stringToU8(identifier: String): String =
        bytesToJavascriptArray(identifier.toByteArray(Charsets.UTF_8))

    fun u8ToBase64(poToken: String): String {
        val bytes = poToken.split(',').map { it.trim().toInt().toByte() }.toByteArray()
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP)
    }

    private fun firstString(values: JSONArray?): String? {
        if (values == null) return null
        for (index in 0 until values.length()) {
            val value = values.opt(index)
            if (value is String) return value
        }
        return null
    }

    private fun descramble(value: String): String =
        decodeYoutubeBase64(value).map { (it.toInt() + 97).toByte() }.toByteArray()
            .toString(Charsets.UTF_8)

    private fun decodeYoutubeBase64(value: String): ByteArray {
        val normalized = value.replace('-', '+').replace('_', '/').replace('.', '=')
        return Base64.decode(normalized, Base64.DEFAULT)
    }

    private fun bytesToJavascriptArray(bytes: ByteArray): String =
        "new Uint8Array([" + bytes.joinToString(",") { (it.toInt() and 0xff).toString() } + "])"
}

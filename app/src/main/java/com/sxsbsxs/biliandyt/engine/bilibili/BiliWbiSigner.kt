package com.sxsbsxs.biliandyt.engine.bilibili

import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

data class BiliWbiSignature(
    val parameters: Map<String, String>,
    val canonicalQuery: String,
    val wts: Long,
    val wRid: String
)

/** Pure Kotlin implementation of Bilibili's WBI query signing algorithm. */
object BiliWbiSigner {
    private val MIXIN_KEY_ENC_TAB = intArrayOf(
        46, 47, 18, 2, 53, 8, 23, 32, 27, 43, 5, 49, 33, 9, 42, 19,
        29, 28, 14, 39, 12, 38, 41, 13, 37, 48, 7, 16, 24, 55, 40, 61,
        26, 17, 0, 1, 60, 51, 30, 4, 22, 25, 54, 21, 56, 59, 6, 63,
        57, 62, 11, 36, 20, 34, 44, 52, 58, 35, 50, 3, 10, 15, 31, 45
    )
    private const val FILTERED_VALUE_CHARS = "!'()*"

    fun createMixinKey(imgKey: String, subKey: String): String {
        require(imgKey.isNotBlank() && subKey.isNotBlank()) {
            "WBI img_key 或 sub_key 为空"
        }
        val source = imgKey + subKey
        require(source.length >= MIXIN_KEY_ENC_TAB.maxOrNull()!! + 1) {
            "WBI img_key/sub_key 长度不足"
        }
        return buildString(32) {
            MIXIN_KEY_ENC_TAB.take(32).forEach { index -> append(source[index]) }
        }
    }

    fun sign(
        parameters: Map<String, String>,
        mixinKey: String,
        timestampSeconds: Long
    ): BiliWbiSignature {
        require(mixinKey.length == 32) { "WBI mixin_key 必须为32位" }
        require(timestampSeconds > 0L) { "WBI 时间戳无效" }
        require(parameters.keys.none { it == "wts" || it == "w_rid" }) {
            "调用方不能覆盖WBI签名字段"
        }

        val values = (parameters + ("wts" to timestampSeconds.toString()))
            .mapValues { (_, value) -> value.filterNot { it in FILTERED_VALUE_CHARS } }
        val canonicalQuery = values.toSortedMap().entries.joinToString("&") { (key, value) ->
            "${encode(key)}=${encode(value)}"
        }
        val digest = MessageDigest.getInstance("MD5")
            .digest((canonicalQuery + mixinKey).toByteArray(StandardCharsets.UTF_8))
        val wRid = digest.joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
        val signed = LinkedHashMap<String, String>(values.size + 1)
        values.toSortedMap().forEach { (key, value) -> signed[key] = value }
        signed["w_rid"] = wRid
        return BiliWbiSignature(signed, canonicalQuery, timestampSeconds, wRid)
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("%7E", "~")
}

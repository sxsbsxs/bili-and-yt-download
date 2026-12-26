package com.sxsbsxs.biliandyt.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.util.LinkedHashMap
import java.util.UUID
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class YoutubeCookieProfileSummary(
    val id: String,
    val name: String,
    val sourceUrl: String,
    val enabled: Boolean,
    val updatedAt: Long,
    val cookieCount: Int
)

/**
 * YTDLnis-style multiple cookie profiles with encrypted-at-rest storage.
 * Profile metadata is stored in SharedPreferences; cookie contents are AES-GCM
 * encrypted with an Android Keystore key and the profile ID as authenticated data.
 */
class YoutubeCookieProfileStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "youtube_cookie_profiles_v1",
        Context.MODE_PRIVATE
    )

    @Synchronized
    fun listProfiles(): List<YoutubeCookieProfileSummary> = readRecords().map { record ->
        YoutubeCookieProfileSummary(
            id = record.getString(KEY_ID).orEmpty(),
            name = record.getString(KEY_NAME).orEmpty(),
            sourceUrl = record.getString(KEY_URL).orEmpty(),
            enabled = record.optBoolean(KEY_ENABLED, true),
            updatedAt = record.optLong(KEY_UPDATED),
            cookieCount = record.optInt(KEY_COUNT)
        )
    }.sortedByDescending { it.updatedAt }

    @Synchronized
    fun hasProfiles(): Boolean = readRecords().isNotEmpty()

    @Synchronized
    fun saveProfile(
        name: String,
        sourceUrl: String,
        cookieText: String,
        enabled: Boolean = true,
        profileId: String? = null
    ): YoutubeCookieProfileSummary {
        val cleanName = name.trim()
        require(cleanName.isNotBlank() && cleanName.length <= 60) {
            "Cookie 配置名称不能为空，且不能超过 60 个字符。"
        }
        val uri = URI(if (sourceUrl.contains("://")) sourceUrl.trim() else "https://$sourceUrl".trim())
        require((uri.scheme.equals("https", true) || uri.scheme.equals("http", true)) &&
            !uri.host.isNullOrBlank() && uri.userInfo == null) {
            "Cookie 配置来源地址无效。"
        }
        val cookies = NetscapeCookieCodec.parse(cookieText)
        require(cookies.isNotEmpty()) { "Cookie 文件没有可用的 Netscape Cookie 记录。" }
        require(cookies.size <= 20_000) { "Cookie 数量过多（最多 20,000 条）。" }
        val id = profileId ?: UUID.randomUUID().toString()
        require(id.matches(Regex("[0-9a-fA-F-]{36}"))) { "Cookie 配置 ID 无效。" }

        val records = readRecords()
        val record = JSONObject()
            .put(KEY_ID, id)
            .put(KEY_NAME, cleanName)
            .put(KEY_URL, uri.toString())
            .put(KEY_ENABLED, enabled)
            .put(KEY_UPDATED, System.currentTimeMillis())
            .put(KEY_COUNT, cookies.size)
            .put(KEY_ENCRYPTED, encrypt(id, NetscapeCookieCodec.serialize(cookies)))

        val updated = JSONArray()
        var replaced = false
        records.forEach { existing ->
            if (existing.optString(KEY_ID) == id) {
                updated.put(record)
                replaced = true
            } else {
                updated.put(existing)
            }
        }
        if (!replaced) updated.put(record)
        check(prefs.edit().putString(KEY_PROFILES, updated.toString()).commit()) {
            "Cookie 配置保存失败。"
        }
        return listProfiles().first { it.id == id }
    }

    @Synchronized
    fun setEnabled(profileId: String, enabled: Boolean) {
        val records = readRecords()
        val record = records.firstOrNull { it.optString(KEY_ID) == profileId }
            ?: throw IllegalArgumentException("Cookie 配置不存在。")
        record.put(KEY_ENABLED, enabled)
        record.put(KEY_UPDATED, System.currentTimeMillis())
        writeRecords(records)
    }

    @Synchronized
    fun deleteProfile(profileId: String) {
        writeRecords(readRecords().filterNot { it.optString(KEY_ID) == profileId })
    }

    @Synchronized
    fun deleteAll() {
        check(prefs.edit().remove(KEY_PROFILES).commit()) { "无法清除 Cookie 配置。" }
    }

    /** null = no profiles; empty = profiles exist but all are disabled. */
    @Synchronized
    fun readEnabledCookieText(): String? {
        val records = readRecords()
        if (records.isEmpty()) return null
        val now = System.currentTimeMillis() / 1000L
        val merged = LinkedHashMap<Triple<String, String, String>, NetscapeCookie>()
        records.filter { it.optBoolean(KEY_ENABLED, true) }.forEach { record ->
            val id = record.getString(KEY_ID)
            val encrypted = record.getString(KEY_ENCRYPTED)
            val decrypted = runCatching { decrypt(id, encrypted) }.getOrNull() ?: return@forEach
            NetscapeCookieCodec.parse(decrypted).forEach { cookie ->
                if (cookie.expiresEpochSeconds == 0L || cookie.expiresEpochSeconds > now) {
                    val key = Triple(cookie.domain, cookie.path, cookie.name)
                    merged[key] = cookie
                }
            }
        }
        return if (merged.isEmpty()) "" else NetscapeCookieCodec.serialize(merged.values.toList())
    }

    /** Enabled profile cookies whose domains match [targetUrl]; null when none match. */
    @Synchronized
    fun readEnabledCookieTextForUrl(targetUrl: String): String? {
        val now = System.currentTimeMillis() / 1000L
        val merged = LinkedHashMap<Triple<String, String, String>, NetscapeCookie>()
        readRecords().filter { it.optBoolean(KEY_ENABLED, true) }.forEach { record ->
            val id = record.getString(KEY_ID)
            val decrypted = runCatching { decrypt(id, record.getString(KEY_ENCRYPTED)) }.getOrNull()
                ?: return@forEach
            CookieDomainMatcher.cookiesForUrl(
                NetscapeCookieCodec.parse(decrypted),
                targetUrl,
                now
            ).forEach { cookie ->
                merged[Triple(cookie.domain, cookie.path, cookie.name)] = cookie
            }
        }
        return merged.values.toList().takeIf { it.isNotEmpty() }
            ?.let { NetscapeCookieCodec.serialize(it) }
    }

    /**
     * Imports the enabled YouTube cookie entries from a YTDLnis JSON backup.
     * Only YouTube/Google domains and authenticated session cookies are kept.
     * The resulting profile is encrypted with this app's own Android Keystore key.
     */
    @Synchronized
    fun importYtdlnisBackupCookies(
        backupJson: String,
        profileName: String = "YTDLnis 迁移"
    ): YoutubeCookieProfileSummary {
        require(backupJson.length <= 20_000_000) { "备份文件过大，无法读取 Cookie。" }
        val root = JSONObject(backupJson)
        val entries = root.optJSONArray("cookies")
            ?: throw IllegalArgumentException("备份文件中没有 YTDLnis Cookie 数据。")
        val merged = LinkedHashMap<Triple<String, String, String>, NetscapeCookie>()
        val now = System.currentTimeMillis() / 1000L
        val allowedDomains = listOf("youtube.com", "google.com", "googlevideo.com")
        for (index in 0 until entries.length()) {
            val item = entries.optJSONObject(index) ?: continue
            if (!item.optBoolean("enabled", true)) continue
            val content = item.optString("content").takeIf { it.isNotBlank() } ?: continue
            NetscapeCookieCodec.parse(content).forEach { cookie ->
                val domain = cookie.domain.trimStart('.').lowercase()
                if (allowedDomains.any { domain == it || domain.endsWith(".$it") } &&
                    (cookie.expiresEpochSeconds == 0L || cookie.expiresEpochSeconds > now)
                ) {
                    merged[Triple(cookie.domain, cookie.path, cookie.name)] = cookie
                }
            }
        }
        val cookies = merged.values.toList()
        val authNames = setOf(
            "SAPISID", "APISID", "SID", "HSID", "SSID", "LSID", "OSID",
            "__Secure-1PSID", "__Secure-3PSID", "__Secure-1PSIDTS",
            "__Secure-3PSIDTS", "LOGIN_INFO"
        )
        require(cookies.any { it.name in authNames && it.value.isNotBlank() }) {
            "备份中没有有效的 YouTube 登录 Cookie。请确认备份包含已启用的 YouTube Cookie 配置。"
        }
        return saveProfile(
            name = profileName,
            sourceUrl = "https://www.youtube.com/",
            cookieText = NetscapeCookieCodec.serialize(cookies),
            enabled = true
        )
    }

    @Synchronized
    fun exportProfile(profileId: String): String {
        val record = readRecords().firstOrNull { it.optString(KEY_ID) == profileId }
            ?: throw IllegalArgumentException("Cookie 配置不存在。")
        return decrypt(record.getString(KEY_ID), record.getString(KEY_ENCRYPTED))
    }

    private fun readRecords(): MutableList<JSONObject> {
        val raw = prefs.getString(KEY_PROFILES, "[]").orEmpty()
        val array = runCatching { JSONArray(raw) }.getOrElse {
            throw IllegalStateException("Cookie 配置索引已损坏，不能安全读取。", it)
        }
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val id = item.optString(KEY_ID)
                if (id.matches(Regex("[0-9a-fA-F-]{36}")) &&
                    item.optString(KEY_ENCRYPTED).isNotBlank()
                ) add(item)
            }
        }.toMutableList()
    }

    private fun writeRecords(records: List<JSONObject>) {
        val array = JSONArray()
        records.forEach { array.put(it) }
        check(prefs.edit().putString(KEY_PROFILES, array.toString()).commit()) {
            "Cookie 配置索引写入失败。"
        }
    }

    private fun encrypt(profileId: String, plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        cipher.updateAAD(profileId.toByteArray(Charsets.UTF_8))
        val payload = cipher.iv + cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(payload, Base64.NO_WRAP)
    }

    private fun decrypt(profileId: String, encrypted: String): String {
        val payload = Base64.decode(encrypted, Base64.NO_WRAP)
        require(payload.size > IV_SIZE) { "加密 Cookie 配置内容无效。" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            key(),
            GCMParameterSpec(128, payload.copyOfRange(0, IV_SIZE))
        )
        cipher.updateAAD(profileId.toByteArray(Charsets.UTF_8))
        return cipher.doFinal(payload.copyOfRange(IV_SIZE, payload.size))
            .toString(Charsets.UTF_8)
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "youtube_cookie_profiles_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
        const val KEY_PROFILES = "profiles"
        const val KEY_ID = "id"
        const val KEY_NAME = "name"
        const val KEY_URL = "url"
        const val KEY_ENABLED = "enabled"
        const val KEY_UPDATED = "updated"
        const val KEY_COUNT = "count"
        const val KEY_ENCRYPTED = "encrypted"
    }
}

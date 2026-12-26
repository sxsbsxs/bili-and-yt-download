package com.sxsbsxs.biliandyt.security
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
enum class CookieAccount(val alias:String) { BILIBILI("bili_cookie_v1"), YOUTUBE("youtube_cookie_v1") }
/** Cookie values are encrypted with per-account Android Keystore AES-GCM keys. */
class CookieVault(context:Context) {
 private val prefs=context.applicationContext.getSharedPreferences("secure_sessions_v1",Context.MODE_PRIVATE)
 @Synchronized fun save(account:CookieAccount,cookie:String) {
  require(cookie.isNotBlank())
  val cipher=Cipher.getInstance(TRANSFORMATION)
  cipher.init(Cipher.ENCRYPT_MODE,key(account))
  val payload=cipher.iv+cipher.doFinal(cookie.toByteArray(Charsets.UTF_8))
  check(prefs.edit().putString(account.name,Base64.encodeToString(payload,Base64.NO_WRAP)).commit())
 }
 @Synchronized fun read(account:CookieAccount):String? {
  val value=prefs.getString(account.name,null)?:return null
  return runCatching {
   val payload=Base64.decode(value,Base64.NO_WRAP)
   require(payload.size>IV_SIZE) { "Encrypted session is malformed" }
   val cipher=Cipher.getInstance(TRANSFORMATION)
   cipher.init(Cipher.DECRYPT_MODE,key(account),GCMParameterSpec(128,payload.copyOfRange(0,IV_SIZE)))
   cipher.doFinal(payload.copyOfRange(IV_SIZE,payload.size)).toString(Charsets.UTF_8)
  }.getOrNull()
 }
 @Synchronized fun clear(account:CookieAccount) {
  check(prefs.edit().remove(account.name).commit()) { "Unable to clear stored session" }
  runCatching {
   val store=KeyStore.getInstance(KEYSTORE).apply { load(null) }
   if(store.containsAlias(account.alias)) store.deleteEntry(account.alias)
  }
 }
 @Synchronized fun clearAll() {
  CookieAccount.values().forEach(::clear)
 }
 private fun key(account:CookieAccount):SecretKey {
  val store=KeyStore.getInstance(KEYSTORE).apply { load(null) }
  (store.getKey(account.alias,null) as? SecretKey)?.let { return it }
  val generator=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,KEYSTORE)
  generator.init(KeyGenParameterSpec.Builder(account.alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
   .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
   .setRandomizedEncryptionRequired(true).build())
  return generator.generateKey()
 }
 private companion object { const val KEYSTORE="AndroidKeyStore"; const val TRANSFORMATION="AES/GCM/NoPadding"; const val IV_SIZE=12 }
}

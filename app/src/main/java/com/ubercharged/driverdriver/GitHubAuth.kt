package com.ubercharged.driverdriver

import android.content.Context
import androidx.core.content.edit
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.*

class GitHubAuthStore(context: Context) {
    private val prefs = context.getSharedPreferences("driver_driver_auth", Context.MODE_PRIVATE)

    val userName: String?
        get() = synchronized(sessionLock) { prefs.getString(KEY_USER, null) }

    private data class Encrypted(val data: String, val iv: String)

    private fun encrypt(token: String): Encrypted {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        return Encrypted(Base64.encodeToString(cipher.doFinal(token.toByteArray()), Base64.NO_WRAP),
            Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
    }

    fun finish(token: String, user: String) = synchronized(sessionLock) {
        val encrypted = encrypt(token)
        prefs.commitStrings(R.string.login_save_failed, KEY_TOKEN to encrypted.data, KEY_IV to encrypted.iv,
            KEY_USER to user, "pending" to null, "pendingIv" to null)
    }

    // Workers can finish old requests after the user signs in again. Never clear an unrelated session.
    internal fun expireIfCurrent(rejected: String): Boolean = synchronized(sessionLock) {
        if (token() != rejected) return@synchronized false
        prefs.edit { remove(KEY_TOKEN); remove(KEY_IV); remove(KEY_USER) }
        true
    }

    fun rememberPending(pending: PendingLogin?) = synchronized(sessionLock) {
        val encrypted = pending?.let { encrypt(it.encode()) }
        prefs.edit {
            putString("pending", encrypted?.data)
            putString("pendingIv", encrypted?.iv)
        }
    }

    fun hasPending() = synchronized(sessionLock) { prefs.contains("pending") }
    fun pending(): PendingLogin? = synchronized(sessionLock) { decrypt("pending", "pendingIv") }?.let {
        runCatching { PendingLogin.decode(it) }.getOrNull()
    }

    fun token() = synchronized(sessionLock) { decrypt(KEY_TOKEN, KEY_IV) }
    private fun decrypt(name:String, ivName:String): String? = try {
        val encrypted = prefs.getString(name, null) ?: return null
        val iv = prefs.getString(ivName, null) ?: return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
        String(cipher.doFinal(Base64.decode(encrypted, Base64.NO_WRAP)))
    } catch (_: Exception) { null }

    fun clear() = synchronized(sessionLock) {
        prefs.edit { clear() }
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }

    companion object {
        private val sessionLock = Any()
        private const val KEY_ALIAS = "driver_driver_github"
        private const val KEY_TOKEN = "token"
        private const val KEY_IV = "iv"
        private const val KEY_USER = "user"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}

class GitHubDeviceAuth(private val clientId: String) {
    fun begin(): GitHubDeviceCode {
        if (clientId.isBlank()) fail(msg(R.string.missing_client))
        val json = post("https://github.com/login/device/code", mapOf("client_id" to clientId))
        return GitHubDeviceCode(
            deviceCode = json.getString("device_code"),
            userCode = json.getString("user_code"),
            verificationUri = json.getString("verification_uri"),
            expiresIn = json.getInt("expires_in"),
            interval = json.getInt("interval"),
        )
    }

    fun poll(code: GitHubDeviceCode): JSONObject = post(
        "https://github.com/login/oauth/access_token",
        mapOf("client_id" to clientId, "device_code" to code.deviceCode,
            "grant_type" to "urn:ietf:params:oauth:grant-type:device_code")
    )

    fun loadUser(token: String): String {
        val connection = URL("https://api.github.com/user").openConnection() as HttpURLConnection
        return try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout=15000
            connection.readTimeout=30000
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "DriverDriver-Android/0.9")
            if (connection.responseCode !in 200..299) fail(msg(R.string.session_rejected))
            JSONObject(connection.inputStream.readApiText(64 * 1024)).getString("login")
        } finally { connection.disconnect() }
    }

    private fun post(url: String, fields: Map<String, String>): JSONObject {
        val body = fields.entries.joinToString("&") { (key, value) ->
            "${URLEncoder.encode(key, "UTF-8") }=${URLEncoder.encode(value, "UTF-8") }"
        }.toByteArray()
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            connection.outputStream.use { it.write(body) }
            if(connection.responseCode in 500..599) throw java.io.IOException("GitHub temporarily unavailable")
            if (connection.responseCode !in 200..299) fail(msg(R.string.login_http, connection.responseCode))
            JSONObject(connection.inputStream.readApiText(64 * 1024))
        } finally { connection.disconnect() }
    }
}

package com.ubercharged.driverdriver

import android.content.Context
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
import kotlinx.coroutines.delay

class GitHubAuthStore(context: Context) {
    private val prefs = context.getSharedPreferences("driver_driver_auth", Context.MODE_PRIVATE)

    var userName: String?
        get() = prefs.getString(KEY_USER, null)
        set(value) { prefs.edit().putString(KEY_USER, value).apply() }

    fun saveToken(token: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        prefs.edit()
            .putString(KEY_TOKEN, Base64.encodeToString(cipher.doFinal(token.toByteArray()), Base64.NO_WRAP))
            .putString(KEY_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .apply()
    }

    fun token(): String? = try {
        val encrypted = prefs.getString(KEY_TOKEN, null) ?: return null
        val iv = prefs.getString(KEY_IV, null) ?: return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
        String(cipher.doFinal(Base64.decode(encrypted, Base64.NO_WRAP)))
    } catch (_: Exception) { null }

    fun clear() {
        prefs.edit().clear().apply()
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
        private const val KEY_ALIAS = "driver_driver_github"
        private const val KEY_TOKEN = "token"
        private const val KEY_IV = "iv"
        private const val KEY_USER = "user"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}

class GitHubDeviceAuth(private val clientId: String) {
    fun begin(): GitHubDeviceCode {
        check(clientId.isNotBlank()) { "GitHub sign-in needs the app's OAuth client ID." }
        val json = post("https://github.com/login/device/code", mapOf("client_id" to clientId))
        return GitHubDeviceCode(
            deviceCode = json.getString("device_code"),
            userCode = json.getString("user_code"),
            verificationUri = json.getString("verification_uri"),
            expiresIn = json.getInt("expires_in"),
            interval = json.getInt("interval"),
        )
    }

    suspend fun awaitToken(code: GitHubDeviceCode): String {
        val deadline = System.currentTimeMillis() + code.expiresIn * 1000L
        var interval = code.interval.coerceAtLeast(5)
        while (System.currentTimeMillis() < deadline) {
            delay(interval * 1000L)
            val json = post(
                "https://github.com/login/oauth/access_token",
                mapOf(
                    "client_id" to clientId,
                    "device_code" to code.deviceCode,
                    "grant_type" to "urn:ietf:params:oauth:grant-type:device_code",
                ),
            )
            json.optString("access_token").takeIf { it.isNotBlank() }?.let { return it }
            when (json.optString("error")) {
                "authorization_pending" -> Unit
                "slow_down" -> interval += 5
                "expired_token" -> error("The GitHub sign-in code expired.")
                "access_denied" -> error("GitHub sign-in was cancelled.")
                else -> error(json.optString("error_description").ifBlank { "GitHub sign-in failed." })
            }
        }
        error("The GitHub sign-in code expired.")
    }

    fun loadUser(token: String): String {
        val connection = URL("https://api.github.com/user").openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout=15000
            connection.readTimeout=30000
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "DriverDriver-Android/0.9")
            check(connection.responseCode in 200..299) { "GitHub did not accept the new session." }
            JSONObject(connection.inputStream.bufferedReader().use { it.readText() }).getString("login")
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
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            connection.outputStream.use { it.write(body) }
            check(connection.responseCode in 200..299) { "GitHub sign-in returned HTTP ${connection.responseCode}." }
            JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally { connection.disconnect() }
    }
}

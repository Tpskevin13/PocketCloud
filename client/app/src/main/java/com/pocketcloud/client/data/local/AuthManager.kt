package com.pocketcloud.client.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import org.json.JSONArray
import org.json.JSONObject

data class SavedServer(
    val id: String,
    val name: String,
    val ip: String,
    val port: String,
    val password: String
)

class AuthManager(context: Context) {
    private val masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)

    private val encryptedPrefs: SharedPreferences = try {
        EncryptedSharedPreferences.create(
            "secure_prefs", masterKeyAlias, context,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (e: Exception) {
        context.deleteSharedPreferences("secure_prefs")
        EncryptedSharedPreferences.create(
            "secure_prefs", masterKeyAlias, context,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private val normalPrefs: SharedPreferences = context.getSharedPreferences(
        "pocketcloud_prefs", Context.MODE_PRIVATE
    )

    var token: String?
        get() = encryptedPrefs.getString("jwt_token", null)
        set(value) = encryptedPrefs.edit().putString("jwt_token", value).apply()

    var serverUrl: String?
        get() = normalPrefs.getString("server_url", null)
        set(value) = normalPrefs.edit().putString("server_url", value).apply()

    var themeMode: String
        get() = normalPrefs.getString("theme_mode", "system") ?: "system"
        set(value) = normalPrefs.edit().putString("theme_mode", value).apply()

    var savedPassword: String?
        get() = encryptedPrefs.getString("saved_password", null)
        set(value) {
            if (value != null) encryptedPrefs.edit().putString("saved_password", value).apply()
            else encryptedPrefs.edit().remove("saved_password").apply()
        }

    // Whether to keep the session alive when the user closes the app.
    // Default: true (session persists across launches).
    var keepSession: Boolean
        get() = normalPrefs.getBoolean("keep_session", true)
        set(value) = normalPrefs.edit().putBoolean("keep_session", value).apply()

    // True only when both token and serverUrl are present — used by NavHost
    // to decide whether to skip the Login screen.
    val isLoggedIn: Boolean
        get() = token != null && serverUrl != null

    // ── Saved servers ─────────────────────────────────────────────────────
    fun getSavedServers(): List<SavedServer> {
        val json = encryptedPrefs.getString("saved_servers", "[]") ?: "[]"
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                SavedServer(
                    id       = obj.getString("id"),
                    name     = obj.getString("name"),
                    ip       = obj.getString("ip"),
                    port     = obj.getString("port"),
                    password = obj.getString("password")
                )
            }
        } catch (e: Exception) { emptyList() }
    }

    fun saveServer(server: SavedServer) {
        val list = getSavedServers().filter { it.id != server.id }.toMutableList()
        list.add(0, server)
        persistServers(list.take(10))
    }

    fun removeServer(id: String) {
        persistServers(getSavedServers().filter { it.id != id })
    }

    private fun persistServers(list: List<SavedServer>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("ip", s.ip)
                put("port", s.port)
                put("password", s.password)
            })
        }
        encryptedPrefs.edit().putString("saved_servers", arr.toString()).apply()
    }

    // Full logout — clears token, url, password. Called from Logout button.
    fun clear() {
        encryptedPrefs.edit()
            .remove("jwt_token")
            .remove("saved_password")
            .apply()
        normalPrefs.edit()
            .remove("server_url")
            .apply()
    }

    // Called on app launch when keepSession = false.
    // Clears the active session but preserves saved servers list.
    fun clearToken() {
        encryptedPrefs.edit()
            .remove("jwt_token")
            .remove("saved_password")
            .apply()
        normalPrefs.edit()
            .remove("server_url")
            .apply()
    }
}

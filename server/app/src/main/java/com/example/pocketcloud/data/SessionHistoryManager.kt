package com.example.pocketcloud.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

data class SessionRecord(
    val deviceIp: String,
    val deviceName: String,
    val connectedAt: Long,
    val disconnectedAt: Long? = null
)

class SessionHistoryManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("pocketcloud_sessions", Context.MODE_PRIVATE)

    fun getSessions(): List<SessionRecord> {
        val json = prefs.getString("sessions", "[]") ?: "[]"
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                SessionRecord(
                    deviceIp = obj.getString("ip"),
                    deviceName = obj.getString("name"),
                    connectedAt = obj.getLong("connectedAt"),
                    disconnectedAt = if (obj.has("disconnectedAt"))
                        obj.getLong("disconnectedAt") else null
                )
            }
        } catch (e: Exception) { emptyList() }
    }

    fun recordConnection(ip: String, name: String) {
        val list = getSessions().toMutableList()
        list.add(0, SessionRecord(ip, name, System.currentTimeMillis()))
        persist(list.take(100)) // keep last 100
    }

    fun recordDisconnection(ip: String) {
        val list = getSessions().toMutableList()
        val idx = list.indexOfFirst { it.deviceIp == ip && it.disconnectedAt == null }
        if (idx >= 0) {
            list[idx] = list[idx].copy(disconnectedAt = System.currentTimeMillis())
        }
        persist(list)
    }

    fun clearHistory() = prefs.edit().remove("sessions").apply()

    fun exportToCsv(): String {
        val sb = StringBuilder("Device Name,IP,Connected At,Disconnected At\n")
        getSessions().forEach { s ->
            val fmt = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault())
            val disc = if (s.disconnectedAt != null) fmt.format(java.util.Date(s.disconnectedAt)) else "Active"
            sb.append("${s.deviceName},${s.deviceIp},${fmt.format(java.util.Date(s.connectedAt))},$disc\n")
        }
        return sb.toString()
    }

    private fun persist(list: List<SessionRecord>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(JSONObject().apply {
                put("ip", s.deviceIp)
                put("name", s.deviceName)
                put("connectedAt", s.connectedAt)
                s.disconnectedAt?.let { put("disconnectedAt", it) }
            })
        }
        prefs.edit().putString("sessions", arr.toString()).apply()
    }
}

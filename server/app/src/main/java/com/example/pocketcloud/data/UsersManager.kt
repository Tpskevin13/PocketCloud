package com.example.pocketcloud.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class UserPermission { FULL_ACCESS, READ_ONLY }

data class ServerUser(
    val id: String,
    val name: String,
    val passwordHash: String,
    val permission: UserPermission
)

class UsersManager(context: Context) {
    private val prefs = context.getSharedPreferences("pocketcloud_users", Context.MODE_PRIVATE)

    fun getUsers(): List<ServerUser> {
        val json = prefs.getString("users", "[]") ?: "[]"
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                ServerUser(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    passwordHash = obj.getString("passwordHash"),
                    permission = UserPermission.valueOf(
                        obj.optString("permission", UserPermission.FULL_ACCESS.name)
                    )
                )
            }
        } catch (e: Exception) { emptyList() }
    }

    fun addUser(name: String, passwordHash: String, permission: UserPermission): ServerUser {
        val user = ServerUser(
            id = UUID.randomUUID().toString(),
            name = name,
            passwordHash = passwordHash,
            permission = permission
        )
        val list = getUsers().toMutableList()
        list.add(user)
        persist(list)
        return user
    }

    fun removeUser(id: String) {
        persist(getUsers().filter { it.id != id })
    }

    fun findByName(name: String): ServerUser? = getUsers().firstOrNull {
        it.name.equals(name, ignoreCase = true)
    }

    private fun persist(list: List<ServerUser>) {
        val arr = JSONArray()
        list.forEach { u ->
            arr.put(JSONObject().apply {
                put("id", u.id)
                put("name", u.name)
                put("passwordHash", u.passwordHash)
                put("permission", u.permission.name)
            })
        }
        prefs.edit().putString("users", arr.toString()).apply()
    }
}

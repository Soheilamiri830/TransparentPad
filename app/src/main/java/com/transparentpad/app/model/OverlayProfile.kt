package com.transparentpad.app.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class OverlayProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val buttons: List<OverlayButton>,
    val builtIn: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("builtIn", builtIn)
        put("buttons", JSONArray().apply {
            buttons.forEach { put(it.toJson()) }
        })
    }

    companion object {
        fun fromJson(obj: JSONObject): OverlayProfile {
            val arr = obj.optJSONArray("buttons") ?: JSONArray()
            val list = mutableListOf<OverlayButton>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                list.add(OverlayButton.fromJson(item))
            }
            return OverlayProfile(
                id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                name = obj.optString("name", "پروفایل سفارشی"),
                buttons = list,
                builtIn = obj.optBoolean("builtIn", false)
            )
        }
    }
}

package com.transparentpad.app.data

import android.content.Context
import com.transparentpad.app.model.AppSettings
import com.transparentpad.app.model.OverlayProfile
import org.json.JSONArray
import org.json.JSONObject

class StorageManager(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSettings(): AppSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return AppSettings()
        return runCatching { AppSettings.fromJson(JSONObject(raw)) }.getOrDefault(AppSettings())
    }

    fun saveSettings(settings: AppSettings) {
        prefs.edit().putString(KEY_SETTINGS, settings.toJson().toString()).apply()
    }

    fun loadProfiles(): MutableList<OverlayProfile> {
        val raw = prefs.getString(KEY_PROFILES, null)
        if (raw.isNullOrBlank()) {
            val defaults = DefaultProfiles.allBuiltIn().toMutableList()
            saveProfiles(defaults)
            return defaults
        }
        val parsed = runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(OverlayProfile.fromJson(obj))
                }
            }.toMutableList()
        }.getOrDefault(mutableListOf())

        if (parsed.isEmpty()) {
            val defaults = DefaultProfiles.allBuiltIn().toMutableList()
            saveProfiles(defaults)
            return defaults
        }
        return parsed
    }

    fun saveProfiles(profiles: List<OverlayProfile>) {
        val arr = JSONArray().apply { profiles.forEach { put(it.toJson()) } }
        prefs.edit().putString(KEY_PROFILES, arr.toString()).apply()
    }

    fun getActiveProfileId(): String =
        prefs.getString(KEY_ACTIVE_PROFILE_ID, DefaultProfiles.ID_GAMING) ?: DefaultProfiles.ID_GAMING

    fun setActiveProfileId(id: String) {
        prefs.edit().putString(KEY_ACTIVE_PROFILE_ID, id).apply()
    }

    fun getActiveProfile(): OverlayProfile {
        val profiles = loadProfiles()
        val id = getActiveProfileId()
        return profiles.firstOrNull { it.id == id } ?: profiles.first()
    }

    fun saveOrUpdateProfile(profile: OverlayProfile) {
        val list = loadProfiles()
        val idx = list.indexOfFirst { it.id == profile.id }
        if (idx >= 0) {
            list[idx] = profile
        } else {
            list.add(profile)
        }
        saveProfiles(list)
    }

    fun resetProfile(profileId: String): OverlayProfile {
        val fresh = DefaultProfiles.byId(profileId) ?: DefaultProfiles.gamingProfile()
        val list = loadProfiles()
        val idx = list.indexOfFirst { it.id == profileId }
        if (idx >= 0) {
            list[idx] = fresh
            saveProfiles(list)
            return fresh
        }
        return fresh
    }

    fun deleteProfile(profileId: String): Boolean {
        val list = loadProfiles()
        if (list.size <= 1) return false
        val target = list.firstOrNull { it.id == profileId } ?: return false
        if (target.builtIn) return false
        list.removeAll { it.id == profileId }
        saveProfiles(list)
        if (getActiveProfileId() == profileId) {
            setActiveProfileId(list.first().id)
        }
        return true
    }

    fun exportAllJson(): String {
        val root = JSONObject().apply {
            put("version", 1)
            put("settings", loadSettings().toJson())
            put("activeProfileId", getActiveProfileId())
            put("profiles", JSONArray().apply {
                loadProfiles().forEach { put(it.toJson()) }
            })
        }
        return root.toString(2)
    }

    fun importAllJson(json: String): Boolean = runCatching {
        val root = JSONObject(json)
        root.optJSONObject("settings")?.let {
            saveSettings(AppSettings.fromJson(it))
        }
        val arr = root.optJSONArray("profiles")
        if (arr != null && arr.length() > 0) {
            val profiles = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(OverlayProfile.fromJson(obj))
                }
            }
            if (profiles.isNotEmpty()) {
                saveProfiles(profiles)
                val activeId = root.optString("activeProfileId", profiles.first().id)
                setActiveProfileId(
                    if (profiles.any { it.id == activeId }) activeId else profiles.first().id
                )
            }
        }
        true
    }.getOrDefault(false)

    companion object {
        private const val PREFS_NAME = "transparent_pad_prefs"
        private const val KEY_SETTINGS = "settings_json"
        private const val KEY_PROFILES = "profiles_json"
        private const val KEY_ACTIVE_PROFILE_ID = "active_profile_id"
    }
}

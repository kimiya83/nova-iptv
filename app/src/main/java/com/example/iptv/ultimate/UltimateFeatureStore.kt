package com.example.iptv.ultimate

import android.content.Context
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/** Persistent settings and lightweight diagnostics for NOVA Ultimate. */
class UltimateFeatureStore(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences(
        "nova_ultimate_features",
        Context.MODE_PRIVATE
    )

    var lowPowerMode: Boolean
        get() = prefs.getBoolean("low_power", false)
        set(value) {
            prefs.edit().putBoolean("low_power", value).apply()
        }

    var activeProfile: String
        get() = prefs.getString("active_profile", "اصلی") ?: "اصلی"
        set(value) {
            prefs.edit().putString(
                "active_profile",
                value.trim().ifBlank { "اصلی" }
            ).apply()
        }

    fun profiles(): List<String> =
        prefs.getStringSet("profiles", setOf("اصلی"))
            .orEmpty().toList().sorted()

    fun addProfile(name: String): Boolean {
        val clean = name.trim().take(32)
        if (clean.isBlank()) return false

        val next = profiles().toMutableSet().apply {
            add(clean)
        }

        prefs.edit().putStringSet("profiles", next).apply()
        return true
    }

    fun setParentalPin(pin: String): Boolean {
        if (pin.length !in 4..8 || pin.any { !it.isDigit() }) {
            return false
        }

        prefs.edit()
            .putString("parent_pin_hash", sha256(pin))
            .apply()

        return true
    }

    fun hasParentalPin(): Boolean =
        !prefs.getString("parent_pin_hash", null).isNullOrBlank()

    fun verifyParentalPin(pin: String): Boolean {
        val saved = prefs.getString("parent_pin_hash", null)
            ?: return false

        return MessageDigest.isEqual(
            saved.toByteArray(),
            sha256(pin).toByteArray()
        )
    }

    fun recordDiagnostic(event: String) {
        val clean = event.replace('\n', ' ').take(180)

        val entries = (
            prefs.getStringSet("diagnostics", emptySet()).orEmpty() +
                "${System.currentTimeMillis()}|$clean"
            ).toList().sorted().takeLast(80).toSet()

        prefs.edit().putStringSet("diagnostics", entries).apply()
    }

    fun diagnostics(): List<String> =
        prefs.getStringSet("diagnostics", emptySet())
            .orEmpty().toList().sorted()

    fun clearDiagnostics() {
        prefs.edit().remove("diagnostics").apply()
    }

    fun exportBackup(): String {
        val root = JSONObject()
            .put("format", "nova-backup")
            .put("version", 1)

        val playlist = app.getSharedPreferences(
            "iptv_playlist_store",
            Context.MODE_PRIVATE
        )

        root.put(
            "playlist",
            JSONObject()
                .put("source", playlist.getString("playlist_source", ""))
                .put("items", playlist.getString("playlist_items_json", "[]"))
        )

        val names = listOf(
            "nova_user_settings",
            "nova_ultimate_features",
            "iptv_watch_progress",
            "iptv_quality_selection",
            "iptv_favorites"
        )

        val stores = JSONObject()

        names.forEach { name ->
            val values = JSONObject()

            app.getSharedPreferences(name, Context.MODE_PRIVATE)
                .all.forEach { (key, value) ->
                    when (value) {
                        is Boolean -> values.put(key, value)
                        is Int -> values.put(key, value)
                        is Long -> values.put(key, value)
                        is Float -> values.put(key, value.toDouble())
                        is String -> values.put(key, value)
                        is Set<*> -> values.put(
                            key,
                            JSONArray(value.filterIsInstance<String>())
                        )
                    }
                }

            stores.put(name, values)
        }

        root.put("preferences", stores)
        return root.toString(2)
    }

    fun importBackup(json: String): Result<Unit> = runCatching {
        val root = JSONObject(json)

        require(
            root.optString("format") == "nova-backup" &&
                root.optInt("version") == 1
        ) {
            "فایل پشتیبان معتبر نیست"
        }

        val playlist = root.getJSONObject("playlist")
        val itemsRaw = playlist.optString("items", "[]")

        JSONArray(itemsRaw)

        val stores = root.getJSONObject("preferences")
        val edits = mutableListOf<Pair<String, JSONObject>>()

        val iterator = stores.keys()

        while (iterator.hasNext()) {
            val name = iterator.next()

            if (name in setOf(
                    "nova_user_settings",
                    "nova_ultimate_features",
                    "iptv_watch_progress",
                    "iptv_quality_selection",
                    "iptv_favorites"
                )
            ) {
                edits += name to stores.getJSONObject(name)
            }
        }

        app.getSharedPreferences(
            "iptv_playlist_store",
            Context.MODE_PRIVATE
        ).edit()
            .putString("playlist_source", playlist.optString("source", ""))
            .putString("playlist_items_json", itemsRaw)
            .apply()

        edits.forEach { (name, values) ->
            val editor = app.getSharedPreferences(
                name,
                Context.MODE_PRIVATE
            ).edit().clear()

            val keys = values.keys()

            while (keys.hasNext()) {
                val key = keys.next()
                val value = values.get(key)

                when (value) {
                    is Boolean -> editor.putBoolean(key, value)
                    is Int -> editor.putInt(key, value)
                    is Long -> editor.putLong(key, value)
                    is Number -> editor.putFloat(key, value.toFloat())
                    is String -> editor.putString(key, value)
                    is JSONArray -> editor.putStringSet(
                        key,
                        (0 until value.length())
                            .map { value.getString(it) }.toSet()
                    )
                }
            }

            editor.apply()
        }
    }

    private fun sha256(value: String): String =
        Base64.encodeToString(
            MessageDigest.getInstance("SHA-256")
                .digest(value.toByteArray(Charsets.UTF_8)),
            Base64.NO_WRAP
        )
}

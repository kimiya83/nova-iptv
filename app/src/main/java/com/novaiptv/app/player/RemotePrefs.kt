package com.novaiptv.app.player

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** تنظیمات ریموت (کاشی «کنترل تلویزیون»). */
object RemotePrefs {
    val longPressOptions = listOf(600L, 1000L, 1500L)

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("remote_prefs", Context.MODE_PRIVATE)

    /** Emits once on collection and again after every change to these settings. */
    fun changes(context: Context): Flow<Unit> = callbackFlow {
        val store = prefs(context)
        // Kept in a local so it stays strongly referenced while the flow is collected.
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(Unit) }
        store.registerOnSharedPreferenceChangeListener(listener)
        trySend(Unit)
        awaitClose { store.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    fun longPressMs(context: Context): Long = prefs(context).getLong("long_press_ms", 600L)
    fun setLongPressMs(context: Context, value: Long) = prefs(context).edit().putLong("long_press_ms", value).apply()

    fun sideKeyBack(context: Context): Boolean = prefs(context).getBoolean("side_key_back", true)
    fun setSideKeyBack(context: Context, value: Boolean) = prefs(context).edit().putBoolean("side_key_back", value).apply()

    fun reverseZap(context: Context): Boolean = prefs(context).getBoolean("reverse_zap", false)
    fun setReverseZap(context: Context, value: Boolean) = prefs(context).edit().putBoolean("reverse_zap", value).apply()
}

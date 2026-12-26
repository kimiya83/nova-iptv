package com.novaiptv.app.data.remote

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.novaiptv.app.player.RemotePrefs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.remoteControlDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nova_remote_control_preferences"
)

/**
 * مخزن پایدار تنظیمات کنترل تلویزیون بر پایه DataStore.
 * برای سازگاری فوری با بخش‌های موجود (PlayerScreen و longOkPress)،
 * مقادیر مشترک به صورت هم‌زمان با RemotePrefs همگام می‌شوند.
 */
class RemoteControlSettingsRepository(context: Context) {

    private val appContext = context.applicationContext

    val settingsFlow: Flow<RemoteControlSettings> = appContext.remoteControlDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs -> mapPreferences(prefs) }

    private fun mapPreferences(prefs: Preferences): RemoteControlSettings {
        val legacySensitivity = LongPressSensitivity.fromDurationMs(
            RemotePrefs.longPressMs(appContext)
        )
        return RemoteControlSettings(
            okButtonAction = OkButtonAction.fromName(prefs[KEY_OK_ACTION]),
            backButtonAction = BackButtonAction.fromName(prefs[KEY_BACK_ACTION]),
            channelZapBehavior = ChannelZapBehavior.fromName(prefs[KEY_CHANNEL_ZAP]),
            longPressOkAction = LongPressOkAction.fromName(prefs[KEY_LONG_PRESS_OK_ACTION]),
            redButtonAction = prefs[KEY_RED_BUTTON]?.let(ColorButtonAction::fromName)
                ?: ColorButtonAction.FAVORITES,
            greenButtonAction = prefs[KEY_GREEN_BUTTON]?.let(ColorButtonAction::fromName)
                ?: ColorButtonAction.SEARCH,
            yellowButtonAction = prefs[KEY_YELLOW_BUTTON]?.let(ColorButtonAction::fromName)
                ?: ColorButtonAction.CATEGORIES,
            blueButtonAction = prefs[KEY_BLUE_BUTTON]?.let(ColorButtonAction::fromName)
                ?: ColorButtonAction.SETTINGS,
            focusSpeed = FocusSpeed.fromName(prefs[KEY_FOCUS_SPEED]),
            loopChannelList = prefs[KEY_LOOP_CHANNELS] ?: true,
            fastJumpOnHold = prefs[KEY_FAST_JUMP] ?: true,
            sideKeyBack = prefs[KEY_SIDE_KEY_BACK] ?: RemotePrefs.sideKeyBack(appContext),
            reverseZap = prefs[KEY_REVERSE_ZAP] ?: RemotePrefs.reverseZap(appContext),
            vibrateOnPress = prefs[KEY_VIBRATE_ON_PRESS] ?: false,
            clickSound = prefs[KEY_CLICK_SOUND] ?: true,
            showButtonHints = prefs[KEY_SHOW_BUTTON_HINTS] ?: true,
            longPressSensitivity = prefs[KEY_LONG_PRESS_SENSITIVITY]
                ?.let(LongPressSensitivity::fromName)
                ?: legacySensitivity
        )
    }

    suspend fun setOkButtonAction(action: OkButtonAction) =
        appContext.remoteControlDataStore.edit { it[KEY_OK_ACTION] = action.name }

    suspend fun setBackButtonAction(action: BackButtonAction) =
        appContext.remoteControlDataStore.edit { it[KEY_BACK_ACTION] = action.name }

    suspend fun setChannelZapBehavior(behavior: ChannelZapBehavior) =
        appContext.remoteControlDataStore.edit { it[KEY_CHANNEL_ZAP] = behavior.name }

    suspend fun setLongPressOkAction(action: LongPressOkAction) =
        appContext.remoteControlDataStore.edit { it[KEY_LONG_PRESS_OK_ACTION] = action.name }

    suspend fun setRedButtonAction(action: ColorButtonAction) =
        appContext.remoteControlDataStore.edit { it[KEY_RED_BUTTON] = action.name }

    suspend fun setGreenButtonAction(action: ColorButtonAction) =
        appContext.remoteControlDataStore.edit { it[KEY_GREEN_BUTTON] = action.name }

    suspend fun setYellowButtonAction(action: ColorButtonAction) =
        appContext.remoteControlDataStore.edit { it[KEY_YELLOW_BUTTON] = action.name }

    suspend fun setBlueButtonAction(action: ColorButtonAction) =
        appContext.remoteControlDataStore.edit { it[KEY_BLUE_BUTTON] = action.name }

    suspend fun setFocusSpeed(speed: FocusSpeed) =
        appContext.remoteControlDataStore.edit { it[KEY_FOCUS_SPEED] = speed.name }

    suspend fun setLoopChannelList(enabled: Boolean) =
        appContext.remoteControlDataStore.edit { it[KEY_LOOP_CHANNELS] = enabled }

    suspend fun setFastJumpOnHold(enabled: Boolean) =
        appContext.remoteControlDataStore.edit { it[KEY_FAST_JUMP] = enabled }

    suspend fun setSideKeyBack(enabled: Boolean) {
        RemotePrefs.setSideKeyBack(appContext, enabled)
        appContext.remoteControlDataStore.edit { it[KEY_SIDE_KEY_BACK] = enabled }
    }

    suspend fun setReverseZap(enabled: Boolean) {
        RemotePrefs.setReverseZap(appContext, enabled)
        appContext.remoteControlDataStore.edit { it[KEY_REVERSE_ZAP] = enabled }
    }

    suspend fun setVibrateOnPress(enabled: Boolean) =
        appContext.remoteControlDataStore.edit { it[KEY_VIBRATE_ON_PRESS] = enabled }

    suspend fun setClickSound(enabled: Boolean) =
        appContext.remoteControlDataStore.edit { it[KEY_CLICK_SOUND] = enabled }

    suspend fun setShowButtonHints(enabled: Boolean) =
        appContext.remoteControlDataStore.edit { it[KEY_SHOW_BUTTON_HINTS] = enabled }

    suspend fun setLongPressSensitivity(sensitivity: LongPressSensitivity) {
        RemotePrefs.setLongPressMs(appContext, sensitivity.durationMs)
        appContext.remoteControlDataStore.edit {
            it[KEY_LONG_PRESS_SENSITIVITY] = sensitivity.name
        }
    }

    suspend fun resetToDefaults() {
        val defaults = RemoteControlSettings.Default
        RemotePrefs.setLongPressMs(appContext, defaults.longPressSensitivity.durationMs)
        RemotePrefs.setSideKeyBack(appContext, defaults.sideKeyBack)
        RemotePrefs.setReverseZap(appContext, defaults.reverseZap)
        appContext.remoteControlDataStore.edit { it.clear() }
    }

    private companion object {
        val KEY_OK_ACTION = stringPreferencesKey("ok_button_action")
        val KEY_BACK_ACTION = stringPreferencesKey("back_button_action")
        val KEY_CHANNEL_ZAP = stringPreferencesKey("channel_zap_behavior")
        val KEY_LONG_PRESS_OK_ACTION = stringPreferencesKey("long_press_ok_action")
        val KEY_RED_BUTTON = stringPreferencesKey("red_button_action")
        val KEY_GREEN_BUTTON = stringPreferencesKey("green_button_action")
        val KEY_YELLOW_BUTTON = stringPreferencesKey("yellow_button_action")
        val KEY_BLUE_BUTTON = stringPreferencesKey("blue_button_action")
        val KEY_FOCUS_SPEED = stringPreferencesKey("focus_speed")
        val KEY_LOOP_CHANNELS = booleanPreferencesKey("loop_channel_list")
        val KEY_FAST_JUMP = booleanPreferencesKey("fast_jump_on_hold")
        val KEY_SIDE_KEY_BACK = booleanPreferencesKey("side_key_back")
        val KEY_REVERSE_ZAP = booleanPreferencesKey("reverse_zap")
        val KEY_VIBRATE_ON_PRESS = booleanPreferencesKey("vibrate_on_press")
        val KEY_CLICK_SOUND = booleanPreferencesKey("click_sound")
        val KEY_SHOW_BUTTON_HINTS = booleanPreferencesKey("show_button_hints")
        val KEY_LONG_PRESS_SENSITIVITY = stringPreferencesKey("long_press_sensitivity")
    }
}

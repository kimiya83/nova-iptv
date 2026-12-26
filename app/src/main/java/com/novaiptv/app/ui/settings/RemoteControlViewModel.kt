package com.novaiptv.app.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.novaiptv.app.data.remote.BackButtonAction
import com.novaiptv.app.data.remote.ChannelZapBehavior
import com.novaiptv.app.data.remote.ColorButtonAction
import com.novaiptv.app.data.remote.FocusSpeed
import com.novaiptv.app.data.remote.LongPressOkAction
import com.novaiptv.app.data.remote.LongPressSensitivity
import com.novaiptv.app.data.remote.OkButtonAction
import com.novaiptv.app.data.remote.RemoteControlSettings
import com.novaiptv.app.data.remote.RemoteControlSettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel صفحه تنظیمات «کنترل تلویزیون / Remote & Control».
 * تمامی تغییرات فوراً در DataStore ذخیره شده و از طریق StateFlow منتشر می‌شوند.
 */
class RemoteControlViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = RemoteControlSettingsRepository(application)

    val settings: StateFlow<RemoteControlSettings> = repository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = RemoteControlSettings.Default
    )

    private val _resetCompletedCounter = MutableStateFlow(0)
    val resetCompletedCounter: StateFlow<Int> = _resetCompletedCounter.asStateFlow()

    fun updateOkButtonAction(action: OkButtonAction) = viewModelScope.launch {
        repository.setOkButtonAction(action)
    }

    fun updateBackButtonAction(action: BackButtonAction) = viewModelScope.launch {
        repository.setBackButtonAction(action)
    }

    fun updateChannelZapBehavior(behavior: ChannelZapBehavior) = viewModelScope.launch {
        repository.setChannelZapBehavior(behavior)
    }

    fun updateLongPressOkAction(action: LongPressOkAction) = viewModelScope.launch {
        repository.setLongPressOkAction(action)
    }

    fun updateRedButtonAction(action: ColorButtonAction) = viewModelScope.launch {
        repository.setRedButtonAction(action)
    }

    fun updateGreenButtonAction(action: ColorButtonAction) = viewModelScope.launch {
        repository.setGreenButtonAction(action)
    }

    fun updateYellowButtonAction(action: ColorButtonAction) = viewModelScope.launch {
        repository.setYellowButtonAction(action)
    }

    fun updateBlueButtonAction(action: ColorButtonAction) = viewModelScope.launch {
        repository.setBlueButtonAction(action)
    }

    fun updateFocusSpeed(speed: FocusSpeed) = viewModelScope.launch {
        repository.setFocusSpeed(speed)
    }

    fun setLoopChannelList(enabled: Boolean) = viewModelScope.launch {
        repository.setLoopChannelList(enabled)
    }

    fun setFastJumpOnHold(enabled: Boolean) = viewModelScope.launch {
        repository.setFastJumpOnHold(enabled)
    }

    fun setSideKeyBack(enabled: Boolean) = viewModelScope.launch {
        repository.setSideKeyBack(enabled)
    }

    fun setReverseZap(enabled: Boolean) = viewModelScope.launch {
        repository.setReverseZap(enabled)
    }

    fun setVibrateOnPress(enabled: Boolean) = viewModelScope.launch {
        repository.setVibrateOnPress(enabled)
    }

    fun setClickSound(enabled: Boolean) = viewModelScope.launch {
        repository.setClickSound(enabled)
    }

    fun setShowButtonHints(enabled: Boolean) = viewModelScope.launch {
        repository.setShowButtonHints(enabled)
    }

    fun updateLongPressSensitivity(sensitivity: LongPressSensitivity) = viewModelScope.launch {
        repository.setLongPressSensitivity(sensitivity)
    }

    fun resetToDefaults() = viewModelScope.launch {
        repository.resetToDefaults()
        _resetCompletedCounter.value += 1
    }
}

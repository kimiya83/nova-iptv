package com.example.iptv.navigation

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.iptv.data.EpgRepository
import com.example.iptv.data.FavoritesStore
import com.example.iptv.data.HistoryStore
import com.example.iptv.data.PlaylistRepository
import com.example.iptv.data.QualitySelectionStore
import com.example.iptv.data.WatchProgressStore
import com.example.iptv.player.ExoPlayerController
import com.example.iptv.player.MediaItemDescriptor
import com.example.iptv.player.MpvPlayerController
import com.example.iptv.player.PlayerEngineType
import com.example.iptv.player.VlcPlayerController
import com.example.iptv.ultimate.UltimateFeatureStore
import com.example.iptv.ui.playlists.PlaylistInputMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class AppNavState(context: Context) {
    val repository = PlaylistRepository(context)
    val watchProgressStore = WatchProgressStore(context)
    val historyStore = HistoryStore(context)
    val favoritesStore = FavoritesStore(context)
    val qualitySelectionStore = QualitySelectionStore(context)
    val epgRepository = EpgRepository(context)
    val ultimateStore = UltimateFeatureStore(context)

    var items by mutableStateOf(repository.getSavedItems())
    var sourceInput by mutableStateOf(repository.getSavedSource())
    var playlistMode by mutableStateOf(PlaylistInputMode.M3U)
    var xtreamServer by mutableStateOf("")
    var xtreamUser by mutableStateOf("")
    var xtreamPass by mutableStateOf("")
    var statusMessage by mutableStateOf("")
    var isLoading by mutableStateOf(false)

    /** Lives as long as the app state, so leaving a screen does not cancel a download. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var epgJob: Job? = null

    fun launchTask(block: suspend CoroutineScope.() -> Unit): Job = scope.launch(block = block)

    /** Replaces the current guide; a blank address just clears it. */
    fun loadGuide(url: String, onResult: (Result<Int>) -> Unit = {}) {
        epgJob?.cancel()
        epgRepository.clearMemory()
        if (url.isBlank()) return
        epgJob = scope.launch { onResult(epgRepository.loadFromUrl(url)) }
    }

    fun close() = scope.cancel()

    var selectedItem by mutableStateOf<MediaItemDescriptor?>(null)
    var isPlaying by mutableStateOf(false)
    var isBuffering by mutableStateOf(false)
    var playerError by mutableStateOf<String?>(null)
    var pendingSeries by mutableStateOf<MediaItemDescriptor?>(null)

    private val settingsPrefs = context.getSharedPreferences("nova_user_settings", Context.MODE_PRIVATE)

    // Backing fields avoid JVM setter clash with explicit update methods
    private var _engineType by mutableStateOf(
        runCatching {
            PlayerEngineType.valueOf(
                settingsPrefs.getString("engine", PlayerEngineType.EXO_PLAYER.name)!!
            )
        }.getOrDefault(PlayerEngineType.EXO_PLAYER)
    )
    val engineType: PlayerEngineType get() = _engineType

    private var _screenBrightness by mutableStateOf(settingsPrefs.getFloat("screen_brightness", -1f))
    val screenBrightness: Float get() = _screenBrightness

    private var _autoQuality by mutableStateOf(settingsPrefs.getBoolean("auto_quality", true))
    val autoQuality: Boolean get() = _autoQuality

    private var _customCategoryNames by mutableStateOf(
        settingsPrefs.getStringSet("custom_categories", emptySet()).orEmpty().toList().sorted()
    )
    val customCategoryNames: List<String> get() = _customCategoryNames

    private var _miniMenuEnabled by mutableStateOf(settingsPrefs.getBoolean("mini_menu_enabled", true))
    val miniMenuEnabled: Boolean get() = _miniMenuEnabled

    private var _miniMenuMultiSelect by mutableStateOf(settingsPrefs.getBoolean("mini_menu_multi", true))
    val miniMenuMultiSelect: Boolean get() = _miniMenuMultiSelect

    private var _miniMenuActions by mutableStateOf(
        settingsPrefs.getStringSet(
            "mini_menu_actions",
            setOf("favorite", "move", "reorder", "quality", "engine", "info")
        ).orEmpty()
    )
    val miniMenuActions: Set<String> get() = _miniMenuActions

    fun setMiniMenuEnabled(value: Boolean) {
        _miniMenuEnabled = value
        settingsPrefs.edit().putBoolean("mini_menu_enabled", value).apply()
    }

    fun setMiniMenuMultiSelect(value: Boolean) {
        _miniMenuMultiSelect = value
        settingsPrefs.edit().putBoolean("mini_menu_multi", value).apply()
    }

    fun setMiniMenuAction(action: String, enabled: Boolean) {
        val next = _miniMenuActions.toMutableSet()
        if (enabled) next.add(action) else next.remove(action)
        _miniMenuActions = next
        settingsPrefs.edit().putStringSet("mini_menu_actions", next).apply()
    }

    fun setScreenBrightness(value: Float) {
        _screenBrightness = value
        settingsPrefs.edit().putFloat("screen_brightness", value).apply()
    }

    fun setAutoQuality(value: Boolean) {
        _autoQuality = value
        settingsPrefs.edit().putBoolean("auto_quality", value).apply()
    }

    fun setEngine(value: PlayerEngineType) {
        _engineType = value
        settingsPrefs.edit().putString("engine", value.name).apply()
    }

    fun saveSectionItems(section: com.example.iptv.player.ContentSection, updated: List<MediaItemDescriptor>) {
        val untouched = items.filter { it.category != section }
        val merged = untouched + updated
        items = merged
        repository.savePlaylist(sourceInput.ifBlank { "Managed playlist" }, merged)
    }

    fun createCategory(name: String) {
        val clean = name.trim()
        if (clean.isNotEmpty()) {
            val categories = _customCategoryNames.toMutableSet()
            categories.add(clean)
            _customCategoryNames = categories.toList().sorted()
            settingsPrefs.edit().putStringSet("custom_categories", categories).apply()
        }
    }

    fun customCategories(): List<String> = _customCategoryNames

    val exoController = ExoPlayerController(context) { playing, buffering, error ->
        isPlaying = playing
        isBuffering = buffering
        playerError = error
        if (error != null) ultimateStore.recordDiagnostic("ExoPlayer: $error")
        if (buffering) ultimateStore.recordDiagnostic("ExoPlayer: buffering")
    }
    val vlcController = VlcPlayerController(context) { playing, buffering, error ->
        isPlaying = playing
        isBuffering = buffering
        playerError = error
        if (error != null) ultimateStore.recordDiagnostic("VLC: $error")
        if (buffering) ultimateStore.recordDiagnostic("VLC: buffering")
    }
    val mpvController = MpvPlayerController(context) { playing, buffering, error ->
        isPlaying = playing
        isBuffering = buffering
        playerError = error
        if (error != null) ultimateStore.recordDiagnostic("MPV: $error")
        if (buffering) ultimateStore.recordDiagnostic("MPV: buffering")
    }

    init {
        loadGuide(repository.getSavedEpgUrl())
    }
}

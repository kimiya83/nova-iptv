package com.nova.iptv

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = Prefs(app)
    private val repo = ChannelRepository(app, prefs)

    val vlc = VlcPlayerController(app) { onEngineGaveUp() }
    val exo = ExoPlayerController(app) { onEngineGaveUp() }

    var engine by mutableStateOf(
        runCatching { Engine.valueOf(prefs.engine) }.getOrDefault(Engine.VLC)
    ); private set

    var channels by mutableStateOf<List<IptvChannel>>(emptyList()); private set
    var currentIndex by mutableIntStateOf(-1); private set
    var loading by mutableStateOf(true); private set
    var message by mutableStateOf<String?>(null); private set
    var banner by mutableStateOf(false); private set

    var overlayVisible by mutableStateOf(false)
    var settingsVisible by mutableStateOf(false)

    val current: IptvChannel? get() = channels.getOrNull(currentIndex)
    val playlistUrl: String get() = prefs.playlistUrl.orEmpty()

    private val active: PlayerEngine get() = if (engine == Engine.VLC) vlc else exo

    private var loadJob: Job? = null
    private var playJob: Job? = null
    private var bannerJob: Job? = null
    private var triedAlt = false

    init {
        reload()
    }

    fun reload() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            loading = true
            message = null
            val list = try {
                repo.load()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "دریافت لیست ناموفق بود: ${e.message ?: e.javaClass.simpleName}"
                emptyList()
            }
            loading = false

            if (list.isEmpty()) {
                if (message == null) message = "لیست کانال خالی است."
                playJob?.cancel()
                stopAll()
                channels = emptyList()
                currentIndex = -1
                return@launch
            }

            val playingUrl = current?.url
            channels = list
            val target = list.indexOfFirst { it.url == (playingUrl ?: prefs.lastChannelUrl) }
                .takeIf { it >= 0 } ?: 0
            if (playingUrl != null && list[target].url == playingUrl) {
                currentIndex = target            // refresh only: keep playing
            } else {
                select(target, immediate = true)
            }
        }
    }

    fun select(index: Int, immediate: Boolean = false) {
        if (channels.isEmpty()) return
        val size = channels.size
        val idx = ((index % size) + size) % size
        currentIndex = idx
        val ch = channels[idx]
        prefs.lastChannelUrl = ch.url
        triedAlt = false
        flashBanner()

        playJob?.cancel()
        playJob = viewModelScope.launch {
            if (!immediate) delay(300)          // debounce fast zapping
            active.play(ch.url)
        }
    }

    fun zap(delta: Int) = select(currentIndex + delta)

    // ---- engine switching ---------------------------------------------------

    /** Manual switch from the UI (remembered for next launch). */
    fun toggleEngine() {
        triedAlt = true
        setEngine(if (engine == Engine.VLC) Engine.EXO else Engine.VLC, persist = true)
    }

    /** Called when the active engine used up all retries: try the other engine once. */
    private fun onEngineGaveUp() {
        if (triedAlt || current == null) return
        triedAlt = true
        setEngine(if (engine == Engine.VLC) Engine.EXO else Engine.VLC, persist = false)
    }

    private fun setEngine(e: Engine, persist: Boolean) {
        if (e == engine) return
        val url = current?.url
        active.stopPlayback()
        engine = e
        if (persist) prefs.engine = e.name
        if (url != null) {
            playJob?.cancel()
            playJob = viewModelScope.launch {
                delay(400)                       // let the new video surface appear
                active.play(url)
            }
        }
    }

    private fun stopAll() {
        vlc.stopPlayback()
        exo.stopPlayback()
    }

    fun onHostStart() {
        vlc.onHostStart()
        exo.onHostStart()
    }

    fun onHostStop() {
        vlc.onHostStop()
        exo.onHostStop()
    }

    fun saveUrl(raw: String) {
        prefs.playlistUrl = raw.trim().ifBlank { null }
        settingsVisible = false
        reload()
    }

    private fun flashBanner() {
        bannerJob?.cancel()
        banner = true
        bannerJob = viewModelScope.launch {
            delay(3_500)
            banner = false
        }
    }

    override fun onCleared() {
        vlc.release()
        exo.release()
    }
}

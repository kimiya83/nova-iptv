package com.example.iptv.player

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.SurfaceHolder
import android.view.SurfaceView
import dev.jdtech.mpv.MPVLib

class MpvPlayerController(
    private val context: Context,
    private val onStateChanged: (isPlaying: Boolean, isBuffering: Boolean, errorMessage: String?) -> Unit
) : PlaybackController, SurfaceHolder.Callback {

    override var activeEngine: PlayerEngineType = PlayerEngineType.MPV
        private set

    private val mainHandler = Handler(Looper.getMainLooper())

    private var initialized = false
    private var surfaceView: SurfaceView? = null
    private var surfaceReady = false
    private var currentItem: MediaItemDescriptor? = null
    private var observer: MPVLib.EventObserver? = null

    @Volatile private var playing = false
    @Volatile private var fileLoaded = false

    val currentPositionMs: Long get() = readSecondsAsMs("time-pos")
    val durationMs: Long get() = readSecondsAsMs("duration")

    private fun readSecondsAsMs(property: String): Long {
        if (!initialized) return 0L
        val seconds: Double? = runCatching<Double?> { MPVLib.getPropertyDouble(property) }.getOrNull()
        return ((seconds ?: 0.0) * 1000.0).toLong().coerceAtLeast(0L)
    }

    private fun postState(isPlaying: Boolean, isBuffering: Boolean, error: String?) {
        val source = observer
        mainHandler.post {
            // Ignore events that belong to an already released instance.
            if (source === observer) onStateChanged(isPlaying, isBuffering, error)
        }
    }

    private fun createObserver() = object : MPVLib.EventObserver {
        override fun eventProperty(property: String) = Unit
        override fun eventProperty(property: String, value: Long) = Unit
        override fun eventProperty(property: String, value: Double) = Unit
        override fun eventProperty(property: String, value: String) = Unit

        override fun eventProperty(property: String, value: Boolean) {
            if (property == "pause") {
                playing = !value
                postState(playing, false, null)
            }
        }

        override fun event(eventId: Int) {
            when (eventId) {
                MPVLib.MPV_EVENT_START_FILE -> {
                    fileLoaded = false
                    postState(false, true, null)
                }
                MPVLib.MPV_EVENT_FILE_LOADED -> {
                    fileLoaded = true
                    playing = true
                    postState(true, false, null)
                }
                MPVLib.MPV_EVENT_END_FILE -> {
                    playing = false
                    postState(false, false, if (fileLoaded) null else "MPV could not open the stream")
                }
            }
        }
    }

    private fun initialize() {
        if (initialized) return
        runCatching {
            MPVLib.create(context.applicationContext)
            listOf(
                "config" to "no",
                "profile" to "fast",
                "vo" to "gpu",
                "gpu-context" to "android",
                "opengl-es" to "yes",
                "hwdec" to "mediacodec-copy",
                "hwdec-codecs" to "h264,hevc,mpeg4,mpeg2video,vp8,vp9,av1",
                "ao" to "audiotrack",
                "framedrop" to "vo",
                "cache" to "yes",
                "demuxer-max-bytes" to "24MiB",
                "demuxer-max-back-bytes" to "12MiB",
                "network-timeout" to "10",
                "ytdl" to "no",
                "idle" to "yes",
                "keep-open" to "yes"
            ).forEach { (name, value) -> MPVLib.setOptionString(name, value) }
            MPVLib.init()

            observer = createObserver().also { MPVLib.addObserver(it) }
            MPVLib.observeProperty("pause", MPVLib.MPV_FORMAT_FLAG)
            initialized = true
        }.onFailure {
            onStateChanged(false, false, it.message ?: "MPV init failed")
        }
    }

    fun attachSurface(view: SurfaceView) {
        if (surfaceView === view) return
        surfaceView?.holder?.removeCallback(this)
        surfaceView = view
        view.holder.addCallback(this)
        if (view.holder.surface?.isValid == true) surfaceCreated(view.holder)
    }

    fun detachSurface() {
        surfaceView?.holder?.removeCallback(this)
        releaseSurface()
        surfaceView = null
    }

    private fun releaseSurface() {
        if (initialized && surfaceReady) {
            runCatching {
                MPVLib.setPropertyString("vo", "null")
                MPVLib.setOptionString("force-window", "no")
                MPVLib.detachSurface()
            }
        }
        surfaceReady = false
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        if (!initialized || surfaceReady) return
        runCatching {
            MPVLib.attachSurface(holder.surface)
            MPVLib.setOptionString("force-window", "yes")
            MPVLib.setPropertyString("vo", "gpu")
            surfaceReady = true
            // Load on the first surface only; after returning from background keep the current file.
            val item = currentItem
            if (item != null && !fileLoaded) loadItem(item)
        }.onFailure {
            onStateChanged(false, false, it.message ?: "MPV surface error")
        }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        if (!initialized || width <= 0 || height <= 0) return
        runCatching { MPVLib.setPropertyString("android-surface-size", "${width}x$height") }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) = releaseSurface()

    override fun prepare(item: MediaItemDescriptor) {
        currentItem = item
        fileLoaded = false
        activeEngine = PlayerEngineType.MPV
        initialize()
        if (!initialized) return
        if (surfaceReady) loadItem(item) else onStateChanged(false, true, null)
    }

    private fun loadItem(item: MediaItemDescriptor) {
        runCatching {
            val start = if (item.category.isVod() && item.resumePositionMs > 0L)
                (item.resumePositionMs / 1000L).toString() else "none"
            MPVLib.setPropertyString("start", start)
            MPVLib.command(arrayOf("loadfile", item.streamUrl, "replace"))
            MPVLib.setPropertyBoolean("pause", false)
            onStateChanged(false, true, null)
        }.onFailure {
            onStateChanged(false, false, it.message ?: "MPV playback error")
        }
    }

    override fun togglePlayPause() {
        if (initialized) runCatching { MPVLib.command(arrayOf("cycle", "pause")) }
    }

    fun pause() {
        if (initialized) runCatching { MPVLib.setPropertyBoolean("pause", true) }
    }

    fun restartFromBeginning() {
        if (!initialized) return
        runCatching {
            MPVLib.setPropertyString("start", "none")
            MPVLib.command(arrayOf("seek", "0", "absolute", "exact"))
            MPVLib.setPropertyBoolean("pause", false)
        }
    }

    override fun switchEngine(nextEngine: PlayerEngineType) {
        if (nextEngine == PlayerEngineType.MPV) {
            currentItem?.let { prepare(it) }
        } else if (initialized) {
            runCatching { MPVLib.command(arrayOf("stop")) }
            playing = false
        }
    }

    override fun release() {
        detachSurface()
        if (initialized) {
            runCatching { observer?.let { MPVLib.removeObserver(it) } }
            runCatching { MPVLib.command(arrayOf("stop")) }
            runCatching { MPVLib.destroy() }
        }
        observer = null
        initialized = false
        currentItem = null
        playing = false
        fileLoaded = false
    }
}

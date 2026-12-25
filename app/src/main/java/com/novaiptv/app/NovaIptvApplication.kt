package com.novaiptv.app

import com.novaiptv.app.data.NovaUserAgent
import com.novaiptv.app.data.NovaHttpClient
import coil.decode.SvgDecoder
import coil.ImageLoaderFactory
import coil.ImageLoader
import kotlinx.coroutines.launch
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import com.novaiptv.app.player.QualityPrefs
import com.novaiptv.app.data.playlist.PlaylistRepository
import com.novaiptv.app.data.ChannelRepository
import com.novaiptv.app.data.ChannelMerger
import android.app.Application
import com.novaiptv.app.data.epg.ChannelEpgPrefs
import com.novaiptv.app.data.epg.EpgRepository
import com.novaiptv.app.ui.theme.NovaPalette
import java.io.PrintWriter
import java.io.StringWriter

class NovaIptvApplication : Application(), ImageLoaderFactory {

    /** لوگوها با همان User-Agent پلی‌لیست دریافت می‌شوند و روی دیسک می‌مانند. */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .okHttpClient {
            NovaHttpClient.shared.newBuilder()
                .addInterceptor { chain ->
                    chain.proceed(
                        chain.request().newBuilder()
                            .header("User-Agent", NovaUserAgent.value)
                            .build()
                    )
                }
                .build()
        }
        .components { add(SvgDecoder.Factory()) }
        .respectCacheHeaders(false)
        .build()

    override fun onCreate() {
        super.onCreate()
        NovaPalette.load(this)
        ChannelEpgPrefs.load(this)
        preloadChannels()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                getSharedPreferences("crash_report", MODE_PRIVATE)
                    .edit()
                    .putString("last", "Thread: ${thread.name}\n$sw")
                    .commit()
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    /**
     * لیست کانال‌ها و EPG از همان ابتدا در پس‌زمینه آماده می‌شود
     * تا بخش لایو و راهنما سریع باز شوند.
     */
    private fun preloadChannels() {
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            runCatching {
                val playlists = PlaylistRepository(applicationContext).also { it.load() }
                val active = playlists.playlists.value.firstOrNull { it.id == playlists.activeId.value }
                    ?: return@runCatching
                val result = ChannelRepository(applicationContext).fetchChannels(active)
                if (result is ChannelRepository.Result.Success) {
                    if (QualityPrefs.mergeEnabled(applicationContext)) {
                        ChannelMerger.mergeCached(result.channels)
                    }
                    // state مشترک است؛ وقتی MainActivity ساخته شود همان داده را می‌بیند
                    EpgRepository(applicationContext).ensureLoaded(active, result.channels)
                }
            }
        }
    }
}

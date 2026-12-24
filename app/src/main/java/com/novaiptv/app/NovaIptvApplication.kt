package com.novaiptv.app

import android.app.Application
import com.novaiptv.app.data.epg.ChannelEpgPrefs
import com.novaiptv.app.ui.theme.NovaPalette
import java.io.PrintWriter
import java.io.StringWriter

class NovaIptvApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        NovaPalette.load(this)
        ChannelEpgPrefs.load(this)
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
}

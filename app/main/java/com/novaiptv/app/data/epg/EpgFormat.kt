package com.novaiptv.app.data.epg

import android.content.Context
import androidx.core.os.ConfigurationCompat
import java.util.Calendar

object EpgFormat {

    fun clock(context: Context, ms: Long): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = ms
        val text = String.format(
            java.util.Locale.US,
            "%02d:%02d",
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE)
        )
        return digits(context, text)
    }

    fun range(context: Context, p: EpgProgram): String =
        clock(context, p.start) + "–" + clock(context, p.stop)

    fun digits(context: Context, input: String): String {
        val lang = ConfigurationCompat.getLocales(context.resources.configuration).get(0)?.language
        if (lang != "fa") return input
        val sb = StringBuilder(input.length)
        for (ch in input) sb.append(if (ch in '0'..'9') ('۰'.code + (ch - '0')).toChar() else ch)
        return sb.toString()
    }
}

package com.novaiptv.app.localization

import android.content.Context
import android.os.Build
import androidx.core.os.ConfigurationCompat
import com.novaiptv.app.R
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object LocaleFormatter {

    fun formatNumber(context: Context, value: Int): String {
        val locale = getFormattingLocale(context)
        val formatted = NumberFormat.getIntegerInstance(locale).format(value)
        return localizeDigits(formatted, locale)
    }

    fun formatNumber(context: Context, value: Long): String {
        val locale = getFormattingLocale(context)
        val formatted = NumberFormat.getIntegerInstance(locale).format(value)
        return localizeDigits(formatted, locale)
    }

    fun formatDecimal(context: Context, value: Double, maxFractionDigits: Int = 1): String {
        val locale = getFormattingLocale(context)
        val formatter = NumberFormat.getNumberInstance(locale).apply {
            maximumFractionDigits = maxFractionDigits
        }
        return localizeDigits(formatter.format(value), locale)
    }

    fun formatFullDate(context: Context, epochMillis: Long): String {
        return formatFullDate(context, Date(epochMillis))
    }

    fun formatFullDate(context: Context, date: Date): String {
        val locale = getFormattingLocale(context)
        val formatted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            if (locale.language == "fa") {
                val uLocale = android.icu.util.ULocale("fa_IR@calendar=persian")
                android.icu.text.SimpleDateFormat("EEEE، d MMMM y", uLocale).format(date)
            } else {
                val uLocale = android.icu.util.ULocale.forLocale(locale)
                android.icu.text.SimpleDateFormat("EEEE, d MMMM", uLocale).format(date)
            }
        } else {
            val pattern = if (locale.language == "fa") "EEEE، d MMMM y" else "EEEE, d MMMM"
            SimpleDateFormat(pattern, locale).format(date)
        }
        return localizeDigits(formatted, locale)
    }

    fun formatDate(context: Context, epochMillis: Long): String {
        return formatDate(context, Date(epochMillis))
    }

    fun formatDate(context: Context, date: Date): String {
        val locale = getFormattingLocale(context)
        val formatted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            if (locale.language == "fa") {
                val uLocale = android.icu.util.ULocale("fa_IR@calendar=persian")
                android.icu.text.SimpleDateFormat("d MMMM y", uLocale).format(date)
            } else {
                val uLocale = android.icu.util.ULocale.forLocale(locale)
                android.icu.text.SimpleDateFormat("dd MMM yyyy", uLocale).format(date)
            }
        } else {
            val pattern = if (locale.language == "fa") "d MMMM y" else "dd MMM yyyy"
            SimpleDateFormat(pattern, locale).format(date)
        }
        return localizeDigits(formatted, locale)
    }

    fun formatDaysLeft(context: Context, daysLeft: Int): String {
        if (daysLeft < 0) {
            return context.getString(R.string.account_status_expired)
        }
        val formattedCount = formatNumber(context, daysLeft)
        return context.resources.getQuantityString(
            R.plurals.days_left,
            daysLeft,
            formattedCount
        )
    }

    private fun getFormattingLocale(context: Context): Locale {
        val activeLocale = ConfigurationCompat.getLocales(context.resources.configuration).get(0)
            ?: Locale.getDefault()
        return if (activeLocale.language == "fa") {
            Locale.forLanguageTag("fa-IR")
        } else {
            activeLocale
        }
    }

    private fun localizeDigits(input: String, locale: Locale): String {
        if (locale.language != "fa") return input
        val builder = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '0'..'9' -> builder.append(('۰'.code + (ch - '0')).toChar())
                in '٠'..'٩' -> builder.append(('۰'.code + (ch - '٠')).toChar())
                else -> builder.append(ch)
            }
        }
        return builder.toString()
    }
}

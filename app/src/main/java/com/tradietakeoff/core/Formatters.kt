package com.tradietakeoff.core

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

object Formatters {
    private val auLocale = Locale.Builder().setLanguage("en").setRegion("AU").build()

    fun currency(value: Double?, showCents: Boolean = false): String {
        val formatter = NumberFormat.getCurrencyInstance(auLocale)
        formatter.maximumFractionDigits = if (showCents) 2 else 0
        formatter.minimumFractionDigits = if (showCents) 2 else 0
        return formatter.format(value ?: 0.0)
    }

    fun currencyExact(value: Double?): String {
        if (value == null) return "Not set"
        return currency(value, showCents = true)
    }

    fun number(value: Double, maxDecimals: Int = 2): String {
        if (!value.isFinite()) return "0"
        return if (abs(value - value.roundToInt()) < 0.0001) {
            value.roundToInt().toString()
        } else {
            val fmt = "%.${maxDecimals}f".format(Locale.US, value)
            fmt.trimEnd('0').trimEnd('.')
        }
    }

    fun quantity(value: Double, unit: String): String = "${number(value)} $unit"

    fun lengthMm(mm: Double): String {
        if (!mm.isFinite() || mm <= 0.0) return "0 m"
        return if (mm < 1000.0) {
            "${mm.roundToInt()} mm"
        } else {
            "${number(mm / 1000.0, 2)} m"
        }
    }

    fun bytes(sizeBytes: Long): String {
        if (sizeBytes <= 0L) return "Bundled plan"
        return if (sizeBytes < 1024L * 1024L) {
            "${(sizeBytes / 1024L).coerceAtLeast(1L)} KB"
        } else {
            "%.1f MB".format(Locale.US, sizeBytes.toDouble() / (1024.0 * 1024.0))
        }
    }

    fun date(epochMillis: Long): String {
        val formatter = SimpleDateFormat("d MMM yyyy", auLocale)
        return formatter.format(Date(epochMillis))
    }

    fun projectCode(id: String): String {
        val clean = id.replace("-", "").take(8).uppercase(Locale.US)
        return "PRJ-$clean"
    }
}

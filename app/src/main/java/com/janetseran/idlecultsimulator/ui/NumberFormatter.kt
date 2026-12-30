package com.janetseran.idlecultsimulator.ui

import java.util.Locale

enum class NumberFormatMode {
    STANDARD,    // k, m, b, t, q, qi, sx, sp, o, n, d
    SCIENTIFIC,  // 1.00e3, 1.00e6, 1.00e9, etc.
    ALPHABETIC   // a, b, c, d, e, f, ... aa, ab, etc.
}

object NumberFormatter {

    private val STANDARD_SUFFIXES = arrayOf(
        "", "k", "m", "b", "t", "q", "qi", "sx", "sp", "oc", "no", "dc", "ud", "dd", "td"
    )

    fun format(value: Double, mode: NumberFormatMode = NumberFormatMode.STANDARD): String {
        if (value.isNaN() || value.isInfinite()) return "0"
        if (value < 1000.0) {
            return if (value % 1.0 == 0.0) {
                value.toLong().toString()
            } else {
                String.format(Locale.US, "%.1f", value)
            }
        }

        return when (mode) {
            NumberFormatMode.STANDARD -> formatStandard(value)
            NumberFormatMode.SCIENTIFIC -> formatScientific(value)
            NumberFormatMode.ALPHABETIC -> formatAlphabetic(value)
        }
    }

    private fun formatStandard(value: Double): String {
        var temp = value
        var index = 0
        while (temp >= 1000.0 && index < STANDARD_SUFFIXES.size - 1) {
            temp /= 1000.0
            index++
        }
        if (index < STANDARD_SUFFIXES.size) {
            return String.format(Locale.US, "%.2f%s", temp, STANDARD_SUFFIXES[index])
        }
        return formatScientific(value)
    }

    private fun formatScientific(value: Double): String {
        val exponent = Math.log10(value).toInt()
        val mantissa = value / Math.pow(10.0, exponent.toDouble())
        return String.format(Locale.US, "%.2fe%d", mantissa, exponent)
    }

    private fun formatAlphabetic(value: Double): String {
        var temp = value
        var index = -1
        while (temp >= 1000.0) {
            temp /= 1000.0
            index++
        }
        if (index < 0) return String.format(Locale.US, "%.2f", temp)

        val suffix = getAlphabetSuffix(index)
        return String.format(Locale.US, "%.2f%s", temp, suffix)
    }

    private fun getAlphabetSuffix(index: Int): String {
        var i = index
        var result = ""
        while (i >= 0) {
            val rem = i % 26
            result = (('a'.code + rem).toChar()) + result
            i = (i / 26) - 1
        }
        return result
    }
}

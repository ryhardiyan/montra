package com.montra.app.domain.format

import com.montra.app.domain.model.CurrencyOption
import com.montra.app.domain.model.NumberFormatOption
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

object Money {
    data class Separators(val thousands: Char, val decimal: Char)

    fun separators(format: NumberFormatOption): Separators = when (format) {
        NumberFormatOption.INDONESIAN -> Separators('.', ',')
        NumberFormatOption.INTERNATIONAL -> Separators(',', '.')
    }

    fun group(digits: String, format: NumberFormatOption): String {
        val trimmed = digits.trimStart('0').ifEmpty { "0" }
        if (trimmed.length <= 3) return trimmed
        val sep = separators(format).thousands
        val out = StringBuilder()
        val firstGroup = trimmed.length % 3
        if (firstGroup > 0) out.append(trimmed, 0, firstGroup)
        var i = firstGroup
        while (i < trimmed.length) {
            if (out.isNotEmpty()) out.append(sep)
            out.append(trimmed, i, i + 3)
            i += 3
        }
        return out.toString()
    }

    /** Formats an integer major-unit amount. Never used for calculation. */
    fun format(
        amount: Long,
        currency: CurrencyOption = CurrencyOption.IDR,
        numberFormat: NumberFormatOption = NumberFormatOption.INDONESIAN,
        showPlus: Boolean = false,
        hidden: Boolean = false
    ): String {
        if (hidden) return "${currencyPrefix(currency)}••••••"
        val separators = separators(numberFormat)
        val absolute = abs(amount)
        var body = group(absolute.toString(), numberFormat)
        if (currency.decimals > 0) {
            body += separators.decimal.toString() + "0".repeat(currency.decimals)
        }
        val prefix = currencyPrefix(currency)
        val sign = when {
            amount < 0L -> "-"
            showPlus && amount > 0L -> "+"
            else -> ""
        }
        return "$sign$prefix$body"
    }

    private fun currencyPrefix(currency: CurrencyOption): String = when (currency) {
        CurrencyOption.IDR -> "${currency.symbol} "
        else -> "${currency.symbol}"
    }

    /** Parses digits from an amount text field. Returns null when blank or too large. */
    fun parseInput(text: String): Long? {
        val digits = text.filter { it.isDigit() }.trimStart('0').ifEmpty { "0" }
        if (text.none { it.isDigit() }) return null
        if (digits.length > 15) return null
        return digits.toLongOrNull()
    }

    /** Formats while typing (no decimals), preserving digits only. */
    fun formatInput(text: String, numberFormat: NumberFormatOption): String {
        val digits = text.filter { it.isDigit() }.take(15)
        if (digits.isEmpty()) return ""
        return group(digits, numberFormat)
    }

    /** Axis label helper. Uses approximate display units only — never used for accounting. */
    fun compact(
        amount: Long,
        numberFormat: NumberFormatOption = NumberFormatOption.INDONESIAN,
        englishUnits: Boolean = false
    ): String {
        val abs = abs(amount.toDouble())
        val sep = separators(numberFormat)
        val units = if (englishUnits) {
            listOf(1e12 to "T", 1e9 to "B", 1e6 to "M", 1e3 to "K")
        } else {
            listOf(1e12 to "T", 1e9 to "M", 1e6 to "jt", 1e3 to "rb")
        }
        for ((threshold, suffix) in units) {
            if (abs >= threshold) {
                val value = amount / threshold
                val symbols = DecimalFormatSymbols(Locale.US)
                symbols.decimalSeparator = sep.decimal
                val df = DecimalFormat(if (abs >= threshold * 100) "#,##0.#" else "#,##0.##", symbols)
                val formatted = df.format(value)
                return if (amount < 0) "-$formatted$suffix" else "$formatted$suffix"
            }
        }
        return group(amount.toString(), numberFormat)
    }
}

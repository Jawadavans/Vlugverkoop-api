package nl.vlugverkoop.app.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Currency
import java.util.Locale

fun formatPrice(price: Double, locale: Locale): String =
    NumberFormat.getCurrencyInstance(locale).apply { currency = Currency.getInstance("EUR") }.format(price)

fun formatNumber(number: Int, locale: Locale): String = NumberFormat.getIntegerInstance(locale).format(number)

/** The language and region of the phone, so prices look as the user expects. */
@Composable
fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

/** A moment from the server, such as "2027-01-04T12:00:00Z", as date and time on this phone. */
fun formatDateTime(moment: String, locale: Locale): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT)
        .withLocale(locale)
        .withZone(ZoneId.systemDefault())
        .format(Instant.parse(moment))

/** A price back into a text field: at most two decimals and no ".0". */
fun Double.asInput(): String =
    // Three decimals would be read as thousands again
    BigDecimal.valueOf(this).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

/** "18.750" or "18,750,50": groups of three digits, then possibly one or two decimals. */
private val GROUPED = Regex("""\d{1,3}([.,])\d{3}(?:\1\d{3})*(?:(?!\1)[.,]\d{1,2})?""")

/** "18750" or "18750,50". */
private val PLAIN = Regex("""\d+(?:[.,]\d{1,2})?""")

/**
 * Reads an amount typed the Dutch or the English way; null when it is not an amount.
 *
 * Three digits after a dot or comma are thousands, so "18.750" is never 18 euros and 75 cents.
 */
fun parseDecimal(text: String): Double? {
    val typed = text.trim()
    val digits = GROUPED.matchEntire(typed)?.let { typed.replace(it.groupValues[1], "") }
        ?: typed.takeIf { PLAIN.matches(it) }
    return digits?.replace(',', '.')?.toDoubleOrNull()
}

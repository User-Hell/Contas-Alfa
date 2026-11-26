package br.com.contasalfa.finance

import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

internal const val MAX_AMOUNT_CENTS = 99_999_999_999L
private val brazil = Locale.forLanguageTag("pt-BR")
private val brazilianMoney = Regex("""(?:\d+|\d{1,3}(?:\.\d{3})+)(?:,\d{1,2})?|,\d{1,2}""")
private val decimalPointMoney = Regex("""\d+\.\d{1,2}|\.\d{1,2}""")

fun formatMoney(cents: Long): String =
    NumberFormat.getCurrencyInstance(brazil).format(BigDecimal.valueOf(cents, 2))

fun formatBalance(cents: Long): String {
    val number = NumberFormat.getNumberInstance(brazil).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }.format(BigDecimal.valueOf(cents, 2))
    return if (number.startsWith('-')) "−" + number.drop(1) else number
}

fun parseMoney(text: String): Long? = parseAmount(text, BigDecimal.ONE)

internal fun parseSettlementMoney(text: String): Long? = parseAmount(text, BigDecimal.ZERO)

private fun parseAmount(text: String, minimum: BigDecimal): Long? {
    val value = text.trim().removePrefix("R$").trim()
    val decimal = when {
        brazilianMoney.matches(value) -> value.replace(".", "").replace(',', '.')
        decimalPointMoney.matches(value) -> value
        else -> return null
    }

    val exactCents = decimal.toBigDecimalOrNull()?.movePointRight(2) ?: return null
    if (exactCents < minimum || exactCents > BigDecimal.valueOf(MAX_AMOUNT_CENTS)) return null
    return exactCents.longValueExact()
}

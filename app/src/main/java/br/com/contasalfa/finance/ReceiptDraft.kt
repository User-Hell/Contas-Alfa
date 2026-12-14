package br.com.contasalfa.finance

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

internal data class ReceiptDraft(val amount: Long?, val description: String, val date: LocalDate?)

private val totalLabel = Regex("""\b(?:total\s+a\s+pagar|valor\s+(?:total|pago)|total\s+geral|total)\b""", RegexOption.IGNORE_CASE)
private val otherTotal = Regex("""\b(?:sub\s*total|subtotal|desconto|troco|tributos|itens|produtos)\b""", RegexOption.IGNORE_CASE)
private val amountPattern = Regex("""(?<![\d.,])(?:\d{1,3}(?:\.\d{3})+|\d+),\d{2}(?![\d.,])""")
private val datePattern = Regex("""\b\d{2}/\d{2}/\d{4}\b""")
private val receiptDate = DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT)

internal fun receiptDraft(raw: String, today: LocalDate = br.com.contasalfa.DemoEnvironment.today()): ReceiptDraft {
    val lines = raw.lineSequence().map(String::trim).filter(String::isNotEmpty).toList()
    val candidates = lines.mapIndexedNotNull { index, line ->
        val label = totalLabel.find(line) ?: return@mapIndexedNotNull null
        if (otherTotal.containsMatchIn(line)) return@mapIndexedNotNull null
        val priority = if (label.value.equals("total", ignoreCase = true)) 0 else 1
        val remainder = line.substring(label.range.last + 1)
        val amount = amountPattern.findAll(remainder).lastOrNull()?.value
            ?: lines.getOrNull(index + 1)?.takeIf {
                it.replace("R$", "").trim().let(amountPattern::matches)
            }?.let { amountPattern.find(it)?.value }
        amount?.let(::parseMoney)?.let { priority to it }
    }
    val best = candidates.maxOfOrNull { it.first }
    val amount = candidates.filter { it.first == best }.map { it.second }.distinct().singleOrNull()
    val date = datePattern.findAll(raw).mapNotNull { match ->
        runCatching { LocalDate.parse(match.value, receiptDate) }.getOrNull()
    }.firstOrNull { it.year >= 2000 && it <= today }
    val description = lines.take(5).firstOrNull { line ->
        line.count(Char::isLetter) >= 4 && !totalLabel.containsMatchIn(line) &&
            !line.startsWith("CNPJ", true) && !line.startsWith("CPF", true)
    }?.take(80).orEmpty()
    return ReceiptDraft(amount, description, date)
}

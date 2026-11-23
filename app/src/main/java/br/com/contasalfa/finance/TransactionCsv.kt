package br.com.contasalfa.finance

import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import java.io.Writer
import java.time.LocalDate

internal fun writeTransactionCsv(output: Writer, transactions: List<TransactionEntity>) {
    output.write("\uFEFFData;Tipo;Descrição;Categoria;Valor (R$);Data da compra\r\n")
    transactions.forEach { item ->
        val values = listOf(
            LocalDate.ofEpochDay(item.dateEpochDay).toString(),
            if (item.type == TransactionType.INCOME) "Entrada" else "Saída",
            csvText(item.description),
            csvText(item.category),
            formatBalance(item.amountCents),
            item.purchaseDay?.let { LocalDate.ofEpochDay(it).toString() }.orEmpty(),
        )
        output.appendLine(values.joinToString(";"))
    }
}

private fun csvText(value: String): String {
    val first = value.trimStart().firstOrNull()
    val safe = if (first != null && first in "=+-@") "'$value" else value
    return "\"${safe.replace("\"", "\"\"")}\""
}

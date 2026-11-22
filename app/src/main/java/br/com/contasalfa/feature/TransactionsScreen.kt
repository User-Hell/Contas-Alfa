package br.com.contasalfa.feature

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import br.com.contasalfa.finance.formatMoney
import java.time.LocalDate

@Composable
fun TransactionsScreen(
    transactions: List<TransactionEntity>,
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    FinanceScreen(title = "Lançamentos", modifier = modifier) {
        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) { Text("Novo lançamento") }
        TransactionList(transactions, onEdit)
    }
}

@Composable
internal fun TransactionList(
    transactions: List<TransactionEntity>,
    onEdit: ((Long) -> Unit)? = null,
) {
    if (transactions.isEmpty()) {
        Text(
            "Nenhum lançamento neste mês.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    transactions.forEachIndexed { index, transaction ->
        val income = transaction.type == TransactionType.INCOME
        val sign = if (income) "+" else "−"
        val action = if (onEdit != null) {
            Modifier.clickable(onClickLabel = "Editar lançamento") { onEdit(transaction.id) }
        } else Modifier
        Row(
            modifier = Modifier.fillMaxWidth().then(action).padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(transaction.description, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${LocalDate.ofEpochDay(transaction.dateEpochDay).format(transactionDateFormat)} · ${transaction.category}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "$sign ${formatMoney(transaction.amountCents)}",
                color = if (income) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
        }
        if (index < transactions.lastIndex) HorizontalDivider()
    }
}

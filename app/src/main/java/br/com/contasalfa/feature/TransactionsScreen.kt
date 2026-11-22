package br.com.contasalfa.feature

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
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
    var type by rememberSaveable { mutableStateOf<TransactionType?>(null) }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    val byType = transactions.filter { type == null || it.type == type }
    val categories = byType.map { it.category }.distinct().sorted()
    val activeCategory = category?.takeIf { it in categories }
    val filtered = byType.filter { activeCategory == null || it.category == activeCategory }
    FinanceScreen(title = "Lançamentos", modifier = modifier) {
        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) { Text("Novo lançamento") }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(selected = type == null, onClick = { type = null }, label = { Text("Todos") })
            FilterChip(selected = type == TransactionType.INCOME,
                onClick = { type = TransactionType.INCOME }, label = { Text("Entradas") })
            FilterChip(selected = type == TransactionType.EXPENSE,
                onClick = { type = TransactionType.EXPENSE }, label = { Text("Saídas") })
        }
        if (categories.isNotEmpty()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                categories.forEach { name ->
                    CategoryTag(name, name == activeCategory) {
                        category = if (name == activeCategory) null else name
                    }
                }
            }
        }
        FinanceCard {
            TransactionList(filtered, onEdit)
        }
    }
}

@Composable
internal fun TransactionList(
    transactions: List<TransactionEntity>,
    onEdit: ((Long) -> Unit)? = null,
) {
    if (transactions.isEmpty()) {
        Text("Nenhum lançamento encontrado.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    transactions.forEachIndexed { index, transaction ->
        val income = transaction.type == TransactionType.INCOME
        val sign = if (income) "+" else "−"
        val action = if (onEdit != null) {
            Modifier.clickable(onClickLabel = "Editar lançamento") { onEdit(transaction.id) }
        } else Modifier
        Row(
            modifier = Modifier.fillMaxWidth().then(action).padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(transaction.description, style = MaterialTheme.typography.titleSmall,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                CategoryTag(transaction.category)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    "$sign ${formatMoney(transaction.amountCents)}",
                    color = if (income) Color(0xFFA1DBB8) else MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(LocalDate.ofEpochDay(transaction.dateEpochDay).format(transactionDateFormat),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (index < transactions.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

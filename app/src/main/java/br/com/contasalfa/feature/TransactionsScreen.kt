package br.com.contasalfa.feature

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.font.FontWeight
import br.com.contasalfa.app.AlfaTokens
import java.time.format.DateTimeFormatter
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
    onEdit: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var type by rememberSaveable { mutableStateOf<TransactionType?>(null) }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    val byType = transactions.filter { type == null || it.type == type }
    val categories = byType.map { it.category }.filter { it != "Sem categoria" }.distinct().sorted()
    var search by rememberSaveable { mutableStateOf("") }
    val activeCategory = category?.takeIf { it in categories }
    val filtered = byType.filter {
        (activeCategory == null || it.category == activeCategory) &&
            (it.description.contains(search.trim(), ignoreCase = true) ||
                it.category.contains(search.trim(), ignoreCase = true) || formatMoney(it.amountCents).contains(search.trim()))
    }
    FinanceScreen(title = "Lançamentos", modifier = modifier) {
        val income = transactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amountCents }
        val spent = transactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountCents }
        FinanceCard {
            Text("Saldo do mês", style = MaterialTheme.typography.labelLarge)
            Text(formatMoney(income - spent), style = MaterialTheme.typography.headlineMedium)
            Text("Entradas ${formatMoney(income)}  ·  Saídas ${formatMoney(spent)}")
        }
        OutlinedTextField(search, { search = it }, label = { Text("Buscar lançamentos") },
            modifier = Modifier.fillMaxWidth(), singleLine = true)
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
        if (categories.size >= 2) {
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
        filtered.groupBy { it.dateEpochDay }.forEach { (day, entries) ->
            val date = LocalDate.ofEpochDay(day)
            val today = LocalDate.now()
            val label = when (date) {
                today -> "Hoje"
                today.minusDays(1) -> "Ontem"
                else -> date.format(DateTimeFormatter.ofPattern("d MMM", brazil))
            }
            Text(label, style = MaterialTheme.typography.labelLarge)
            TransactionList(entries, onEdit)
        }
        if (filtered.isEmpty()) TransactionList(emptyList())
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
            Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                contentAlignment = Alignment.Center) {
                Text(transaction.category.takeUnless { it == "Sem categoria" }?.take(1)?.uppercase()
                    ?: if (income) "+" else "−")
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(transaction.description.ifBlank {
                    transaction.category.takeUnless { it == "Sem categoria" }.orEmpty()
                        .ifBlank { if (income) "Entrada" else "Gasto" }
                }, style = MaterialTheme.typography.titleSmall,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (transaction.category != "Sem categoria" && transaction.description.isNotBlank()) CategoryTag(transaction.category)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    "$sign ${formatMoney(transaction.amountCents)}",
                    color = if (income) AlfaTokens.Income else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(LocalDate.ofEpochDay(transaction.dateEpochDay).format(transactionDateFormat),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (index < transactions.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

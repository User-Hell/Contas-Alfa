package br.com.contasalfa.feature

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.clickable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import br.com.contasalfa.finance.parseMoney
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import br.com.contasalfa.finance.MonthlySummary
import br.com.contasalfa.finance.formatMoney
import java.time.YearMonth

@Composable
fun HistoryScreen(
    month: YearMonth,
    onMonthChange: (YearMonth) -> Unit,
    summary: MonthlySummary,
    transactions: List<TransactionEntity>,
    modifier: Modifier = Modifier,
    recentMonths: List<MonthlySummary> = emptyList(),
    onEdit: ((Long) -> Unit)? = null,
    onSaveStatement: (Long, Boolean) -> Unit,
    statementSaving: Boolean,
    statementError: String?,
) {
    val latestMonth = maxOf(YearMonth.now(), recentMonths.maxOfOrNull { it.month } ?: month)
    FinanceScreen(title = "Histórico", modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextButton(onClick = { onMonthChange(month.minusMonths(1)) }) { Text("Anterior") }
            Text(
                monthLabel(month),
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium,
            )
            TextButton(
                onClick = { onMonthChange(month.plusMonths(1)) },
                enabled = month < latestMonth,
            ) { Text("Próximo") }
        }
        FinanceCard {
            Text("Saldo do mês", style = MaterialTheme.typography.labelLarge)
            Text(formatMoney(summary.incomeCents - summary.spentCents),
                style = MaterialTheme.typography.headlineMedium)
            StatRow("Entradas", summary.incomeCents)
            StatRow("Saídas", summary.spentCents)
        }
        val creditTotal = maxOf(summary.creditCents, summary.expectedCreditCents)
        HistoryDetails("Fatura · " + formatMoney(creditTotal)) {
            StatRow("Compras lançadas", summary.creditCents)
            StatRow("Não detalhado", creditTotal - summary.creditCents)
            StatRow("A pagar", if (summary.creditPaid) 0 else creditTotal)
            var expected by rememberSaveable(month.toString(), summary.expectedCreditCents) {
                mutableStateOf(summary.expectedCreditCents.takeIf { it > 0 }?.let(::moneyInput).orEmpty())
            }
            OutlinedTextField(expected, { expected = it }, label = { Text("Valor previsto da fatura") },
                enabled = !statementSaving, singleLine = true)
            val parsed = if (expected.isBlank()) 0L else parseMoney(expected)
            TextButton(
                onClick = { if (parsed != null) onSaveStatement(parsed, summary.creditPaid) },
                enabled = parsed != null && !statementSaving,
            ) { Text("Salvar previsão") }
            if (creditTotal > 0) {
                TextButton(
                    onClick = { onSaveStatement(summary.expectedCreditCents, !summary.creditPaid) },
                    enabled = !statementSaving,
                ) { Text(if (summary.creditPaid) "Reabrir pagamento" else "Marcar como paga") }
            }
            statementError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        val categories = transactions
            .filter { it.type == TransactionType.EXPENSE }
            .groupingBy { it.category }
            .fold(0L) { total, transaction -> total + transaction.amountCents }
            .entries.sortedByDescending { it.value }
        if (categories.isNotEmpty()) {
            HistoryDetails("Categorias") {
                categories.forEach { (category, amount) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        CategoryTag(category)
                        Text(formatMoney(amount))
                    }
                    SpendingBar(amount, summary.spentCents)
                }
            }
        }
        if (recentMonths.isNotEmpty()) {
            HistoryDetails("Evolução · 6 meses") {
                val summaries = recentMonths.associateBy { it.month }
                val amounts = (5 downTo 0).map { offset ->
                    val sampleMonth = month.minusMonths(offset.toLong())
                    sampleMonth to (summaries[sampleMonth]?.spentCents ?: 0L)
                }
                val max = amounts.maxOf { it.second }
                amounts.forEach { (sampleMonth, amount) ->
                    StatRow(monthLabel(sampleMonth), amount)
                    SpendingBar(amount, max)
                }
            }
        }
        Text("Lançamentos do mês", style = MaterialTheme.typography.titleMedium)
        var selectedCategory by rememberSaveable(month.toString()) { mutableStateOf<String?>(null) }
        var menuOpen by rememberSaveable(month.toString()) { mutableStateOf(false) }
        val availableCategories = transactions.map { it.category }.distinct().sorted()
        val activeCategory = selectedCategory?.takeIf { it in availableCategories }
        if (availableCategories.size > 1) {
            Box {
                OutlinedButton(onClick = { menuOpen = true }) {
                    Text(activeCategory ?: "Todas as categorias")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Todas as categorias") },
                        onClick = {
                            selectedCategory = null
                            menuOpen = false
                        },
                    )
                    availableCategories.forEach { category ->
                        DropdownMenuItem(
                            text = { Text(category) },
                            onClick = {
                                selectedCategory = category
                                menuOpen = false
                            },
                        )
                    }
                }
            }
        }
        val visibleTransactions = if (activeCategory == null || availableCategories.size == 1) {
            transactions
        } else {
            transactions.filter { it.category == activeCategory }
        }
        FinanceCard { TransactionList(visibleTransactions, onEdit) }
    }
}

@Composable
private fun HistoryDetails(title: String, content: @Composable ColumnScope.() -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    FinanceCard {
        Row(Modifier.fillMaxWidth().clickable { expanded = !expanded },
            horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(if (expanded) "−" else "+")
        }
        AnimatedVisibility(expanded) {
            androidx.compose.foundation.layout.Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun StatRow(label: String, amount: Long) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Text(formatMoney(amount), textAlign = TextAlign.End)
    }
}

@Composable
private fun SpendingBar(amount: Long, total: Long) {
    val progress = (amount.toDouble() / total.coerceAtLeast(1).toDouble()).toFloat().coerceIn(0f, 1f)
    LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
    )
}

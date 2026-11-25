package br.com.contasalfa.feature

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.clickable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.Surface
import br.com.contasalfa.app.AlfaTokens
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import br.com.contasalfa.finance.MonthlySummary
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.calculateMonthlyBudget
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun HistoryScreen(
    month: YearMonth,
    onMonthChange: (YearMonth) -> Unit,
    summary: MonthlySummary,
    transactions: List<TransactionEntity>,
    modifier: Modifier = Modifier,
    recentMonths: List<MonthlySummary> = emptyList(),
    onViewTransactions: () -> Unit,
    onSaveStatement: (Long, Boolean) -> Unit,
    onStatementPaid: (Boolean) -> Unit,
    statementSaving: Boolean,
    statementError: String?,
) {
    val today = LocalDate.now()
    val budget = calculateMonthlyBudget(summary, today)
    val latestMonth = maxOf(YearMonth.now(), recentMonths.maxOfOrNull { it.month } ?: month)
    FinanceScreen(title = "Histórico", modifier = modifier) {
        Surface(shape = AlfaTokens.Pill, color = MaterialTheme.colorScheme.surface) {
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
        }
        FinanceCard {
            Text("Sobra do mês", style = MaterialTheme.typography.labelLarge)
            Text(formatMoney(budget.spareCents), style = AlfaTokens.Number,
                color = if (budget.spareCents < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            val scale = maxOf(budget.spendingCents, budget.incomeCents)
            StatRow("Entradas previstas", budget.incomeCents)
            SpendingBar(budget.incomeCents, scale)
            StatRow("Fixos, parcelas e fatura", budget.committedCents)
            StatRow("Dia a dia", budget.everydayCents)
            if (summary.savedCents > 0L) StatRow("Guardado", summary.savedCents)
            StatRow("Saídas realizadas e previstas", budget.spendingCents)
            SpendingBar(budget.spendingCents, scale)
            StatRow("Pode gastar", budget.canSpendCents)
        }
        val creditTotal = budget.statementCents
        HistoryDetails("Fatura · " + formatMoney(creditTotal)) {
            StatRow("Compras lançadas", summary.creditCents)
            StatRow("Não detalhado", budget.statementRemainderCents)
            StatRow("A pagar", if (summary.creditPaid) 0 else creditTotal)
            var expected by rememberSaveable(month.toString(), summary.expectedCreditCents) {
                mutableStateOf(summary.expectedCreditCents.takeIf { it > 0 }?.let(::moneyInput).orEmpty())
            }
            AlfaField(expected, { expected = it }, label = { Text("Valor previsto da fatura") },
                enabled = !statementSaving, singleLine = true)
            var recurring by rememberSaveable(month.toString(), summary.recurringStatement) {
                mutableStateOf(summary.recurringStatement)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(recurring, { recurring = it }, enabled = !statementSaving)
                Text("Repetir nos próximos meses", Modifier.clickable(enabled = !statementSaving) { recurring = !recurring })
            }
            val parsed = if (expected.isBlank()) 0L else parseMoney(expected)
            TextButton(
                onClick = { if (parsed != null) onSaveStatement(parsed, recurring) },
                enabled = parsed != null && !statementSaving,
            ) { Text("Salvar previsão") }
            if (creditTotal > 0) {
                TextButton(
                    onClick = { onStatementPaid(!summary.creditPaid) },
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
            FinanceCard {
                Text("Categorias", style = MaterialTheme.typography.titleMedium)
                Row(Modifier.fillMaxWidth().height(8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    categories.forEachIndexed { index, item ->
                        Box(Modifier.weight(item.value.toFloat()).height(8.dp)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 1f - (index % 4) * .18f), AlfaTokens.Pill))
                    }
                }
                categories.forEach { (category, amount) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        CategoryTag(category)
                        Text(formatMoney(amount))
                    }
                    SpendingBar(amount, budget.realizedSpendingCents)
                }
            }
        }
        if (recentMonths.isNotEmpty()) {
            FinanceCard {
                Text("Saídas previstas e realizadas em 6 meses", style = MaterialTheme.typography.titleMedium)
                val summaries = recentMonths.associateBy { it.month }
                val chartEnd = maxOf(YearMonth.now(), month)
                val amounts = (5 downTo 0).map { offset ->
                    val sampleMonth = chartEnd.minusMonths(offset.toLong())
                    sampleMonth to if (sampleMonth == month) budget.spendingCents
                        else (summaries[sampleMonth]?.let { calculateMonthlyBudget(it, today).spendingCents } ?: 0L)
                }
                val max = amounts.maxOf { it.second }
                StatRow(monthLabel(month), budget.spendingCents)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    amounts.forEach { (sampleMonth, amount) ->
                        val selected = sampleMonth == month
                        Surface(
                            modifier = Modifier.weight(1f).sizeIn(minHeight = 48.dp)
                                .semantics {
                                    contentDescription = "${monthLabel(sampleMonth)}, ${formatMoney(amount)}"
                                },
                            onClick = { onMonthChange(sampleMonth) },
                            shape = MaterialTheme.shapes.medium,
                            color = if (selected) MaterialTheme.colorScheme.secondaryContainer
                                else MaterialTheme.colorScheme.surface,
                        ) {
                        Column(Modifier.padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.height(88.dp), contentAlignment = Alignment.BottomCenter) {
                                val fraction = amount.toFloat() / max.coerceAtLeast(1)
                                Box(Modifier.width(16.dp).height((fraction * 84).coerceAtLeast(3f).dp)
                                    .background(if (amount == 0L) MaterialTheme.colorScheme.outlineVariant
                                    else MaterialTheme.colorScheme.primary.copy(alpha = if (selected) 1f else .55f), AlfaTokens.Pill))
                            }
                            Text(sampleMonth.month.getDisplayName(java.time.format.TextStyle.SHORT, brazil)
                                .trimEnd('.'), style = MaterialTheme.typography.labelSmall)
                        }
                        }
                    }
                }
            }
        }
        TextButton(onClick = onViewTransactions) { Text("Ver lançamentos do mês") }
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

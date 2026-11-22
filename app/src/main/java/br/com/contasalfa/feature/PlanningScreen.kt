package br.com.contasalfa.feature

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import br.com.contasalfa.data.FixedCommitment
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.finance.MonthlySummary
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.parseMoney
import java.time.YearMonth

@Composable
internal fun PlanningScreen(
    summary: MonthlySummary,
    limits: Map<String, Long>,
    transactions: List<TransactionEntity>,
    fixed: List<FixedCommitment>,
    categories: List<String>,
    onMonth: (YearMonth) -> Unit,
    onSaveLimit: (String, Long?) -> Unit,
    onSaveSavings: (Long?, Long) -> Unit,
    onFixedPaid: (String, Boolean) -> Unit,
    onEndFixed: (String) -> Unit,
    onCreateFixed: (String, Long, Boolean) -> Unit,
    saving: Boolean,
    error: String?,
) {
    val month = summary.month
    var editing by rememberSaveable(month.toString()) { mutableStateOf<String?>(null) }
    var creatingFixed by rememberSaveable(month.toString()) { mutableStateOf(false) }
    FinanceScreen(title = "Planejar") {
        MonthPill(month, onMonth)
        FixedCard(fixed, true, {}, { creatingFixed = true }, onFixedPaid, onEndFixed)
        if (fixed.isNotEmpty()) Text("Fixos entram na projeção. A marcação de pago acompanha o compromisso no mês.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SectionCard {
            SectionHeading("Limites do dia a dia", Icons.Default.DateRange, "Adicionar") { editing = "" }
            OverviewLine("Limite do mês", "Soma dos limites por categoria", formatMoney(limits.values.sum()), total = true)
            summary.limitCents?.takeIf { limits.isEmpty() }?.let { previous ->
                Text("Limite anterior: ${formatMoney(previous)}. Distribua esse valor entre as categorias que quiser.")
            }
            limits.forEach { (name, limit) ->
                key(name) {
                    val entries = categoryExpenses(transactions, name)
                    LimitRow(name, entries.sumOf { it.amountCents }, limit, entries)
                    TextButton(onClick = { editing = name }) { Text("Ajustar $name") }
                }
            }
        }
        SavingsSettings(month, summary.savingsTargetCents, summary.savedCents, saving, onSaveSavings)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    if (creatingFixed) FixedDialog({ creatingFixed = false }) { name, cents, income ->
        onCreateFixed(name, cents, income)
        creatingFixed = false
    }
    editing?.let { initial ->
        var name by rememberSaveable(initial) { mutableStateOf(initial) }
        var amount by rememberSaveable(initial) { mutableStateOf(limits[initial]?.let(::moneyInput).orEmpty()) }
        val value = parseMoney(amount)
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Limite por categoria") },
            text = {
                Column {
                    if (initial.isEmpty()) {
                        OutlinedTextField(name, { name = it }, label = { Text("Categoria") }, singleLine = true)
                        categories.filter { it.isNotBlank() && it != "Sem categoria" }.take(6).forEach { category ->
                            TextButton(onClick = { name = category }) { Text(category) }
                        }
                    } else Text(initial)
                    OutlinedTextField(amount, { amount = it }, label = { Text("Limite em reais") },
                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    if (initial.isNotEmpty()) TextButton(enabled = !saving, onClick = {
                        onSaveLimit(initial, null)
                        editing = null
                    }) { Text("Remover limite") }
                }
            },
            confirmButton = { TextButton(enabled = !saving && value != null && name.isNotBlank(), onClick = {
                value?.let { onSaveLimit(name.trim(), it) }
                editing = null
            }) { Text("Salvar") } },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun SavingsSettings(
    month: YearMonth, target: Long?, saved: Long, busy: Boolean, onSave: (Long?, Long) -> Unit,
) {
    var targetInput by rememberSaveable(month.toString(), target) { mutableStateOf(target?.let(::moneyInput).orEmpty()) }
    var savedInput by rememberSaveable(month.toString(), saved) { mutableStateOf(moneyInput(saved)) }
    val parsedTarget = parseMoney(targetInput)
    val parsedSaved = if (savedInput.isBlank() || savedInput.trim() in listOf("0", "0,00", "0.00")) 0L
        else parseMoney(savedInput)
    SectionCard {
        Text("Meta de dinheiro guardado", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(targetInput, { targetInput = it }, label = { Text("Meta opcional") },
            singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        OutlinedTextField(savedInput, { savedInput = it }, label = { Text("Já guardei no mês") },
            singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            supportingText = { Text("Esse valor é separado do dinheiro disponível.") })
        Button(
            onClick = { parsedSaved?.let { onSave(parsedTarget, it) } },
            enabled = !busy && parsedSaved != null && (targetInput.isBlank() || parsedTarget != null),
        ) { Text("Salvar reserva") }
    }
}

package br.com.contasalfa.feature

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.lerp
import br.com.contasalfa.app.incomeAccent
import br.com.contasalfa.data.FixedCommitment
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.parseMoney

@Composable
internal fun FixedCard(
    items: List<FixedCommitment>,
    planning: Boolean,
    onManage: () -> Unit,
    onAdd: () -> Unit,
    onPaid: (String, Boolean) -> Unit,
    onEnd: ((String) -> Unit)? = null,
    statementCents: Long = 0,
    statementPaid: Boolean = false,
    onStatementPaid: (Boolean) -> Unit = {},
    busy: Boolean = false,
) {
    var ending by rememberSaveable { mutableStateOf<String?>(null) }
    SectionCard {
        SectionHeading(if (planning) "Fixos e salário" else "Fixos por mês", Icons.Default.Refresh,
            if (planning) "Novo" else "Gerenciar", if (planning) onAdd else onManage)
        if (planning) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(true, false).forEach { income ->
                Surface(Modifier.weight(1f), shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.padding(12.dp)) {
                        Text(if (income) "Entra por mês" else "Sai por mês",
                            style = MaterialTheme.typography.labelMedium)
                        val total = items.filter { it.income == income && it.installment == null }.sumOf { it.cents }
                        Text(formatMoney(total + if (income) 0 else statementCents),
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        if (items.isEmpty() && statementCents == 0L) {
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Refresh, null, Modifier.size(22.dp))
                    }
                }
                Text("Nenhum fixo cadastrado", fontWeight = FontWeight.Bold)
                Text("Comece pelo salário, aluguel ou assinaturas.", textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Button(onClick = onAdd, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.onSurface,
                    contentColor = MaterialTheme.colorScheme.surface)) { Text("+ Novo fixo") }
        }
        if (statementCents > 0) {
            FixedPaymentRow("Fatura do cartão", formatMoney(statementCents), statementPaid, !busy, onStatementPaid)
        }
        items.forEach { item ->
            key(item.id) {
                val installment = item.installment
                val subtitle = (if (item.income) "+" else "−") + formatMoney(item.cents)
                val detail = if (installment == null) subtitle else "Parcela $installment · $subtitle"
                val title = item.name
                FixedPaymentRow(title, detail, item.settled || installment != null && statementPaid,
                    !busy && (installment == null || !statementPaid), { onPaid(item.id, it) },
                    onEnd = if (onEnd != null && installment == null) ({ ending = item.id }) else null)
            }
        }
    }
    ending?.let { id ->
        AlertDialog(
            onDismissRequest = { ending = null },
            title = { Text("Encerrar o fixo?") },
            text = { Text("Ele sai do planejamento deste mês em diante.") },
            confirmButton = { TextButton(onClick = { onEnd?.invoke(id); ending = null }) { Text("Encerrar") } },
            dismissButton = { TextButton(onClick = { ending = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
internal fun FixedPaymentRow(
    name: String, detail: String, paid: Boolean, enabled: Boolean, onPaid: (Boolean) -> Unit,
    onEnd: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val settledColor = incomeAccent()
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (paid) lerp(colors.surface, settledColor, .09f) else colors.surfaceContainer,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name, fontWeight = FontWeight.SemiBold)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                Text(if (paid) "Pago" else "Pendente", style = MaterialTheme.typography.labelSmall,
                    color = if (paid) settledColor else colors.onSurfaceVariant)
            }
            Checkbox(
                paid, onPaid, enabled = enabled,
                colors = CheckboxDefaults.colors(checkedColor = settledColor, checkmarkColor = colors.surface),
                modifier = Modifier.semantics {
                    contentDescription = if (paid) "Reabrir pagamento: $name" else "Marcar como pago: $name"
                },
            )
            if (onEnd != null) TextButton(onClick = onEnd, enabled = enabled) { Text("Encerrar") }
        }
    }
}

@Composable
internal fun FixedDialog(onClose: () -> Unit, onSave: (String, Long, Boolean) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var income by rememberSaveable { mutableStateOf(false) }
    val value = parseMoney(amount)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Novo fixo mensal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AlfaSegments(listOf("Gasto", "Receita"), if (income) 1 else 0) { income = it == 1 }
                AlfaField(name, { name = it }, label = { Text("Nome") }, singleLine = true)
                AlfaField(amount, { amount = it }, label = { Text("Valor em reais") }, singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal))
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank() && value != null, onClick = {
            value?.let { onSave(name.trim(), it, income) }
        }) { Text("Salvar") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } },
    )
}

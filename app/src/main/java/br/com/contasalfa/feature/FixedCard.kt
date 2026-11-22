package br.com.contasalfa.feature

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
) {
    var ending by rememberSaveable { mutableStateOf<String?>(null) }
    SectionCard {
        SectionHeading(if (planning) "Fixos e salário" else "Fixos do mês", Icons.Default.Refresh,
            if (planning) "Novo" else "Gerenciar", if (planning) onAdd else onManage)
        if (planning) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(true, false).forEach { income ->
                Surface(Modifier.weight(1f), shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.padding(12.dp)) {
                        Text(if (income) "Entra por mês" else "Sai por mês",
                            style = MaterialTheme.typography.labelMedium)
                        Text(formatMoney(items.filter { it.income == income }.sumOf { it.cents }),
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        if (items.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Nenhum fixo cadastrado", fontWeight = FontWeight.Bold)
                Text("Comece pelo salário, aluguel ou assinaturas.", textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Button(onClick = onAdd, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.onSurface,
                    contentColor = MaterialTheme.colorScheme.surface)) { Text("+ Novo fixo") }
        }
        items.forEach { item ->
            key(item.id) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.name, fontWeight = FontWeight.SemiBold)
                        Text((if (item.income) "+" else "−") + formatMoney(item.cents),
                            style = MaterialTheme.typography.bodySmall)
                    }
                    Checkbox(item.settled, { onPaid(item.id, it) })
                    if (onEnd != null) TextButton(onClick = { ending = item.id }) { Text("Encerrar") }
                }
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
                OutlinedTextField(name, { name = it }, label = { Text("Nome") }, singleLine = true)
                OutlinedTextField(amount, { amount = it }, label = { Text("Valor em reais") }, singleLine = true,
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

package br.com.contasalfa.feature

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import br.com.contasalfa.finance.parseMoney
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.ResolverStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEditorScreen(
    transaction: TransactionEntity?,
    initialType: TransactionType,
    onSave: (amountCents: Long, description: String, type: TransactionType, date: LocalDate, category: String) -> Unit,
    onDelete: (() -> Unit)?,
    onCancel: () -> Unit,
    saving: Boolean,
    error: String?,
    modifier: Modifier = Modifier,
    savedCategories: List<String> = emptyList(),
) {
    val id = transaction?.id
    var amount by rememberSaveable(id) {
        mutableStateOf(transaction?.amountCents?.let(::moneyInput).orEmpty())
    }
    var description by rememberSaveable(id) { mutableStateOf(transaction?.description.orEmpty()) }
    var type by rememberSaveable(id, initialType) { mutableStateOf(transaction?.type ?: initialType) }
    var date by rememberSaveable(id) {
        val initialDate = transaction?.dateEpochDay?.let(LocalDate::ofEpochDay) ?: LocalDate.now()
        mutableStateOf(initialDate.format(transactionDateFormat))
    }
    var category by rememberSaveable(id) { mutableStateOf(transaction?.category.orEmpty()) }
    var submitted by rememberSaveable(id) { mutableStateOf(false) }
    var confirmingDeletion by rememberSaveable(id) { mutableStateOf(false) }
    var choosingDate by rememberSaveable(id) { mutableStateOf(false) }

    val parsedAmount = parseMoney(amount)?.takeIf { it > 0 }
    val parsedDate = runCatching {
        LocalDate.parse(date.trim(), transactionDateFormat.withResolverStyle(ResolverStyle.STRICT))
    }.getOrNull()

    Column(modifier.fillMaxSize().imePadding()) {
        FinanceScreen(
            title = if (transaction == null) "Novo lançamento" else "Editar lançamento",
            modifier = Modifier.weight(1f),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = type == TransactionType.EXPENSE,
                    onClick = { type = TransactionType.EXPENSE },
                    label = { Text("Despesa") },
                    enabled = !saving,
                )
                FilterChip(
                    selected = type == TransactionType.INCOME,
                    onClick = { type = TransactionType.INCOME },
                    label = { Text("Entrada") },
                    enabled = !saving,
                )
            }
            FinanceCard {
                Text("Valor", style = MaterialTheme.typography.labelLarge)
                BasicTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    enabled = !saving,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.headlineLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { field ->
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("R$", style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary)
                            androidx.compose.foundation.layout.Box {
                                if (amount.isEmpty()) Text("0,00", style = MaterialTheme.typography.headlineLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                field()
                            }
                        }
                    },
                )
                if (submitted && parsedAmount == null) {
                    Text("Digite um valor maior que zero.", color = MaterialTheme.colorScheme.error)
                }
            }
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Descrição") },
                enabled = !saving,
                singleLine = true,
                isError = submitted && description.isBlank(),
                supportingText = {
                    if (submitted && description.isBlank()) Text("Digite uma descrição.")
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Text("Categoria", style = MaterialTheme.typography.titleSmall)
            val presets = if (type == TransactionType.INCOME) {
                listOf("Salário", "Freela", "Outras entradas")
            } else {
                listOf("Alimentação", "Transporte", "Casa", "Compras", "Faturas", "Lazer")
            }
            val options = (listOf(category.trim()) + savedCategories + presets)
                .filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                options.forEach { name ->
                    CategoryTag(name, name.equals(category.trim(), ignoreCase = true)) { if (!saving) category = name }
                }
            }
            OutlinedTextField(
                value = category,
                onValueChange = { category = it },
                label = { Text("Categoria ou nova tag") },
                enabled = !saving,
                singleLine = true,
                isError = submitted && category.isBlank(),
                supportingText = {
                    if (submitted && category.isBlank()) Text("Digite uma categoria.")
                },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = date,
                onValueChange = { date = it },
                label = { Text("Data") },
                trailingIcon = {
                    TextButton(onClick = { choosingDate = true }, enabled = !saving) {
                        Text("Calendário")
                    }
                },
                supportingText = {
                    Text(if (submitted && parsedDate == null) "Digite uma data válida (DD/MM/AAAA)." else "DD/MM/AAAA")
                },
                isError = submitted && parsedDate == null,
                enabled = !saving,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        Surface(color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
            Button(
                onClick = {
                    submitted = true
                    if (parsedAmount != null && parsedDate != null && description.isNotBlank() && category.isNotBlank()) {
                        onSave(parsedAmount, description.trim(), type, parsedDate, category.trim())
                    }
                },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (saving) "Salvando…" else "Salvar lançamento") }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onCancel, enabled = !saving) { Text("Cancelar") }
                if (onDelete != null) {
                    TextButton(onClick = { confirmingDeletion = true }, enabled = !saving) {
                        Text("Excluir", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        }
    }
    if (choosingDate) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = (parsedDate ?: LocalDate.now())
                .takeIf { it.year in 1900..2100 }
                ?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
            yearRange = 1900..2100,
        )
        DatePickerDialog(
            onDismissRequest = { choosingDate = false },
            confirmButton = {
                TextButton(
                    enabled = datePickerState.selectedDateMillis != null,
                    onClick = {
                        datePickerState.selectedDateMillis?.let {
                            date = Instant.ofEpochMilli(it).atOffset(ZoneOffset.UTC).toLocalDate()
                                .format(transactionDateFormat)
                        }
                        choosingDate = false
                    },
                ) { Text("Selecionar") }
            },
            dismissButton = {
                TextButton(onClick = { choosingDate = false }) { Text("Cancelar") }
            },
        ) { DatePicker(state = datePickerState) }
    }
    if (confirmingDeletion && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmingDeletion = false },
            title = { Text("Excluir lançamento?") },
            text = { Text("O lançamento será removido do histórico e dos totais do mês.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmingDeletion = false
                    onDelete()
                }) { Text("Excluir", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDeletion = false }) { Text("Cancelar") }
            },
        )
    }
}

internal fun moneyInput(cents: Long): String =
    BigDecimal.valueOf(cents, 2).toPlainString().replace('.', ',')

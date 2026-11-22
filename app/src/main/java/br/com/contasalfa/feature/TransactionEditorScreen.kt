package br.com.contasalfa.feature

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import br.com.contasalfa.app.AlfaTokens
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import br.com.contasalfa.finance.formatMoney
import java.math.BigDecimal
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.ResolverStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEditorScreen(
    transaction: TransactionEntity?,
    initialType: TransactionType,
    onSave: (Long, String, TransactionType, LocalDate, String, LocalDate?, Int) -> Unit,
    onDelete: (() -> Unit)?,
    onCancel: () -> Unit,
    saving: Boolean,
    error: String?,
    savedCategories: List<String> = emptyList(),
    installmentCount: Int = 1,
) {
    val id = transaction?.id
    val today = LocalDate.now()
    var type by rememberSaveable(id, initialType) { mutableStateOf(transaction?.type ?: initialType) }
    var amount by rememberSaveable(id) { mutableStateOf(transaction?.amountCents?.toString().orEmpty()) }
    var description by rememberSaveable(id) { mutableStateOf(transaction?.description.orEmpty()) }
    var category by rememberSaveable(id) {
        mutableStateOf(transaction?.category?.takeUnless { it == "Sem categoria" }.orEmpty())
    }
    var date by rememberSaveable(id) {
        mutableStateOf((transaction?.let { LocalDate.ofEpochDay(it.purchaseDay ?: it.dateEpochDay) }
            ?: today).format(transactionDateFormat))
    }
    var pickingDate by rememberSaveable(id) { mutableStateOf(false) }
    var credit by rememberSaveable(id) { mutableStateOf(transaction?.creditGroup != null) }
    var due by rememberSaveable(id) {
        mutableStateOf((transaction?.takeIf { it.creditGroup != null }?.let {
            LocalDate.ofEpochDay(it.dateEpochDay)
        } ?: today.plusMonths(1)).format(transactionDateFormat))
    }
    var installments by rememberSaveable(id) { mutableStateOf(installmentCount.toString()) }
    var details by rememberSaveable(id) { mutableStateOf(false) }
    var delete by rememberSaveable(id) { mutableStateOf(false) }
    var submitted by rememberSaveable(id) { mutableStateOf(false) }
    val isCredit = credit && type == TransactionType.EXPENSE
    val parsedAmount = amount.toLongOrNull()?.takeIf { it > 0 }
    val purchase = readDate(date)
    val firstDue = if (isCredit) readDate(due) else null
    val count = if (isCredit) installments.toIntOrNull() else 1
    val validCredit = !isCredit || (firstDue != null && purchase != null && firstDue >= purchase &&
        count != null && count in 1..60 && parsedAmount != null && parsedAmount >= count)
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    fun submit() {
        submitted = true
        if (saving) return
        if (parsedAmount == null || purchase == null || !validCredit || count == null) {
            if (purchase == null || !validCredit) details = true
            return
        }
        keyboard?.hide()
        onSave(parsedAmount, description, type, purchase, category, firstDue, count)
    }

    LaunchedEffect(id) {
        if (id == null) {
            focus.requestFocus()
            keyboard?.show()
        }
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).imePadding(),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AlfaSegments(listOf("Gasto", "Receita"), if (type == TransactionType.EXPENSE) 0 else 1,
                enabled = !saving) { type = if (it == 0) TransactionType.EXPENSE else TransactionType.INCOME }
            BasicTextField(
                value = amount,
                onValueChange = { amount = it.filter { char -> char in '0'..'9' }.trimStart('0').take(11) },
                visualTransformation = CentMask,
                textStyle = AlfaTokens.Number.copy(color = MaterialTheme.colorScheme.onSurface, fontSize = 42.sp),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                decorationBox = { field ->
                    Row {
                        Text("R$ ", style = MaterialTheme.typography.headlineMedium)
                        Box {
                            if (amount.isEmpty()) Text("0,00", style = MaterialTheme.typography.headlineMedium)
                            field()
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                singleLine = true,
                enabled = !saving,
            )
            if (submitted && parsedAmount == null) Text("Informe um valor maior que zero.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = { keyboard?.hide(); pickingDate = true }, enabled = !saving,
                    label = { Text(if (purchase == today) "Hoje" else date) })
                TextButton(onClick = { details = !details }, enabled = !saving) {
                    Text(if (details) "Ocultar detalhes" else "Detalhes")
                }
            }
            if (details) {
                OutlinedTextField(description, { description = it }, label = { Text("Descrição") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !saving)
                val tags = (savedCategories + if (type == TransactionType.EXPENSE) {
                    listOf("Alimentação", "Transporte", "Casa", "Compras")
                } else listOf("Salário", "Freela")).filter { it != "Sem categoria" }.distinct()
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    tags.forEach { tag -> CategoryTag(tag, tag == category) { if (!saving) category = tag } }
                }
                OutlinedTextField(category, { category = it }, label = { Text("Categoria") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !saving)
                if (type == TransactionType.EXPENSE) {
                    FilterChip(credit, { credit = !credit }, { Text("Crédito") }, enabled = !saving)
                }
                if (isCredit) {
                    OutlinedTextField(due, { due = it }, label = { Text("Primeiro vencimento · DD/MM/AAAA") },
                        modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !saving)
                    OutlinedTextField(installments, { installments = it.filter(Char::isDigit).take(2) },
                        label = { Text("Parcelas") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !saving)
                    Text("Cada parcela entra no mês do vencimento.", style = MaterialTheme.typography.bodySmall)
                    if (submitted && !validCredit) Text(
                        "Confira o vencimento e o número de parcelas (1 a 60).",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        Button(onClick = { submit() }, enabled = !saving, modifier = Modifier.fillMaxWidth()) {
            Text(if (saving) "Salvando" else "Salvar")
        }
        if (onDelete != null) {
            Row {
                TextButton(onClick = onCancel, enabled = !saving) { Text("Fechar") }
                TextButton(onClick = { delete = true }, enabled = !saving) { Text("Excluir") }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
    if (pickingDate) {
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = (purchase ?: today).atStartOfDay(ZoneOffset.UTC)
                .toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(enabled = picker.selectedDateMillis != null, onClick = {
                    picker.selectedDateMillis?.let {
                        date = Instant.ofEpochMilli(it).atOffset(ZoneOffset.UTC).toLocalDate()
                            .format(transactionDateFormat)
                    }
                    pickingDate = false
                }) { Text("Selecionar") }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text("Cancelar") } },
        ) { DatePicker(picker) }
    }
    if (delete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { delete = false },
            title = { Text("Excluir lançamento?") },
            text = { Text(if (installmentCount > 1) "Todas as parcelas serão removidas." else "O lançamento será removido do mês.") },
            confirmButton = { TextButton(onClick = { delete = false; onDelete() }) { Text("Excluir") } },
            dismissButton = { TextButton(onClick = { delete = false }) { Text("Cancelar") } },
        )
    }
}

private object CentMask : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val cents = text.text.toLongOrNull() ?: return TransformedText(text, OffsetMapping.Identity)
        val display = formatMoney(cents).substringAfter("R$").trim()
        val digits = display.indices.filter { display[it].isDigit() }
        val leading = (digits.size - text.length).coerceAtLeast(0)
        return TransformedText(AnnotatedString(display), object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                if (offset == text.length) display.length
                else digits.getOrNull(leading + offset) ?: 0

            override fun transformedToOriginal(offset: Int): Int =
                (digits.count { it < offset } - leading).coerceIn(0, text.length)
        })
    }
}

private fun readDate(value: String): LocalDate? = runCatching {
    LocalDate.parse(value.trim(), transactionDateFormat.withResolverStyle(ResolverStyle.STRICT))
        .takeIf { it.year in 1900..2100 }
}.getOrNull()

internal fun moneyInput(cents: Long): String =
    BigDecimal.valueOf(cents, 2).toPlainString().replace('.', ',')

package br.com.contasalfa.feature

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Info
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import br.com.contasalfa.finance.parseMoney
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
    val amount = rememberSaveable(id) { mutableStateOf(transaction?.amountCents?.let(::moneyInput).orEmpty()) }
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
    val purchase = remember(date) { readDate(date) }
    val firstDue = remember(isCredit, due) { if (isCredit) readDate(due) else null }
    val count = if (isCredit) installments.toIntOrNull() else 1
    val validCredit = !isCredit || (firstDue != null && purchase != null && firstDue >= purchase &&
        count != null && count in 1..60)
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    val scanScope = rememberCoroutineScope()
    var scanning by remember { mutableStateOf(false) }
    var scanMessage by rememberSaveable(id) { mutableStateOf<String?>(null) }
    val pickReceipt = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scanning = true
            scanMessage = null
            scanScope.launch {
                try {
                    val draft = readReceipt(context, uri)
                    val recognizedAmount = draft.amount
                    if (recognizedAmount != null) amount.value = moneyInput(recognizedAmount)
                    if (draft.description.isNotBlank()) description = draft.description
                    draft.date?.let { date = it.format(transactionDateFormat) }
                    details = draft.description.isNotBlank() || details
                    scanMessage = if (recognizedAmount == null) "Total incerto. Preencha o valor e confira os dados."
                        else "Confira os dados do comprovante antes de salvar."
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    scanMessage = "Não consegui ler a imagem. Tente uma foto nítida ou preencha à mão."
                } catch (_: UnsatisfiedLinkError) {
                    scanMessage = "Leitura de comprovantes indisponível neste aparelho."
                } finally {
                    scanning = false
                }
            }
        }
    }

    fun submit() {
        submitted = true
        if (saving || scanning) return
        val parsedAmount = parseMoney(amount.value)
        if (parsedAmount == null || purchase == null || !validCredit || count == null || parsedAmount < count) {
            if (purchase == null || !validCredit || isCredit && parsedAmount != null) details = true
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

    Column(Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AlfaSegments(listOf("Gasto", "Receita"), if (type == TransactionType.EXPENSE) 0 else 1,
                enabled = !saving && !scanning) { type = if (it == 0) TransactionType.EXPENSE else TransactionType.INCOME }
            AmountField(amount, focus, saving || scanning, submitted, count, ::submit)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = { keyboard?.hide(); pickingDate = true }, enabled = !saving && !scanning,
                    leadingIcon = { Icon(Icons.Outlined.DateRange, null, Modifier.size(16.dp)) },
                    label = { Text(if (purchase == today) "Hoje" else date) })
                TextButton(onClick = { details = !details }, enabled = !saving) {
                    Text(if (details) "Ocultar detalhes" else "Detalhes")
                }
            }
            if (id == null && type == TransactionType.EXPENSE) {
                OutlinedButton(
                    onClick = { keyboard?.hide(); pickReceipt.launch("image/*") },
                    enabled = !saving && !scanning, modifier = Modifier.fillMaxWidth(),
                ) { Text(if (scanning) "Lendo comprovante…" else "Ler foto do comprovante") }
            }
            scanMessage?.let { message ->
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.secondaryContainer) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Info, null, Modifier.size(18.dp))
                        Text(message, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (savedCategories.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    savedCategories.forEach { tag ->
                        CategoryTag(tag, tag == category) { if (!saving) category = if (category == tag) "" else tag }
                    }
                }
            }
            if (details) {
                AlfaField(description, { description = it }, label = { Text("Descrição") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !saving)
                AlfaField(category, { category = it }, label = { Text("Categoria") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !saving)
                if (type == TransactionType.EXPENSE) {
                    FilterChip(credit, { credit = !credit }, { Text("Crédito") }, enabled = !saving)
                }
                if (isCredit) {
                    AlfaField(due, { due = it }, label = { Text("Primeiro vencimento · DD/MM/AAAA") },
                        modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !saving)
                    AlfaField(installments, { installments = it.filter(Char::isDigit).take(2) },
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
        SheetButton(onClick = { submit() }, enabled = !saving && !scanning && validCredit &&
            purchase != null && count != null && (parseMoney(amount.value) ?: 0L) >= count) {
            Text(if (saving) "Salvando" else "Salvar")
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TextButton(onClick = onCancel, enabled = !saving) { Text("Cancelar") }
            if (onDelete != null) TextButton(onClick = { delete = true }, enabled = !saving) { Text("Excluir") }
        }
    }
    if (pickingDate) {
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = (purchase ?: today).atStartOfDay(ZoneOffset.UTC)
                .toInstant().toEpochMilli(),
        )
        ArcanumSheet(
            onDismissRequest = { pickingDate = false },
            title = { Text("Data do lançamento") },
            text = { DatePicker(picker, title = null, headline = null) },
            confirmButton = {
                SheetButton(enabled = picker.selectedDateMillis != null, onClick = {
                    picker.selectedDateMillis?.let {
                        date = Instant.ofEpochMilli(it).atOffset(ZoneOffset.UTC).toLocalDate()
                            .format(transactionDateFormat)
                    }
                    pickingDate = false
                }) { Text("Selecionar") }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text("Cancelar") } },
        )
    }
    if (delete && onDelete != null) {
        ArcanumSheet(
            onDismissRequest = { delete = false },
            title = { Text("Excluir lançamento?") },
            text = { Text(if (installmentCount > 1) "Todas as parcelas serão removidas." else "O lançamento será removido do mês.") },
            confirmButton = { SheetButton(onClick = { delete = false; onDelete() }, destructive = true) { Text("Excluir") } },
            dismissButton = { TextButton(onClick = { delete = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun AmountField(
    amount: MutableState<String>,
    focus: FocusRequester,
    saving: Boolean,
    submitted: Boolean,
    count: Int?,
    onSubmit: () -> Unit,
) {
    val value = amount.value
    BasicTextField(
        value = value,
        onValueChange = { amount.value = it },
        textStyle = AlfaTokens.Number.copy(color = MaterialTheme.colorScheme.onSurface, fontSize = 42.sp),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { field ->
            Surface(
                shape = AlfaTokens.Card,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("R$  ", style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Box {
                    if (value.isEmpty()) Text("0,00", style = AlfaTokens.Number.copy(fontSize = 42.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    field()
                }
            }
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onSubmit() }),
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
        singleLine = true,
        enabled = !saving,
    )
    if (submitted) {
        val cents = remember(value) { parseMoney(value) }
        if (cents == null) Text("Informe um valor maior que zero.", color = MaterialTheme.colorScheme.error)
        else if (count != null && cents < count) {
    Text("O valor deve cobrir ao menos um centavo por parcela.", color = MaterialTheme.colorScheme.error)
        }
    }
}

private fun readDate(value: String): LocalDate? = runCatching {
    LocalDate.parse(value.trim(), transactionDateFormat.withResolverStyle(ResolverStyle.STRICT))
        .takeIf { it.year in 1900..2100 }
}.getOrNull()

internal fun moneyInput(cents: Long): String =
    BigDecimal.valueOf(cents, 2).toPlainString().replace('.', ',')

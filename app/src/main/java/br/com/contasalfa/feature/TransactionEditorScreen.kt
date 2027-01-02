package br.com.contasalfa.feature

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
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
import br.com.contasalfa.app.incomeAccent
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
import br.com.contasalfa.data.BankCard
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.financingTotal
import br.com.contasalfa.finance.installmentAmounts
import br.com.contasalfa.data.TransactionType
import br.com.contasalfa.finance.parseMoney
import java.math.BigDecimal
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.ResolverStyle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun TransactionEditorScreen(
    transaction: TransactionEntity?,
    initialType: TransactionType,
    onSave: (Long, String, TransactionType, LocalDate, String, LocalDate?, Int) -> Unit,
    onDelete: (() -> Unit)?,
    onCancel: () -> Unit,
    saving: Boolean,
    error: String?,
    savedCategories: List<String> = emptyList(),
    installmentCount: Int = 1,
    cards: List<BankCard> = emptyList(),
    invoiceSnapshot: br.com.contasalfa.data.CardSnapshot = br.com.contasalfa.data.CardSnapshot(),
    suggestions: br.com.contasalfa.finance.TransactionSuggestions? = null,
    onFrequent: (TransactionEntity) -> Unit = {},
    onSaveCard: ((String, Long, Int, LocalDate, String, String) -> Unit)? = null,
    initialCardId: String? = null,
) {
    val id = transaction?.id
    val today = br.com.contasalfa.DemoEnvironment.today()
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
    var credit by rememberSaveable(id, initialCardId) {
        mutableStateOf(transaction?.creditGroup != null || initialCardId != null)
    }
    var due by rememberSaveable(id) {
        mutableStateOf((transaction?.takeIf { it.creditGroup != null }?.let {
            LocalDate.ofEpochDay(it.dateEpochDay)
        } ?: today.plusMonths(1)).format(transactionDateFormat))
    }
    var installments by rememberSaveable(id) { mutableStateOf(installmentCount.toString()) }
    var details by rememberSaveable(id) { mutableStateOf(true) }
    var delete by rememberSaveable(id) { mutableStateOf(false) }
    var submitted by rememberSaveable(id) { mutableStateOf(false) }
    var cardId by rememberSaveable(id, initialCardId) { mutableStateOf(initialCardId) }
    var byParcel by rememberSaveable(id) { mutableStateOf(false) }
    var chooseCard by rememberSaveable(id) { mutableStateOf(false) }
    var chooseCount by rememberSaveable(id) { mutableStateOf(false) }
    val selectedCard = cards.firstOrNull { it.id == cardId }
    val isCredit = credit && type == TransactionType.EXPENSE
    val purchase = remember(date) { readDate(date) }
    val firstDue = remember(isCredit, due, selectedCard) { if (isCredit && selectedCard == null) readDate(due) else null }
    val count = if (isCredit) installments.toIntOrNull() else 1
    val firstInvoice = if (isCredit && selectedCard != null && purchase != null)
        invoiceSnapshot.purchaseStart(selectedCard, purchase, br.com.contasalfa.DemoEnvironment.today()) else null
    val conflict = if (firstInvoice != null && selectedCard != null && count != null && count in 1..60)
        invoiceSnapshot.lockedMonth(selectedCard.id, List(count) { firstInvoice.plusMonths(it.toLong()) }) else null
    val validCredit = !isCredit || (conflict == null && count != null && count in 1..(if (id == null) 24 else 60) &&
        (selectedCard != null || firstDue != null && purchase != null && firstDue >= purchase))
    val total = parseMoney(amount.value)?.let { value ->
        financingTotal(value, count ?: 1, isCredit && byParcel)
    }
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
        val parsedAmount = total
        if (parsedAmount == null || purchase == null || !validCredit || count == null || parsedAmount < count) {
            if (purchase == null || !validCredit || isCredit && parsedAmount != null) details = true
            return
        }
        keyboard?.hide()
        if (isCredit && selectedCard != null && onSaveCard != null) {
            onSaveCard(selectedCard.id, parsedAmount, count, purchase, description, category)
        } else {
            val savedCategory = if (type == TransactionType.EXPENSE) category
                else transaction?.takeIf { it.type == TransactionType.INCOME }?.category.orEmpty()
            onSave(parsedAmount, description, type, purchase, savedCategory, firstDue, count)
        }
    }

    LaunchedEffect(id) {
        if (id == null) {
            focus.requestFocus()
            keyboard?.show()
        }
    }

    Column(Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically) {
            val heading = when {
                id != null -> "Editar lançamento"
                initialCardId != null && isCredit -> "Nova compra no crédito"
                type == TransactionType.INCOME -> "Nova receita"
                else -> "Novo gasto"
            }
            Text(heading,Modifier.weight(1f),color=MaterialTheme.colorScheme.onSurface,style=MaterialTheme.typography.titleMedium)
            IconButton(onClick = onCancel, enabled = !saving) {
                Icon(Icons.Outlined.Close, "Fechar lançamento")
            }
        }
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AlfaSegments(listOf("Gasto", "Receita"), if (type == TransactionType.EXPENSE) 0 else 1,
                enabled = !saving && !scanning) { type = if (it == 0) TransactionType.EXPENSE else TransactionType.INCOME }
            val valueTint = if (type == TransactionType.INCOME) incomeAccent() else MaterialTheme.colorScheme.error
            AmountField(amount, focus, saving || scanning, submitted, count, valueTint, ::submit)
            if (details) {
                AlfaField(description, { description = it }, label = { Text("Descrição") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !saving)
                val suggested = if (id == null) suggestions?.matching(description, type) else null
                if (suggested != null) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (type == TransactionType.EXPENSE && suggested.category.isNotBlank() && suggested.category != category) AssistChip(
                            onClick = { category = suggested.category }, enabled = !saving,
                            label = { Text("Categoria · ${suggested.category}") }, modifier = Modifier.heightIn(min = 48.dp))
                        if (suggested.amountCents != total) AssistChip(
                            onClick = { amount.value = moneyInput(suggested.amountCents); byParcel = false }, enabled = !saving,
                            label = { Text("Último valor · ${formatMoney(suggested.amountCents)}") }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
                MetricGroup { slot ->
                    if (type == TransactionType.EXPENSE) AlfaField(category, { category = it }, label = { Text("Categoria") },
                        modifier = slot, singleLine = true, enabled = !saving)
                    OutlinedButton(onClick = { keyboard?.hide(); pickingDate = true },
                        enabled = !saving && !scanning, modifier = slot.heightIn(min = 54.dp),
                        shape = MaterialTheme.shapes.medium) {
                        Icon(Icons.Outlined.DateRange, null, Modifier.size(24.dp))
                        Text(if (purchase == today) "Hoje" else date, Modifier.padding(start = 6.dp))
                    }
                }
                if (type == TransactionType.EXPENSE && savedCategories.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        savedCategories.forEach { tag ->
                            CategoryTag(tag, tag == category) { if (!saving) category = if (category == tag) "" else tag }
                        }
                    }
                }
                if (type == TransactionType.EXPENSE) {
                    FormLabel("Forma de pagamento", br.com.contasalfa.app.ArcanumLineIcons.Card)
                    AlfaSegments(listOf("À vista", "Crédito"), if (credit) 1 else 0, !saving) {
                        credit = it == 1
                    }
                    if (credit && cards.isNotEmpty()) AssistChip(
                        onClick = { keyboard?.hide(); chooseCard = true },
                        label = { Text(selectedCard?.name ?: "Selecionar cartão") },
                        enabled = !saving,
                    )
                }
                if (isCredit) {
                    if (selectedCard == null) AlfaField(due, { due = it }, label = { Text("Primeiro vencimento · DD/MM/AAAA") },
                        modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !saving)
                    if (selectedCard == null && due.isNotBlank()) {
                        if (firstDue == null) ReadingNote("Confira o vencimento em DD/MM/AAAA.", warning = true)
                        else if (purchase != null && firstDue < purchase)
                            ReadingNote("O vencimento não pode ser anterior à compra.", warning = true)
                    }
                    ArcanumActionRow("${count ?: 1}x · Parcelas", onClick = {
                        keyboard?.hide()
                        chooseCount = true
                    }, enabled = !saving)
                    AlfaSegments(listOf("Valor total", "Valor da parcela"), if (byParcel) 1 else 0, !saving) {
                        byParcel = it == 1
                    }
                    if (total != null && count != null && count in 1..60 && total >= count) {
                        val amounts = installmentAmounts(total, count).groupingBy { it }.eachCount()
                        val preview = amounts.entries.joinToString(" + ") {
                            "${it.value}x de ${formatMoney(it.key)}"
                        }
                        MovementPanel("Resumo da compra", br.com.contasalfa.app.ArcanumLineIcons.Card,
                            buildList {
                                add("Parcelamento" to preview)
                                if (firstDue != null) {
                                    val schedule = br.com.contasalfa.finance.creditSchedule(total, firstDue, count)
                                    add("Primeiro vencimento" to firstDue.format(transactionDateFormat))
                                    if (count > 1) add("Último vencimento" to schedule.last().first.format(transactionDateFormat))
                                }
                                if (firstInvoice != null) add("Primeira fatura" to monthLabel(firstInvoice))
                            }, "Total da compra" to formatMoney(total))
                    }
                    if (conflict != null) {
                        Text("Reabra a fatura de ${monthLabel(conflict)} para registrar esta compra.", color = MaterialTheme.colorScheme.error)
                    } else if (firstInvoice != null && (total == null || count == null || total < count)) {
                        ReadingNote("Primeira fatura · ${monthLabel(firstInvoice)}")
                    }
                    if (submitted && !validCredit) Text(
                        "Confira o vencimento e o número de parcelas.",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            MetricGroup { slot ->
                if (!details) AssistChip(onClick = { keyboard?.hide(); pickingDate = true }, enabled = !saving && !scanning,
                    modifier = slot.heightIn(min = 48.dp),
                    leadingIcon = { Icon(Icons.Outlined.DateRange, null, Modifier.size(20.dp)) },
                    label = { Text(if (purchase == today) "Hoje" else date) })
                Box(slot) { DetailSwitch(details, !saving, "Detalhes") { details = !details } }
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
                        Icon(Icons.Outlined.Info, null, Modifier.size(24.dp))
                        Text(message, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            val frequent = suggestions?.frequent.orEmpty()
            if (id == null && frequent.isNotEmpty()) {
                Text("Frequentes", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    frequent.forEach { item ->
                        AssistChip(onClick = { keyboard?.hide(); onFrequent(item) },
                            enabled = !saving && !scanning,
                            label = { Text("${item.description} · ${formatMoney(item.amountCents)} · ${item.category}") },
                            modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        SheetButton(onClick = { submit() }, enabled = !saving && !scanning && validCredit &&
            purchase != null && count != null && (total ?: 0L) >= count) {
            Text(if (saving) "Salvando" else "Salvar")
        }
        MetricGroup { slot ->
            ContextAction(modifier = slot, onClick = onCancel, enabled = !saving) { Text("Cancelar") }
            if (onDelete != null) OutlinedButton(onClick = { delete = true }, enabled = !saving,
                modifier = slot.heightIn(min = 48.dp).testTag("ledger-editor-delete"),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Text("Excluir")
            }
        }
    }
    if (chooseCard) PurchaseCardChoice(cards, cardId, { chooseCard = false }) {
        cardId = it
        chooseCard = false
    }
    if (chooseCount) ArcanumSheet(
        onDismissRequest = { chooseCount = false },
        title = { Text("Número de parcelas") },
        text = {
            val max = if (id == null) 24 else maxOf(24, installmentCount)
            FormLabel(if (byParcel) "Valor por parcela" else "Valor total", br.com.contasalfa.app.ArcanumLineIcons.Card)
            val entered = parseMoney(amount.value)
            entered?.let { Text(formatMoney(it), style = MaterialTheme.typography.titleMedium) }
            val columns = if (compactTextSpace()) 2 else 3
            (1..max).chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { value ->
                        val sum = entered?.let { financingTotal(it, value, byParcel) }
                        val first = sum?.takeIf { it >= value }?.let { installmentAmounts(it, value).first() }
                        val active = count == value
                        val colors = MaterialTheme.colorScheme
                        Surface(onClick = { installments = value.toString(); chooseCount = false },
                            modifier = Modifier.weight(1f).heightIn(min = 56.dp).semantics { selected = active },
                            color = if (active) colors.primary else colors.surfaceContainerHigh,
                            contentColor = if (active) colors.onPrimary else colors.onSurface,
                            shape = MaterialTheme.shapes.medium) {
                            Column(Modifier.padding(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("${value}x", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                    if (active) Icon(br.com.contasalfa.app.ArcanumLineIcons.Check, null, Modifier.size(16.dp))
                                }
                                if (first != null) {
                                    Text(if (byParcel) "Total" else "1ª parcela", style = MaterialTheme.typography.labelSmall)
                                    Text(formatMoney(if (byParcel) checkNotNull(sum) else first), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        },
    )
    if (pickingDate) {
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = (purchase ?: today).atStartOfDay(ZoneOffset.UTC)
                .toInstant().toEpochMilli(),
        )
        var typing by rememberSaveable { mutableStateOf(false) }
        var digits by rememberSaveable { mutableStateOf("") }
        val selectedDay = picker.selectedDateMillis?.let { Instant.ofEpochMilli(it).atOffset(ZoneOffset.UTC).toLocalDate() }
        val typedDay = if (digits.length == 8) readDate("${digits.take(2)}/${digits.substring(2, 4)}/${digits.takeLast(4)}") else null
        val chosen = if (typing) typedDay else selectedDay
        fun showDay(day: LocalDate) {
            val instant = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            picker.selectedDateMillis = instant
            picker.displayedMonthMillis = instant
            typing = false
        }
        ArcanumSheet(
            onDismissRequest = { pickingDate = false },
            title = { Text("Data do lançamento") },
            text = {
                AmountLine("Data selecionada", chosen?.format(transactionDateFormat) ?: "Escolha um dia",
                    if (chosen == today) "Hoje" else chosen?.format(java.time.format.DateTimeFormatter.ofPattern(
                        "EEEE", java.util.Locale.forLanguageTag("pt-BR"))).orEmpty(), strong = true)
                if (typing) {
                    val invalid = digits.length == 8 && typedDay == null
                    OutlinedTextField(digits, { digits = it.filter { c -> c in '0'..'9' }.take(8) },
                        Modifier.fillMaxWidth().testTag("entry-day-input"), singleLine = true,
                        label = { Text("Dia, mês e ano") }, isError = invalid,
                        supportingText = { Text(if (invalid) "Data inválida. Confira o dia, o mês e o ano." else "DDMMAAAA · 8 dígitos") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    ContextAction(modifier = Modifier.fillMaxWidth(), onClick = {
                        typedDay?.let(::showDay) ?: run { typing = false }
                    }) { Text(if (typedDay == null) "Descartar digitação" else "Ver no calendário") }
                } else {
                    ArcanumActionRow("Digitar data") {
                        digits = selectedDay?.format(transactionDateFormat)?.filter(Char::isDigit).orEmpty()
                        typing = true
                    }
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        if (maxWidth < 360.dp) CompactEntryCalendar(picker, chosen)
                        else DatePicker(picker, title = null, headline = null, showModeToggle = false)
                    }
                }
            },
            confirmButton = {
                SheetButton(enabled = chosen != null, onClick = {
                    chosen?.let { date = it.format(transactionDateFormat); pickingDate = false }
                }) { Text("Selecionar") }
            },
            dismissButton = { ContextAction(modifier = Modifier.fillMaxWidth().testTag("cancel-entry-date"), onClick = { pickingDate = false }) { Text("Cancelar") } },
        )
    }
    if (delete && onDelete != null) {
        LedgerDeleteDialog(transaction, installmentCount > 1, groupSize = installmentCount,
            dismiss = { delete = false },
            confirm = { delete = false; onDelete() })
    }
}

@Composable
private fun AmountField(
    amount: MutableState<String>,
    focus: FocusRequester,
    saving: Boolean,
    submitted: Boolean,
    count: Int?,
    tint: androidx.compose.ui.graphics.Color,
    onSubmit: () -> Unit,
) {
    val value = amount.value
    BasicTextField(
        value = value,
        onValueChange = { amount.value = it },
        textStyle = AlfaTokens.Number.copy(color = tint, fontSize = 22.sp, lineHeight = 28.sp),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { field ->
            Surface(
                shape = AlfaTokens.Card,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = androidx.compose.foundation.BorderStroke(1.dp, tint.copy(alpha = .4f)),
            ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("R$ ", style = AlfaTokens.Number.copy(fontSize = 22.sp, lineHeight = 28.sp), color = tint)
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text("0,00", style = AlfaTokens.Number.copy(fontSize = 22.sp, lineHeight = 28.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    field()
                }
                Icon(br.com.contasalfa.app.ArcanumLineIcons.Edit, null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp))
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompactEntryCalendar(picker: DatePickerState, chosen: LocalDate?) {
    val start = Instant.ofEpochMilli(picker.displayedMonthMillis).atOffset(ZoneOffset.UTC).toLocalDate().withDayOfMonth(1)
    fun millis(date: LocalDate) = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val offset = start.dayOfWeek.value % 7
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(enabled = start.minusMonths(1).year in picker.yearRange,
                onClick = { picker.displayedMonthMillis = millis(start.minusMonths(1)) }) {
                Icon(Icons.Outlined.ArrowBack, "Mês anterior")
            }
            Text(monthLabel(java.time.YearMonth.from(start)), Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            IconButton(enabled = start.plusMonths(1).year in picker.yearRange,
                onClick = { picker.displayedMonthMillis = millis(start.plusMonths(1)) }) {
                Icon(Icons.Outlined.ArrowForward, "Próximo mês")
            }
        }
        Row {
            "DSTQQSS".forEach { day ->
                Text(day.toString(), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = colors.onSurfaceVariant)
            }
        }
        repeat((offset + start.lengthOfMonth() + 6) / 7) { week ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { weekday ->
                    val number = week * 7 + weekday - offset + 1
                    if (number !in 1..start.lengthOfMonth()) Spacer(Modifier.weight(1f))
                    else {
                        val date = start.withDayOfMonth(number)
                        val active = date == chosen
                        Surface(onClick = { picker.selectedDateMillis = millis(date) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics {
                                selected = active
                                contentDescription = date.format(transactionDateFormat)
                            }, shape = MaterialTheme.shapes.medium,
                            color = if (active) colors.primary else colors.surface) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(number.toString(), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PurchaseCardChoice(cards: List<BankCard>, cardId: String?, dismiss: () -> Unit, onChoose: (String?) -> Unit) {
    ArcanumSheet(
        onDismissRequest = dismiss,
        title = { Text("Cartão da compra") },
        text = {
            (listOf<BankCard?>(null) + cards).forEach { card ->
                val activeCard = card?.id == cardId
                val colors = MaterialTheme.colorScheme
                Surface(onClick = { onChoose(card?.id) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics { selected = activeCard },
                    shape = MaterialTheme.shapes.large,
                    color = if (activeCard) colors.primary else colors.surfaceContainerHigh,
                    contentColor = if (activeCard) colors.onPrimary else colors.onSurface) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(if (card == null) br.com.contasalfa.app.ArcanumLineIcons.Calendar else br.com.contasalfa.app.ArcanumLineIcons.Card, null)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(card?.name ?: "Sem cartão · vencimento manual", style = MaterialTheme.typography.titleSmall)
                            if (card != null) Text("Fecha dia ${card.closeDay} · Vence dia ${card.dueDay}",
                                style = MaterialTheme.typography.bodySmall)
                        }
                        if (activeCard) Icon(br.com.contasalfa.app.ArcanumLineIcons.Check, "Selecionado")
                    }
                }
            }
        },
    )
}

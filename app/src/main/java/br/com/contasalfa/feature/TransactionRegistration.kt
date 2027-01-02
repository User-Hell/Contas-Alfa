package br.com.contasalfa.feature

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.contasalfa.app.ArcanumLineIcons
import br.com.contasalfa.app.FinanceViewModel
import br.com.contasalfa.data.BankCard
import br.com.contasalfa.data.MAX_CARD_REGISTRATION_INSTALLMENTS
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.TransactionType
import br.com.contasalfa.finance.categorySpending
import br.com.contasalfa.finance.financialCompetence
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.installmentAmounts
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import java.time.LocalDate
import java.time.YearMonth

@Composable
internal fun TransactionRegistration(
    model: FinanceViewModel,
    initialType: TransactionType,
    cards: List<BankCard>,
    initialCardId: String?,
    referenceMonth: YearMonth,
    close: () -> Unit,
) {
    val state by model.editorState.collectAsStateWithLifecycle()
    val configured by model.limitPresentation.collectAsStateWithLifecycle(emptyMap())
    val categories by model.plannedCategories.collectAsStateWithLifecycle()
    val limits by remember(model, referenceMonth) { model.categoryLimits(referenceMonth) }.collectAsStateWithLifecycle(emptyList())
    val ledger by remember(model, referenceMonth) { model.monthLedger(referenceMonth) }.collectAsStateWithLifecycle(null)
    val today = br.com.contasalfa.DemoEnvironment.today()
    val dayLabel = java.time.format.DateTimeFormatter.ofPattern("EEE, dd/MM", java.util.Locale.forLanguageTag("pt-BR"))
    val rules by model.registrationRules.collectAsStateWithLifecycle(br.com.contasalfa.data.RegistrationRules())
    val weekTransactions by remember(model, today) { model.registrationWeek(today) }.collectAsStateWithLifecycle(emptyList())
    var transactionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var cardPurchaseId by rememberSaveable { mutableStateOf<String?>(null) }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }
    val expense = TransactionType.EXPENSE.name
    val income = TransactionType.INCOME.name
    val credit = "credit"
    fun parts(total: Long, count: Int): List<Pair<String, String>> {
        if (count !in 1..MAX_CARD_REGISTRATION_INSTALLMENTS || total < count) return emptyList()
        val amounts = installmentAmounts(total, count)
        return amounts.groupingBy { it }.eachCount().map { (amount, quantity) ->
            (if (quantity == 1) "1 parcela" else "$quantity parcelas") to if (quantity == 1) formatMoney(amount) else "${formatMoney(amount)} cada"
        }
    }
    val parcelOptions = listOf(1, 2, 3, 6, 10).map { RegistrationChoice(it.toString(), "${it}x") } +
        RegistrationChoice("other", "Outro")
    fun pricedOptions(values: List<String>): List<RegistrationChoice> {
        val total = values[1].toLongOrNull() ?: return parcelOptions
        return parcelOptions.map { option ->
            val count = option.value.toIntOrNull()
            option.copy(detail = when {
                count == null -> "2 a $MAX_CARD_REGISTRATION_INSTALLMENTS"
                total < count -> "Valor insuficiente"
                else -> {
                    val amounts = installmentAmounts(total, count)
                    if (amounts.first() == amounts.last()) formatMoney(amounts.first())
                    else "${formatMoney(amounts.first())} na 1ª"
                }
            })
        }
    }
    val isDedicated = initialCardId != null
    var unexpected by rememberSaveable { mutableStateOf(false) }
    if (unexpected) {
        UnexpectedExpenseRegistration(model, close)
        return
    }
    val issuers = cards.map { card ->
        RegistrationChoice(card.id, card.name, ArcanumLineIcons.Card,
            detail = "Fecha dia ${card.closeDay} · Vence dia ${card.dueDay}")
    }
    val steps = if (isDedicated) listOf(
        RegistrationStep("Nome", "Qual é a compra?", placeholder = "Ex.: passagem de ônibus"),
        RegistrationStep("Valor total", "Qual foi o valor total?", RegistrationInput.Money),
        RegistrationStep("Cartão", "Em qual cartão?", RegistrationInput.Choice,
            options = issuers),
        RegistrationStep("Parcelas", "Em quantas parcelas?", RegistrationInput.Choice, shortChoices = true, options = parcelOptions, contextualOptions = ::pricedOptions),
        RegistrationStep("Nº de parcelas", "Quantas parcelas?", RegistrationInput.Quantity, range = 2..MAX_CARD_REGISTRATION_INSTALLMENTS, suffix = "x",
            visible = { it[3] == "other" }),
    ) else listOf(
        RegistrationStep("Tipo", "O que você vai lançar?", RegistrationInput.Choice,
            options = listOf(RegistrationChoice(expense, "Gasto", ArcanumLineIcons.Cart, RegistrationPink, detail = "Pix ou compra no cartão"),
                RegistrationChoice(income, "Receita", ArcanumLineIcons.Cash, RegistrationGreen, detail = "Entrada no extrato"))),
        RegistrationStep("Valor", "Qual foi o valor?", RegistrationInput.Money),
        RegistrationStep("Categoria", "Em qual categoria?", RegistrationInput.Choice, optional = true, hint = "Opcional", allowCustomText = true,
            visible = { it[0] == expense },
            options = categories.filterNot { it == "Sem categoria" }.map { category ->
                val style = configured[br.com.contasalfa.data.limitCategoryKey(category)]
                val icon = style?.categoryIcon ?: limits.firstOrNull { it.name.equals(category, true) }?.symbol
                    ?: br.com.contasalfa.data.defaultLimitIcon(category)
                RegistrationChoice(category, category, ArcanumLineIcons.category(icon),
                    style?.color?.let { androidx.compose.ui.graphics.Color(it or 0xff000000.toInt()) })
            }),
        RegistrationStep("Data", "Quando foi?", RegistrationInput.Choice,
            options = listOf(RegistrationChoice("today", "Hoje", detail = today.format(dayLabel)),
                RegistrationChoice("yesterday", "Ontem", detail = today.minusDays(1).format(dayLabel)),
                RegistrationChoice("other", "Outra data", ArcanumLineIcons.Calendar))),
        RegistrationStep("Outra data", "Qual foi a data?", placeholder = "DD/MM/AAAA", length = 10,
            invalidMessage = "Confira o dia, o mês e o ano. Use DD/MM/AAAA.",
            validate = { parseRegistrationDate(it) != null }, visible = { it[3] == "other" }),
        RegistrationStep("Pagamento", "Como você pagou?", RegistrationInput.Choice,
            options = listOf(RegistrationChoice("pix", "Pix", ArcanumLineIcons.Swap, detail = "Registrar à vista no extrato"),
                RegistrationChoice(credit, "Cartão", ArcanumLineIcons.Card,
                    detail = if (cards.isEmpty()) "Requer um cartão cadastrado" else "Escolher cartão e parcelas")),
            visible = { it[0] == expense }),
        RegistrationStep("Cartão", "Em qual cartão?", RegistrationInput.Choice,
            hint = if (cards.isEmpty()) "Cadastre um cartão para usar esta forma de pagamento." else null,
            options = issuers,
            visible = { it[0] == expense && it[5] == credit }),
        RegistrationStep("Parcelas", "Em quantas parcelas?", RegistrationInput.Choice, shortChoices = true, options = parcelOptions, contextualOptions = ::pricedOptions,
            visible = { it[0] == expense && it[5] == credit }),
        RegistrationStep("Nº de parcelas", "Quantas parcelas?", RegistrationInput.Quantity, range = 2..MAX_CARD_REGISTRATION_INSTALLMENTS, suffix = "x",
            visible = { it[0] == expense && it[5] == credit && it[7] == "other" }),
        RegistrationStep("Nome", "Quer dar um nome?", optional = true, hint = "Opcional", placeholder = "Como identificar no extrato?"),
    )
    fun date(values: List<String>) = if (isDedicated) today else when (values[3]) {
        "today" -> today
        "yesterday" -> today.minusDays(1)
        else -> parseRegistrationDate(values[4])
    }
    @Composable
    fun entrySummary(values: List<String>, saved: Boolean) {
        val isCard = isDedicated || values[0] == expense && values[5] == credit
        val isIncome = !isDedicated && values[0] == income
        val name = values[if (isDedicated) 0 else 9].trim()
        val label = when {
            isCard -> "Compra no cartão"
            isIncome -> "Receita"
            else -> "Gasto via Pix"
        }
        val lines = buildList {
            date(values)?.let { add("Data" to it.format(transactionDateFormat)) }
            if (!isDedicated && !isIncome && values[2].isNotBlank()) add("Categoria" to values[2].trim())
            if (isCard) {
                val position = if (isDedicated) 3 else 7
                cards.firstOrNull { it.id == values[position - 1] }?.let { add("Cartão" to it.name) }
                val count = if (values[position] == "other") values[position + 1] else values[position]
                add("Parcelas" to "${count}x")
                if ((count.toIntOrNull() ?: 0) > 1) addAll(parts(values[1].toLong(), count.toInt()))
            } else if (name.isNotBlank()) add("Tipo" to label)
        }
        MovementPanel(name.ifBlank { label }, if (isCard) ArcanumLineIcons.Card else ArcanumLineIcons.Cash,
            lines, (if (saved) "Valor registrado" else "Total") to formatMoney(values[1].toLong()))
    }
    RegistrationWizard(
        title = if (isDedicated) "Compra no cartão" else "Novo lançamento",
        steps = steps,
        initial = if (isDedicated) listOf("", "", initialCardId.orEmpty(), "", "")
            else List(steps.size) { if (it == 0) initialType.name else "" },
        busy = state.saving,
        error = state.error ?: validationError,
        close = close,
        tint = { if (isDedicated) RegistrationBlue else if (it[0] == income) RegistrationGreen else RegistrationPink },
        blockingReason = { index, values ->
            val pos = if (isDedicated) 3 else 7
            val creditPurchase = isDedicated || values[0] == expense && values[5] == credit
            val count = (if (values[pos] == "other") values[pos + 1] else values[pos]).toIntOrNull()
            val total = values[1].toLongOrNull()
            if (creditPurchase && (index == null || index == pos + 1 || index == pos && values[pos] != "other") &&
                total != null && count != null && total < count) "O valor total precisa cobrir pelo menos um centavo por parcela."
            else null
        },
        preview = { index, values ->
            val pos = if (isDedicated) 3 else 7
            val amount = values[1].toLongOrNull()
            if (isDedicated && index == 1) {
                MovementPanel(values[0], ArcanumLineIcons.Cart, listOf("Compra" to today.format(transactionDateFormat)),
                    "Total no cartão" to (amount?.let(::formatMoney) ?: "A definir"), Modifier.padding(top = 12.dp))
            }
            if (index == pos + 1 && amount != null) {
                val count = values[index].toIntOrNull()
                if (count != null && count <= amount) MovementPanel("Divisão da compra", ArcanumLineIcons.Card,
                    parts(amount, count), "Total" to formatMoney(amount), Modifier.padding(top = 12.dp))
            }
        },
        reviewPanel = { entrySummary(it, false) },
        receiptPanel = { entrySummary(it, true) },
        impact = { values ->
            val category = values.getOrNull(2).orEmpty()
            val amount = values[1].toLongOrNull()
            val verified = ledger
            val day = date(values)
            val limit = limits.firstOrNull { it.name.equals(category, true) }
            if (isDedicated || values[0] != expense || values[5] == credit || amount == null || day == null) null
            else if (rules.weeklyLimits[br.com.contasalfa.data.limitCategoryKey(category)] != null &&
                day.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)) ==
                today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))) {
                val weekly = rules.weeklyLimits.getValue(br.com.contasalfa.data.limitCategoryKey(category))
                val remaining = weekly.cents - categorySpending(weekTransactions, category).cents - amount
                if (remaining >= 0) "$category: restam ${formatMoney(remaining)} nesta semana"
                else "$category: passa ${formatMoney(-remaining)} do limite semanal"
            }
            else if (limit == null || verified == null ||
                financialCompetence(day, verified.summary.financialMonthStartDay) != referenceMonth) null
            else {
                val remaining = limit.cents - categorySpending(verified.transactions, category).cents - amount
                if (remaining >= 0) "$category: restam ${formatMoney(remaining)} do limite"
                else "$category: passa ${formatMoney(-remaining)} do limite"
            }
        },
        save = { values, complete ->
            validationError = null
            val type = if (isDedicated || values[0] == expense) TransactionType.EXPENSE else TransactionType.INCOME
            val category = if (isDedicated || type == TransactionType.INCOME) "" else values[2].trim()
            val name = if (isDedicated) values[0] else values[9]
            val date = checkNotNull(date(values))
            val entry = TransactionEntity(values[1].toLong(), name.trim(), type, date.toEpochDay(), category)
            if (isDedicated || type == TransactionType.EXPENSE && values[5] == credit) {
                val index = if (isDedicated) 3 else 7
                val count = if (values[index] == "other") values[index + 1].toInt() else values[index].toInt()
                if (entry.amountCents < count) validationError = "O valor total precisa cobrir pelo menos um centavo por parcela."
                else model.registerCardPurchase(values[index - 1], entry, count) { id ->
                    transactionId = null
                    cardPurchaseId = id
                    complete()
                }
            } else model.registerTransaction(entry) { id ->
                cardPurchaseId = null
                transactionId = id
                complete()
            }
        },
        alternative = if (!isDedicated) "Lançar imprevisto" to { model.clearEditorError(); unexpected = true } else null,
        undo = { complete ->
            val transaction = transactionId
            val purchase = cardPurchaseId
            val done = { transactionId = null; cardPurchaseId = null; complete() }
            if (transaction != null) model.deleteTransaction(transaction, done)
            else if (purchase != null) model.undoCardPurchaseRegistration(purchase, done)
        },
    )
}

@Composable
private fun UnexpectedExpenseRegistration(model: FinanceViewModel, close: () -> Unit) {
    val state by model.editorState.collectAsStateWithLifecycle()
    val accounts by model.reserveLedger.state.collectAsStateWithLifecycle(emptyList())
    val reserve = accounts.firstOrNull { it.account.id == br.com.contasalfa.data.EMERGENCY_RESERVE_ID }
    var createdId by rememberSaveable { mutableStateOf<Long?>(null) }
    var operationId by rememberSaveable { mutableStateOf<String?>(null) }
    var receipt by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val icons = ArcanumLineIcons
    RegistrationWizard(
        title = "Novo imprevisto",
        steps = listOf(
            RegistrationStep("Motivo", "O que aconteceu?", RegistrationInput.Choice,
                options = listOf(RegistrationChoice("Saúde", "Saúde", icons.category(br.com.contasalfa.data.LimitIcon.HEALTH), detail = "Consultas e medicamentos"),
                    RegistrationChoice("Carro", "Carro", icons.category(br.com.contasalfa.data.LimitIcon.TRANSPORT), detail = "Reparo ou manutenção"),
                    RegistrationChoice("Casa", "Casa", icons.Home, detail = "Consertos domésticos"), RegistrationChoice("Outro", "Outro", icons.Diagnostic, detail = "Outro gasto inesperado"))),
            RegistrationStep("Valor", "Quanto custou?", RegistrationInput.Money),
            RegistrationStep("Origem", "De onde sai o dinheiro?", RegistrationInput.Choice,
                options = listOf(RegistrationChoice("reserve", "Reserva", icons.Shield,
                    detail = reserve?.let { "Guardado · ${formatMoney(it.savedCents)}" } ?: "Consultar saldo da reserva"),
                    RegistrationChoice("cash", "Saldo do mês", icons.Cash, detail = "Sem retirada da reserva"))),
        ),
        busy = state.saving, error = state.error,
        close = close,
        tint = { RegistrationPink },
        blockingReason = { index, values ->
            val available = reserve?.savedCents
            val amount = values[1].toLongOrNull()
            if ((index == null || index == 2) && values[2] == "reserve" && available != null &&
                amount != null && amount > available) "O valor excede a reserva. Escolha o saldo do mês ou ajuste o valor."
            else null
        },
        preview = { index, answers ->
            if (index == 1 && reserve != null) {
                val amount = answers[1].toLongOrNull()
                val available = reserve.savedCents
                MovementPanel("Reserva de emergência", icons.Shield,
                    listOf("Guardado" to formatMoney(available)),
                    if (amount != null && amount > available) "Excede a reserva em" to formatMoney(amount - available)
                    else "Se usar a reserva, restará" to formatMoney(available - (amount ?: 0L)))
            }
        },
        reviewPanel = { values ->
            val fromReserve = values[2] == "reserve"
            val amount = values[1].toLong()
            MovementPanel(values[0], if (fromReserve) icons.Shield else icons.Cash,
                buildList {
                    add("Origem" to if (fromReserve) "Reserva" else "Saldo do mês")
                    if (fromReserve && reserve != null && amount <= reserve.savedCents)
                        add("Após retirar" to formatMoney(reserve.savedCents - amount))
                }, "Gasto imprevisto" to formatMoney(amount))
        },
        receiptPanel = { values ->
            MovementPanel("Imprevisto · ${values[0]}", icons.Check,
                listOf("Origem" to if (operationId != null) "Reserva" else "Saldo do mês"),
                "Gasto registrado" to formatMoney(values[1].toLong()))
        },
        save = { values, done ->
            val movement = if (values[2] == "reserve") java.util.UUID.randomUUID().toString() else null
            val entry = TransactionEntity(values[1].toLong(), "Imprevisto · ${values[0]}", TransactionType.EXPENSE,
                br.com.contasalfa.DemoEnvironment.today().toEpochDay(), "Imprevistos")
            model.registerUnexpectedExpense(entry, movement) { id, previous ->
                createdId = id
                operationId = movement
                receipt = ArrayList(previous.map { it?.toString().orEmpty() })
                done()
            }
        },
        undo = { done ->
            createdId?.let { id ->
                model.undoUnexpectedExpense(id, operationId, receipt.map(String::toLongOrNull)) {
                    createdId = null
                    operationId = null
                    done()
                }
            }
        },
    )
}

private fun parseRegistrationDate(input: String): LocalDate? = runCatching {
    LocalDate.parse(input, java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu")
        .withResolverStyle(java.time.format.ResolverStyle.STRICT))
}.getOrNull()?.takeIf { it.year in 1..9989 }

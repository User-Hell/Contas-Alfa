package br.com.contasalfa.feature

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.List
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.contasalfa.app.AlfaTokens
import br.com.contasalfa.app.incomeAccent
import br.com.contasalfa.data.*
import br.com.contasalfa.finance.advances
import br.com.contasalfa.finance.MonthlySummary
import br.com.contasalfa.finance.calculateMonthlyBudget
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.parseMoney
import br.com.contasalfa.finance.CardTimelineInput
import br.com.contasalfa.finance.CardCreditExposure
import br.com.contasalfa.finance.creditExposure
import br.com.contasalfa.finance.annualInvoiceOverview
import br.com.contasalfa.finance.activeInstallmentTotals
import br.com.contasalfa.finance.idealCardUsageCents
import br.com.contasalfa.finance.installmentOverview
import br.com.contasalfa.finance.monthlyInvoiceTotal
import br.com.contasalfa.finance.overdueInvoices
import br.com.contasalfa.finance.timeline
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@Composable
internal fun CardHomeTile(cards: CardSnapshot, month: YearMonth, open: () -> Unit) {
    val today = br.com.contasalfa.DemoEnvironment.today()
    val total = remember(cards, month) { cards.monthlyInvoiceTotal(month) }
    val upcoming = maxOf(month, YearMonth.from(today)).minusMonths(1)
    val next = cards.cards.flatMap { card -> (0..7).map { cards.invoice(card, upcoming.plusMonths(it.toLong())) } }
        .filter { it.total > 0L && !it.paid && it.due >= today }.minByOrNull { it.due }
    FinanceCard {
        SectionHeading("Cartões", Icons.Outlined.DateRange, "Abrir", open)
        Text(formatMoney(total), style = MaterialTheme.typography.headlineSmall)
        Text(next?.let { "Próximo vencimento · ${it.due.format(transactionDateFormat)}" } ?: "Sem vencimento futuro registrado",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private enum class InvoicePanel { MANAGE, PAYMENT, CORRECTION, CONFIRM_VALUE, EARLY_PAYMENT, LOCK }

@Composable
internal fun CardsScreen(
    repository: CardRepository, data: CardSnapshot, month: YearMonth, changeMonth: (YearMonth) -> Unit,
    commitments: (YearMonth) -> Flow<List<FixedCommitment>>,
    summary: (YearMonth) -> Flow<MonthlySummary>,
    reminders: Map<String, Int> = emptyMap(),
    setReminder: (String, Int?) -> Unit = { _, _ -> },
    invoiceMinimums: Map<String, Long> = emptyMap(),
    setInvoiceMinimum: suspend (String, Long?) -> Unit = { _, _ -> },
    initialCardId: String? = null,
    newPurchase: ((String) -> Unit)? = null,
    tools: (() -> Unit)? = null,
    back: () -> Unit,
) {
    var selected by rememberSaveable(initialCardId) { mutableStateOf(initialCardId) }
    var walletOrder by rememberSaveable { mutableIntStateOf(0) }
    var showWallet by rememberSaveable { mutableStateOf(false) }
    var allCards by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    br.com.contasalfa.app.HideTabsOnDetail(tab != 0)
    var form by rememberSaveable { mutableStateOf<String?>(null) }
    var invoicePanel by rememberSaveable(initialCardId, month.toString()) { mutableStateOf<InvoicePanel?>(null) }
    var createdCardId by rememberSaveable { mutableStateOf<String?>(null) }
    var cardDraft by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var advancedCardForm by rememberSaveable { mutableStateOf(false) }
    var detailedPayment by rememberSaveable { mutableStateOf(false) }
    var advancingId by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val feedback = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val wallet = remember(data, month) { br.com.contasalfa.finance.buildCardWallet(data, month) }
    val ordered = remember(wallet, walletOrder) {
        val byName = compareBy<br.com.contasalfa.finance.CardWalletEntry> { it.card.name.lowercase() }.thenBy { it.card.id }
        when (walletOrder) {
            1 -> wallet.entries.sortedWith(compareByDescending<br.com.contasalfa.finance.CardWalletEntry> { it.exposure.usedCents }.then(byName))
            2 -> wallet.entries.sortedWith(compareByDescending<br.com.contasalfa.finance.CardWalletEntry> { it.exposure.availableCents }.then(byName))
            else -> wallet.entries.sortedWith(byName)
        }
    }
    val active = wallet.entries.firstOrNull { it.card.id == selected } ?: wallet.entries.firstOrNull()
    val card = active?.card
    val invoice = active?.invoice
    val exposure = active?.exposure
    fun minimumFor(invoice: CardInvoice): Long? =
        invoiceMinimums[br.com.contasalfa.finance.invoiceReminderKey(invoice.card.id, invoice.month)]
            ?.minus(invoice.paidCents)?.coerceAtMost(invoice.remainingCents)?.takeIf { it > 0L }
    val today = br.com.contasalfa.DemoEnvironment.today()
    val overdue = remember(data, today) { data.overdueInvoices(today) }

    fun write(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                action()
            } catch (c: CancellationException) {
                throw c
            } catch (locked: InvoiceLocked) {
                error = locked.message
            } catch (_: Exception) {
                error = "Não foi possível salvar a alteração."
            } finally {
                busy = false
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        androidx.activity.compose.BackHandler(enabled = tab != 0 && form == null && invoicePanel == null && advancingId == null) { tab = 0 }
        FinanceScreen(title = null, scrollKey = tab) {
            val modules = rememberScreenModules("Fatura", "Atalhos", "Parcelamentos ativos", "Carteira")
            if (tab == 0) {
                modules.Header("Cartões") {
                    ReferenceHeader(back, tools) { MonthPill(month, true, changeMonth) }
                }
                if (card != null) {
                    AlfaSegments(listOf("Por cartão", "Todos os cartões"), if (allCards) 1 else 0) { allCards = it == 1 }
                }
            } else {
                var calendarOpen by rememberSaveable(tab) { mutableStateOf(false) }
                if (tab == 1) {
                    ReferenceHeader({ tab = 0 }, tools) {
                        ContextAction(onClick = { calendarOpen = !calendarOpen }) {
                            Text("Parcelamentos", style = MaterialTheme.typography.titleMedium, color = androidx.compose.material3.LocalContentColor.current)
                        }
                    }
                } else ArcanumInternalHeader(if (tab == 2) "Linha do tempo" else "Histórico de faturas", { tab = 0 })
                if (tab == 2 || tab == 1 && calendarOpen) MonthPill(month, true, changeMonth)
            }
            if (card == null || invoice == null || exposure == null) {
                ArcanumEmptyState(br.com.contasalfa.app.ArcanumLineIcons.Card, "Nenhum cartão",
                    "Cadastre um cartão para acompanhar fatura, limite e parcelas.",
                    primaryLabel = "Novo cartão", onPrimary = { form = "" })
            } else {
                if (tab == 0) {
                    PanelTitle("Minha carteira",br.com.contasalfa.app.ArcanumLineIcons.Card) {
                        FilledTonalButton(onClick={form=""},shape=MaterialTheme.shapes.extraSmall,
                            contentPadding=PaddingValues(horizontal=14.dp,vertical=12.dp)) {
                            Text("+ Novo cartão",style=MaterialTheme.typography.labelLarge)
                        }
                    }
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val width = minOf(maxWidth, 304.dp)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ordered.forEach { entry ->
                                WalletCard(entry.card, !allCards && entry.card.id == card.id, width) {
                                    selected = entry.card.id
                                    allCards = false
                                }
                            }
                        }
                    }
                    if (overdue.isNotEmpty()) {
                        var expandedOverdue by rememberSaveable { mutableStateOf(false) }
                        Surface(shape = AlfaTokens.Card, color = lerp(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.error, .07f)) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val colors = MaterialTheme.colorScheme
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { expandedOverdue = !expandedOverdue },
                                verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Faturas em atraso", style = MaterialTheme.typography.titleSmall, color = colors.error)
                                    Text(if (overdue.size == 1) "1 fatura em aberto" else "${overdue.size} faturas em aberto",
                                        style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                }
                                Text(formatMoney(overdue.sumOf { it.remainingCents }),
                                    style = MaterialTheme.typography.titleMedium, color = colors.error)
                                Text(if (expandedOverdue) "  ⌃" else "  ⌄", color = colors.error)
                            }
                            if (expandedOverdue) overdue.forEach { past ->
                                HorizontalDivider(color = colors.outlineVariant)
                                InvoiceHistoryAction(past.card.name, "${monthLabel(past.month)} · Em atraso",
                                    formatMoney(past.remainingCents), overdue = true) {
                                    selected = past.card.id
                                    changeMonth(past.month)
                                    allCards = false
                                    tab = 0
                                }
                            }
                            }
                        }
                    }
                    (if (allCards) listOf(3) else modules.visible).forEach { index ->
                        key(index) {
                            modules.Block(index) {
                                when (index + 1) {
                                    1 -> {
                                        InvoiceDetail(invoice, exposure, busy) {
                                            error = null
                                            invoicePanel = InvoicePanel.MANAGE
                                        }
                                    }
                                    2 -> {
                                        if (newPurchase != null) {
                                            androidx.compose.material3.Button(onClick = { newPurchase(card.id) },
                                                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                                                shape = MaterialTheme.shapes.medium) {
                                                Icon(Icons.Outlined.ShoppingCart, null, Modifier.size(20.dp))
                                                Spacer(Modifier.width(10.dp))
                                                Text("Nova compra")
                                            }
                                        }
                                        MetricGroup { slot ->
                                            CardShortcut(slot, "Parcelamentos", Icons.Outlined.List) { tab = 1 }
                                            CardShortcut(slot, "Histórico", Icons.Outlined.DateRange) { tab = 3 }
                                        }
                                    }
                                    3 -> {
                                        val activePurchases = data.purchases.filter {
                                            it.cardId == card.id && it.count > 1 && it.stoppedAs == null && data.parts(it).any { part -> part.month > month }
                                        }.sortedBy { it.end }
                                        SectionHeading("Parcelamentos ativos", Icons.Outlined.List, "Ver todos") { tab = 1 }
                                        if (activePurchases.isEmpty()) {
                                            Text("Nenhum parcelamento ativo", style = MaterialTheme.typography.bodySmall)
                                        } else activePurchases.take(2).forEach { purchase ->
                                            InstallmentCard(data, card, purchase, month)
                                        }
                                        ArcanumActionRow("Linha do tempo") { tab = 2 }
                                    }
                                    4 -> {
                                        FinanceCard {
                                            if (allCards) {
                                                Text("Posição dos cartões no limite", style = MaterialTheme.typography.titleMedium)
                                                val palette = listOf(MaterialTheme.colorScheme.primary, incomeAccent(),
                                                    MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.secondary)
                                                val axis = MaterialTheme.colorScheme.outlineVariant
                                                ordered.forEachIndexed { position, entry ->
                                                    val used = entry.exposure.utilization
                                                    Row(Modifier.fillMaxWidth().heightIn(min = 35.dp).clickable {
                                                        selected = entry.card.id
                                                        allCards = false
                                                    }, verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        Text(entry.card.name, Modifier.weight(.40f), style = MaterialTheme.typography.labelMedium)
                                                        Canvas(Modifier.weight(.60f).height(24.dp)) {
                                                            val r = 5.dp.toPx()
                                                            drawLine(axis, center.copy(x = r), center.copy(x = size.width - r), 2.dp.toPx())
                                                            if (used != null) drawCircle(palette[position % palette.size], r,
                                                                center.copy(x = r + (size.width - r * 2) * used.coerceIn(0f, 1f)))
                                                        }
                                                        Text(used?.let { "${kotlin.math.round(it * 100).toInt()}%" } ?: "—",
                                                            style = MaterialTheme.typography.labelMedium)
                                                    }
                                                }
                                            }
                                            OverviewLine("Em aberto na carteira", "Inclui outras competências", formatMoney(wallet.outstandingCents))
                                            OverviewLine("Faturas no mês", monthLabel(month), formatMoney(wallet.invoiceRemainingCents))
                                            OverviewLine("Crédito disponível", "${wallet.configuredCards} de ${wallet.entries.size} cartões com limite",
                                                wallet.availableCents?.let(::formatMoney) ?: "Sem limite cadastrado")
                                            if (!allCards) androidx.compose.material3.FilledTonalButton(onClick = { showWallet = !showWallet }) {
                                                Text(if (showWallet) "Fechar detalhes da carteira" else "Detalhes da carteira")
                                            }
                                            if (allCards || showWallet) {
                                                AlfaSegments(listOf("Nome", "Em aberto", "Disponível"), walletOrder) { walletOrder = it }
                                                ordered.forEach { entry ->
                                                    OverviewLine(entry.card.name, "Em aberto", formatMoney(entry.exposure.usedCents))
                                                    OverviewLine("Disponível", "", entry.exposure.availableCents?.let(::formatMoney) ?: "Sem limite cadastrado")
                                                    ArcanumActionRow("Ver fatura de ${entry.card.name}") { selected = entry.card.id; allCards = false; tab = 0 }
                                                }
                                            }
                                        }
                                    }
                                    else -> Unit
                                }
                            }
                        }
                    }
                }
                when (tab) {
                    1 -> InstallmentList(data, card, month, { advancingId = it.id; error = null }) { item, status ->
                        write {
                            val start = if (status == "Cancelado") month else month.plusMonths(1)
                            val undo = repository.stop(item.id, start, status)
                            if (undo != null) scope.launch {
                                feedback.currentSnackbarData?.dismiss()
                                if (feedback.showSnackbar(
                                        if (status == "Cancelado") "Parcelamento cancelado" else "Parcelamento encerrado",
                                        "Desfazer", duration = SnackbarDuration.Long,
                                    ) == SnackbarResult.ActionPerformed
                                ) write { undo() }
                            }
                        }
                    }
                    2 -> CardTimeline(data, card, month, commitments, summary)
                    3 -> AnnualInvoiceHistory(data, card, month) {
                        changeMonth(it)
                        tab = 0
                    }
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        SnackbarHost(feedback, Modifier.align(Alignment.BottomCenter).padding(bottom = 90.dp))
    }
    form?.let { id ->
        key(id, advancedCardForm) {
            val closeForm = {
                if (!busy) {
                    form = null
                    createdCardId = null
                    cardDraft = arrayListOf()
                    advancedCardForm = false
                }
            }
            if (id.isBlank() && !advancedCardForm) {
                @Composable fun cardSummary(values: List<String>, saved: Boolean) {
                    val rgb = values[2].toLong()
                    val tone = Color(rgb.toInt())
                    val name = registrationCardColors.firstOrNull { it.second == rgb }?.first.orEmpty()
                    Surface(Modifier.fillMaxWidth(), color = tone, contentColor = br.com.contasalfa.app.readableOn(tone),
                        shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(br.com.contasalfa.app.ArcanumLineIcons.Card, null, Modifier.size(20.dp))
                                Text(if (saved) "Cartão cadastrado" else "Resumo do cartão", style = MaterialTheme.typography.labelLarge)
                            }
                            Text(values[0].trim(), style = MaterialTheme.typography.titleMedium)
                            Text("Limite · ${formatMoney(values[1].toLong())}", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("Fecha" to values[3], "Vence" to values[4]).forEach { (label, day) ->
                            Surface(Modifier.weight(1f), color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(14.dp)) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("Dia $day", style = MaterialTheme.typography.titleSmall)
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(14.dp).background(tone, RoundedCornerShape(5.dp)))
                        Text("Cor escolhida · $name", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                RegistrationWizard(
                    title = "Novo cartão",
                    steps = listOf(
                        RegistrationStep("Nome", "Qual o nome do cartão?", placeholder = "Ex.: cartão de viagens"),
                        RegistrationStep("Limite total", "Qual o limite total?", RegistrationInput.Money),
                        RegistrationStep("Cor", "Escolha uma cor", RegistrationInput.Choice, swatches = true,
                            options = registrationCardColors.map { (name, color) -> RegistrationChoice(color.toString(), name, tint = Color(color.toInt())) }),
                        RegistrationStep("Fechamento", "Fecha em que dia?", RegistrationInput.Day, range = 1..31,
                            daySummary = { it[0] to "Fecha dia ${it[3]}" }),
                        RegistrationStep("Vencimento", "Vence em que dia?", RegistrationInput.Day, range = 1..31,
                            daySummary = { "Fecha dia ${it[3]}" to "Vence dia ${it[4]}" }),
                    ),
                    busy = busy,
                    error = error,
                    close = closeForm,
                    save = { values, done ->
                        write {
                            val newId = java.util.UUID.randomUUID().toString()
                            repository.saveCard(values[0], values[2].toLong(), values[3].toInt(), values[4].toInt(), values[1].toLong(), newId)
                            createdCardId = newId
                            selected = newId
                            done()
                        }
                    },
                    undo = { done ->
                        createdCardId?.let { newId -> write { repository.undoCardRegistration(newId); createdCardId = null; selected = null; done() } }
                    },
                    onAlternativeDraft = { cardDraft = ArrayList(it) },
                    alternative = "Opções avançadas" to { advancedCardForm = true },
                    reviewPanel = { cardSummary(it, false) },
                    receiptPanel = { cardSummary(it, true) },
                    preview = { step, values ->
                        if (step == 1) MovementPanel(values[0], br.com.contasalfa.app.ArcanumLineIcons.Card,
                            listOf("Cadastro" to "Limite de crédito"),
                            "Limite informado" to (values[1].toLongOrNull()?.let(::formatMoney) ?: "A definir"),
                            Modifier.padding(top = 12.dp))
                        if (step == 2) {
                            val color = Color((values[2].toLongOrNull() ?: registrationCardColors.first().second).toInt())
                            val ink = br.com.contasalfa.app.readableOn(color)
                            Surface(Modifier.padding(top = 14.dp).fillMaxWidth().height(if (compactTextSpace()) 188.dp else 150.dp),
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp), color = color, contentColor = ink) {
                                WalletCardFace(values[0], values[1].toLongOrNull(), color, ink)
                            }
                        }
                    },
                )
            } else CardForm(data.cards.firstOrNull { it.id == id }, busy, error, closeForm, cardDraft) { name, color, close, due, limit, ideal ->
                write {
                    repository.saveCard(name, color, close, due, limit, id.ifBlank { null }, ideal)
                    form = null
                    cardDraft = arrayListOf()
                    advancedCardForm = false
                }
            }
        }
    }
    advancingId?.let { id ->
        val purchase = data.purchases.firstOrNull { it.id == id }
        val issuer = purchase?.let { item -> data.cards.firstOrNull { it.id == item.cardId } }
        if (purchase != null && issuer != null) key(id) {
            CardAdvanceEditor(data, issuer, purchase, today, busy, error, { if (!busy) advancingId = null },
                onAdvance = { move -> write { repository.advance(id, move, today); advancingId = null } },
                onUndo = { index -> write { repository.reverseAdvance(id, index); advancingId = null } },
            )
        }
    }
    if (invoicePanel == InvoicePanel.MANAGE && invoice != null) {
        key(invoice.card.id, invoice.month.toString()) {
            InvoiceManagement(
                invoice, busy, error, close = { if (!busy) invoicePanel = null },
                payment = { detailedPayment = false; invoicePanel = InvoicePanel.PAYMENT },
                toggleLock = { error = null; invoicePanel = InvoicePanel.LOCK },
                earlyPayment = { error = null; invoicePanel = InvoicePanel.EARLY_PAYMENT },
                confirmValue = { error = null; invoicePanel = InvoicePanel.CONFIRM_VALUE },
                correct = { invoicePanel = InvoicePanel.CORRECTION },
                editCard = { invoicePanel = null; form = invoice.card.id },
                togglePaid = {
                    write {
                        repository.setPaid(invoice.card, invoice.month, !invoice.paid)
                        invoicePanel = null
                    }
                },
            )
        }
    }
    if (invoicePanel == InvoicePanel.PAYMENT && invoice != null) {
        key(invoice.card.id, invoice.month.toString()) {
            if (detailedPayment) {
                ObligationPaymentSheet(
                    "Pagamento · ${invoice.card.name}", invoice.month, invoice.paidCents, invoice.remainingCents,
                    invoice.plannedCents, invoice.paid, busy, error, { invoicePanel = InvoicePanel.MANAGE },
                    onPayment = { amount, settled, date, _ ->
                        write { repository.recordPayment(invoice.card, invoice.month, amount, settled, date); invoicePanel = null }
                    },
                    payments = invoice.payments,
                    onReverse = { date ->
                        write { repository.revertPayment(invoice.card, invoice.month, date); invoicePanel = null }
                    },
                )
            } else {
                var savedCard by rememberSaveable { mutableStateOf<String?>(null) }
                var savedDate by rememberSaveable { mutableStateOf<String?>(null) }
                var savedCents by rememberSaveable { mutableLongStateOf(0) }
                val issued = data.cards.map { data.invoice(it, invoice.month) }
                    .filter { (!it.paid && it.remainingCents > 0L) || it.card.id == savedCard }
                fun paymentAmount(selected: CardInvoice, answers: List<String>): Long? = when (answers[1]) {
                    "total" -> selected.remainingCents
                    "minimum" -> minimumFor(selected)
                    "other" -> answers[2].toLongOrNull()
                    else -> null
                }
                RegistrationWizard(
                    title = "Pagar fatura",
                    steps = listOf(
                        RegistrationStep("Cartão", "Qual fatura você vai pagar?", RegistrationInput.Choice,
                            options = issued.map { RegistrationChoice(it.card.id, it.card.name,
                                br.com.contasalfa.app.ArcanumLineIcons.Card, detail = "Em aberto · ${formatMoney(it.remainingCents)}") },
                            hint = if (issued.isEmpty()) "Nenhuma fatura em aberto nesta competência." else null),
                        RegistrationStep("Quanto", "Quanto vai pagar?", RegistrationInput.Choice,
                            contextualOptions = { values ->
                                val selected = issued.firstOrNull { it.card.id == values[0] }
                                buildList {
                                    add(RegistrationChoice("total", selected?.let { "Total · ${formatMoney(it.remainingCents)}" } ?: "Total",
                                        br.com.contasalfa.app.ArcanumLineIcons.Check, detail = "Quitar o saldo em aberto"))
                                    selected?.let(::minimumFor)?.let {
                                        add(RegistrationChoice("minimum", "Mínimo · ${formatMoney(it)}",
                                            br.com.contasalfa.app.ArcanumLineIcons.Card,
                                            detail = "Restará · ${formatMoney(selected.remainingCents - it)}"))
                                    }
                                    add(RegistrationChoice("other", "Outro valor",
                                        br.com.contasalfa.app.ArcanumLineIcons.Edit, detail = "Digitar e conferir o saldo restante"))
                                }
                            }),
                        RegistrationStep("Valor", "Qual valor?", RegistrationInput.Money, visible = { it[1] == "other" }),
                    ),
                    busy = busy,
                    error = error,
                    initial = listOf(invoice.card.id, "", ""),
                    tint = { RegistrationGreen },
                    close = { invoicePanel = InvoicePanel.MANAGE },
                    onAlternativeDraft = { answers ->
                        issued.firstOrNull { it.card.id == answers[0] }?.let { selected = it.card.id }
                    },
                    alternative = "Histórico e ajustes de pagamento" to { detailedPayment = true },
                    saveLabel = "Registrar pagamento",
                    blockingReason = { index, answers ->
                        val bill = issued.firstOrNull { it.card.id == answers[0] }
                        when {
                            index == 0 && bill != null && bill.payments.any { it.date == today } ->
                                "Já existe um pagamento hoje. Abra o histórico para consultar ou estornar."
                            index != null && index != 2 -> null
                            bill == null || bill.remainingCents <= 0 -> "Selecione uma fatura em aberto."
                            bill.payments.any { it.date == today } -> "Já existe um pagamento hoje. Use o histórico para ajustar esse registro."
                            (paymentAmount(bill, answers) ?: 0L) > bill.remainingCents ->
                                "O pagamento ultrapassa o saldo de ${formatMoney(bill.remainingCents)}."
                            else -> null
                        }
                    },
                    preview = { index, answers ->
                        if (index == 0) issued.firstOrNull { it.card.id == answers[0] }?.let { bill ->
                            bill.payments.firstOrNull { it.date == today }?.let {
                                MovementPanel(bill.card.name, br.com.contasalfa.app.ArcanumLineIcons.Check,
                                    listOf("Total já pago" to formatMoney(bill.paidCents)),
                                    "Em aberto" to formatMoney(bill.remainingCents), Modifier.padding(top = 12.dp))
                            }
                        }
                        if (index == 2) issued.firstOrNull { it.card.id == answers[0] }?.let { bill ->
                            val entered = paymentAmount(bill, answers) ?: 0L
                            if (entered <= bill.remainingCents) {
                                MovementPanel(bill.card.name, br.com.contasalfa.app.ArcanumLineIcons.Card,
                                    listOf("Em aberto" to formatMoney(bill.remainingCents)),
                                    "Restará na fatura" to formatMoney(bill.remainingCents - entered),
                                    Modifier.padding(top = 12.dp))
                            }
                        }
                    },
                    reviewPanel = { answers ->
                        issued.firstOrNull { it.card.id == answers[0] }?.let { bill ->
                            paymentAmount(bill, answers)?.let { amount ->
                                MovementPanel(bill.card.name, br.com.contasalfa.app.ArcanumLineIcons.Card,
                                    listOf("Em aberto" to formatMoney(bill.remainingCents),
                                        "Restará na fatura" to formatMoney(bill.remainingCents - amount)),
                                    "Pagamento de hoje" to formatMoney(amount))
                                Spacer(Modifier.height(8.dp))
                                ReadingNote("O registro não envia dinheiro ao banco.")
                            }
                        }
                    },
                    receiptPanel = {
                        MovementPanel(data.cards.firstOrNull { it.id == savedCard }?.name ?: "Fatura",
                            br.com.contasalfa.app.ArcanumLineIcons.Check,
                            listOf("Data" to (savedDate?.let { LocalDate.parse(it).format(transactionDateFormat) }.orEmpty())),
                            "Pagamento registrado" to formatMoney(savedCents), Modifier.padding(top = 12.dp))
                    },
                    save = { values, done ->
                        write {
                            val paymentDate = br.com.contasalfa.DemoEnvironment.today()
                            savedCents = repository.registerInvoicePayment(values[0], invoice.month,
                                when (values[1]) {
                                    "minimum" -> checkNotNull(issued.firstOrNull { it.card.id == values[0] }?.let(::minimumFor))
                                    "other" -> values[2].toLong()
                                    else -> null
                                }, paymentDate)
                            savedCard = values[0]
                            savedDate = paymentDate.toString()
                            done()
                        }
                    },
                    undo = { done ->
                        val paymentCard = savedCard
                        val paymentDate = savedDate?.let(LocalDate::parse)
                        if (paymentCard != null && paymentDate != null) write {
                            repository.undoInvoiceRegistration(paymentCard, invoice.month, paymentDate, savedCents)
                            savedCard = null
                            savedDate = null
                            done()
                        }
                    },
                )
            }
        }
    }
    if (invoicePanel == InvoicePanel.LOCK && invoice != null) {
        val locking = !invoice.locked
        val label = if (locking) "Fechar e travar" else "Reabrir fatura"
        val back = { if (!busy) { error = null; invoicePanel = InvoicePanel.MANAGE } }
        ArcanumSheet(onDismissRequest = back, title = { Text(label) }, text = {
            MovementPanel(invoice.card.name, br.com.contasalfa.app.ArcanumLineIcons.Card,
                listOf("Fatura" to monthLabel(invoice.month), "Já pago" to formatMoney(invoice.paidCents)),
                "Em aberto" to formatMoney(invoice.remainingCents))
            FormLabel(if (locking) "Após o fechamento" else "Após reabrir", br.com.contasalfa.app.ArcanumLineIcons.Swap)
            ReadingNote(if (locking) "Novas compras passam para a próxima fatura livre."
                else "As compras já encaminhadas ficam nas faturas de destino.")
            if (locking) ReadingNote("Compras retroativas e parcelas que atingirem esta fatura exigirão reabertura.", warning = true)
            ReadingNote("Os pagamentos e o saldo permanecem iguais.")
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }, confirmButton = {
            SheetButton(enabled = !busy, onClick = {
                write {
                    repository.setLocked(invoice, locking)
                    invoicePanel = null
                }
            }) { Text(label) }
        }, dismissButton = { ContextAction(enabled = !busy, onClick = back) { Text("Voltar") } })
    }
    if (invoicePanel == InvoicePanel.EARLY_PAYMENT && invoice != null) {
        EarlyInvoicePayment(invoice, today, busy, error, close = {
            if (!busy) { error = null; invoicePanel = InvoicePanel.MANAGE }
        }) { amount, date ->
            write {
                repository.registerEarlyPayment(invoice, amount, date)
                invoicePanel = null
            }
        }
    }
    if (invoicePanel == InvoicePanel.CONFIRM_VALUE && invoice != null) {
        ConfirmInvoiceValue(invoice, busy, error, close = {
            if (!busy) { error = null; invoicePanel = InvoicePanel.MANAGE }
        }) { amount ->
            write {
                repository.confirmValue(invoice, amount)
                invoicePanel = InvoicePanel.MANAGE
            }
        }
    }
    if (invoicePanel == InvoicePanel.CORRECTION && invoice != null) {
        key(invoice.card.id, invoice.month.toString()) {
            val key = br.com.contasalfa.finance.invoiceReminderKey(invoice.card.id, invoice.month)
            CorrectInvoice(invoice, busy, error, reminders[key], invoiceMinimums[key], { if (!busy) invoicePanel = InvoicePanel.MANAGE }) { expected, actual, lead, minimum ->
                write {
                    repository.correct(invoice.card, invoice.month, expected, actual)
                    setReminder(key, lead)
                    setInvoiceMinimum(key, minimum)
                    invoicePanel = null
                }
            }
        }
    }
}

@Composable
private fun CardShortcut(
    modifier: Modifier, label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, open: () -> Unit,
) {
    Surface(onClick = open, modifier = modifier.heightIn(min = 60.dp), shape = AlfaTokens.Card,
        color = MaterialTheme.colorScheme.background) {
        Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically)) {
            Box(Modifier.size(34.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest, AlfaTokens.Card),
                contentAlignment = Alignment.Center) {
                Icon(icon, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
            }
            Text(label, style = MaterialTheme.typography.labelSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

@Composable
private fun AnnualInvoiceHistory(data: CardSnapshot, card: BankCard, selected: YearMonth, open: (YearMonth) -> Unit) {
    var year by rememberSaveable(card.id, selected.year) { mutableIntStateOf(selected.year) }
    val history = remember(data, card, year) { data.annualInvoiceOverview(card, year) }
    var filter by rememberSaveable(card.id) { mutableIntStateOf(0) }
    var expandedMonth by rememberSaveable(card.id, year, filter) { mutableStateOf<String?>(null) }
    val base = Color(card.color.toInt())
    val foreground = br.com.contasalfa.app.readableOn(base)
    Surface(Modifier.fillMaxWidth(), shape = AlfaTokens.Card, color = base, contentColor = foreground) {
        Column(Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Brush.linearGradient(
            listOf(base, lerp(base, if (foreground == Color.White) Color.Black else Color.White, .32f))))
            .padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${card.name} · $year", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                IconButton(onClick = { year-- }) { Icon(Icons.Outlined.ArrowBack, "Ano anterior") }
                IconButton(onClick = { year++ }) { Icon(Icons.Outlined.ArrowForward, "Próximo ano") }
            }
            Text("Total pago no ano", style = MaterialTheme.typography.labelMedium)
            Text(formatMoney(history.paidCents), style = MaterialTheme.typography.titleLarge)
            HorizontalDivider(color = foreground.copy(alpha = .2f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Quitadas · ${history.settled}", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                Text("Em aberto · ${history.open}", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
    AlfaSegments(listOf("Em aberto", "Todas", "Pagas"), filter) { filter = it }
    val shown = history.invoices.filter { filter == 1 || it.paid == (filter == 2) }
    if (shown.isEmpty()) FinanceCard {
        ReadingNote("Nenhuma fatura neste recorte.")
        if (filter != 1 && history.invoices.isNotEmpty()) ContextAction(onClick = { filter = 1 }) { Text("Mostrar todas") }
    }
    for (invoice in shown) {
        val key = invoice.month.toString()
        val expanded = expandedMonth == key
        FinanceCard {
            InvoiceHistoryAction(monthLabel(invoice.month),
                (if (invoice.locked) "Fechada · " else "") + when {
                    invoice.paid -> "Quitada"
                    invoice.due < br.com.contasalfa.DemoEnvironment.today() -> "Atrasada · ${invoice.due.format(transactionDateFormat)}"
                    else -> "Vence ${invoice.due.format(transactionDateFormat)}"
                },
                formatMoney(invoice.total),
                overdue = !invoice.paid && invoice.due < br.com.contasalfa.DemoEnvironment.today(),
                expanded = expanded, settled = invoice.paid) {
                expandedMonth = if (expanded) null else key
            }
            if (expanded) {
                AmountLine("Já pago", formatMoney(invoice.paidCents))
                AmountLine("Pendente", formatMoney(invoice.remainingCents), strong = true)
                HorizontalDivider()
                invoice.parts.forEach { part ->
                    OverviewLine(part.purchase.name, "${part.index}/${part.purchase.count}", formatMoney(part.cents))
                }
                if (invoice.remainder > 0L) OverviewLine("Valor sem detalhamento", "", formatMoney(invoice.remainder))
                ArcanumActionRow("Ver fatura completa") { open(invoice.month) }
            }
        }
    }
}

@Composable
private fun WalletCard(card: BankCard, active: Boolean, width: androidx.compose.ui.unit.Dp, choose: () -> Unit) {
    val background = Color(card.color.toInt())
    val foreground = br.com.contasalfa.app.readableOn(background)
    Surface(
        onClick = choose,
        modifier = Modifier.width(width).heightIn(min = if (compactTextSpace()) 176.dp else 152.dp).semantics { selected = active },
        shape = AlfaTokens.Card,
        color = background,
        contentColor = foreground,
        border = if (active) androidx.compose.foundation.BorderStroke(2.dp, foreground.copy(alpha = .65f)) else null,
    ) {
        WalletCardFace(card.name, card.limitCents, background, foreground)
    }
}

@Composable
private fun WalletCardFace(name: String, limitCents: Long?, background: Color, foreground: Color) {
    val shade = if (foreground == Color.White) Color(0xFF060B15) else Color.White
    Column(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.linearGradient(
        listOf(background, lerp(background, shade, .48f)))).padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Canvas(Modifier.size(24.dp, 18.dp)) {
                drawRoundRect(foreground.copy(alpha = .55f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()))
                drawLine(background, center.copy(y = 0f), center.copy(y = size.height), 1.dp.toPx())
                drawLine(background, center.copy(x = 0f), center.copy(x = size.width), 1.dp.toPx())
            }
        }
        Column {
            Text("Limite total", style = MaterialTheme.typography.labelSmall)
            Text(limitCents?.let(::formatMoney) ?: "Sem limite cadastrado",
                style = if (limitCents == null || compactTextSpace()) MaterialTheme.typography.titleMedium
                    else MaterialTheme.typography.headlineSmall)
        }
    }
}

@Composable
private fun InvoiceDetail(invoice: CardInvoice, exposure: CardCreditExposure, busy: Boolean, manage: () -> Unit) {
    CardSection {
        InvoiceSummary(invoice, amountModifier = Modifier.testTag("card-current-invoice-total"))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        CreditExposure(exposure, invoice.card.idealUsagePercent)
        Button(onClick = manage, enabled = !busy, modifier = Modifier.fillMaxWidth(), shape = AlfaTokens.Card) {
            Text("Gerenciar fatura")
        }
    }
}

@Composable
private fun InvoiceSummary(invoice: CardInvoice, amountModifier: Modifier = Modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text("Fatura · ${monthLabel(invoice.month)}", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            val overdue = !invoice.paid && invoice.due < br.com.contasalfa.DemoEnvironment.today()
            val tint = when {
                invoice.paid -> incomeAccent()
                overdue && invoice.remainingCents > 0L -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.primary
            }
            Surface(shape = AlfaTokens.Pill, color = tint.copy(alpha = .12f), contentColor = tint) {
                Text(when {
                    invoice.paid -> "Paga"
                    overdue && invoice.remainingCents > 0L -> "Atrasada"
                    invoice.locked -> "Fechada"
                    invoice.saved?.actualCents != null -> "Valor confirmado"
                    else -> "Em aberto"
                }, Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelMedium)
            }
        }
        if (invoice.locked && (invoice.paid || invoice.due < br.com.contasalfa.DemoEnvironment.today()))
            Text("Fatura fechada", style = MaterialTheme.typography.labelMedium)
        Text(formatMoney(invoice.total), modifier = amountModifier,color=MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
        if (invoice.paidCents > 0L) {
            OverviewLine("Pago", "", formatMoney(invoice.paidCents))
            OverviewLine("Em aberto", "", formatMoney(invoice.remainingCents))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Fechamento", style = MaterialTheme.typography.labelSmall)
                Text("Dia ${invoice.card.closeDay}",color=MaterialTheme.colorScheme.onSurface,style=MaterialTheme.typography.titleSmall)
            }
            Column(Modifier.weight(1f)) {
                Text("Vencimento", style = MaterialTheme.typography.labelSmall)
                Text(invoice.due.format(transactionDateFormat),color=MaterialTheme.colorScheme.onSurface,style=MaterialTheme.typography.titleSmall)
            }
        }
    }
}

@Composable
private fun InvoiceManagement(
    invoice: CardInvoice, busy: Boolean, error: String?, close: () -> Unit,
    toggleLock: () -> Unit, payment: () -> Unit, earlyPayment: () -> Unit, confirmValue: () -> Unit, correct: () -> Unit, editCard: () -> Unit, togglePaid: () -> Unit,
) {
    var showEntries by rememberSaveable(invoice.card.id, invoice.month.toString()) { mutableStateOf(false) }
    ArcanumSheet(onDismissRequest = close, title = { Text("Gerenciar fatura") }, text = {
        Column(Modifier.fillMaxWidth().testTag("card-invoice-management"),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(invoice.card.name, style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Surface(
                Modifier.fillMaxWidth(), shape = AlfaTokens.Card,
                color = lerp(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.primary, .09f),
            ) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) { InvoiceSummary(invoice) }
            }
            if (invoice.total > 0L || invoice.paidCents > 0L) {
                if (!invoice.paid && invoice.remainingCents > 0L && invoice.due > br.com.contasalfa.DemoEnvironment.today()) {
                    ArcanumActionRow("Registrar pagamento antecipado", earlyPayment, enabled = !busy)
                }
                SheetButton(onClick = payment, enabled = !busy) { Text("Pagamentos e estornos") }
            }
            CardSection {
                Text(if (invoice.locked) "Fatura fechada" else "Fechar fatura", style = MaterialTheme.typography.titleMedium)
                if (!invoice.locked && !invoice.paid) {
                    ArcanumActionRow("Confirmar valor", confirmValue, enabled = !busy)
                    ReadingNote("Confere o valor sem travar ou registrar pagamento.")
                }
                ArcanumActionRow(if (invoice.locked) "Reabrir fatura" else "Fechar e travar", toggleLock, enabled = !busy)
                Text(if (invoice.locked) "As compras encaminhadas mantêm o mês de destino."
                    else "Envia novas compras à próxima fatura livre.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            InvoiceComposition(invoice)
            CardSection {
                OverviewLine("Valor calculado", "", formatMoney(invoice.detailed))
                val declared = invoice.saved?.actualCents ?: invoice.saved?.expectedCents
                if (declared != null) {
                    OverviewLine(if (invoice.saved?.actualCents != null) "Valor informado pelo banco" else "Valor previsto",
                        "", formatMoney(declared))
                    OverviewLine("Diferença", "", formatMoney(declared - invoice.detailed))
                }
                ArcanumActionRow("Corrigir valor da fatura",correct,enabled=!busy && !invoice.locked)
            }
            if (invoice.parts.isNotEmpty()) {
                DetailSwitch(showEntries, !busy, "Ver lançamentos", "Ocultar lançamentos") { showEntries = !showEntries }
                if (showEntries) FinanceCard(compact = true) {
                    FormLabel("Compras detalhadas · ${invoice.parts.size}", br.com.contasalfa.app.ArcanumLineIcons.Cart)
                    invoice.parts.forEach { part ->
                        AmountLine(part.purchase.name, formatMoney(part.cents),
                            if (part.purchase.count == 1) "À vista" else "Parcela ${part.index} de ${part.purchase.count}")
                    }
                    HorizontalDivider()
                    AmountLine("Subtotal das compras", formatMoney(invoice.detailed), strong = true)
                    if (invoice.remainder > 0) AmountLine("Sem detalhamento", formatMoney(invoice.remainder))
                }
            }
            if (invoice.total > 0L || invoice.paid) {
                androidx.compose.material3.FilledTonalButton(modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=MaterialTheme.shapes.extraSmall,onClick = togglePaid, enabled = !busy) {
                    Text(if (invoice.paid) "Estornar pagamento" else "Marcar como paga")
                }
            }
            ArcanumActionRow("Editar cartão", editCard, enabled = !busy)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    })
}

@Composable
private fun CreditExposure(exposure: CardCreditExposure, idealUsagePercent: Int?) {
    val fraction = exposure.utilization
    val excess = exposure.excessCents
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        if (fraction != null) {
            Box(Modifier.size(70.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { fraction.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxSize().semantics { contentDescription = "Utilização do limite de crédito" },
                    color = if (excess != null && excess > 0) colors.error else colors.primary,
                    trackColor = colors.outlineVariant,
                    strokeWidth = 6.dp,
                )
                idealUsagePercent?.let { percent ->
                    Canvas(Modifier.fillMaxSize()) {
                        val angle = Math.toRadians(percent * 3.6 - 90.0)
                        val direction = androidx.compose.ui.geometry.Offset(
                            kotlin.math.cos(angle).toFloat(), kotlin.math.sin(angle).toFloat(),
                        )
                        val edge = size.minDimension / 2f
                        val inner = center + direction * (edge - 8.dp.toPx())
                        val outer = center + direction * edge
                        drawLine(colors.surface, inner, outer, strokeWidth = 4.dp.toPx())
                        drawLine(Color.White, inner, outer, strokeWidth = 2.dp.toPx())
                    }
                }
                Text(java.text.NumberFormat.getPercentInstance().format(fraction), style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 8.dp), maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Crédito comprometido agora", style = MaterialTheme.typography.labelLarge)
            Text(formatMoney(exposure.usedCents), modifier = Modifier.testTag("card-credit-exposure-used"),
                style = MaterialTheme.typography.titleMedium)
            val available = exposure.availableCents
            Text(if (available == null) "Limite não informado" else "Disponível: ${formatMoney(available)}",
                style = MaterialTheme.typography.bodySmall)
            if (fraction != null && idealUsagePercent != null) {
                Text("Uso ideal: $idealUsagePercent%", style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant)
            }
            if (excess != null && excess > 0) {
                Text("Acima do limite: ${formatMoney(excess)}", color = colors.error,
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InstallmentList(
    data: CardSnapshot, card: BankCard, month: YearMonth, onAdvance: (CardPurchase) -> Unit,
    stop: (CardPurchase, String) -> Unit,
) {
    var filter by rememberSaveable(card.id) { mutableIntStateOf(0) }
    var pendingId by rememberSaveable(card.id, month.toString()) { mutableStateOf<String?>(null) }
    var pendingStatus by rememberSaveable(card.id, month.toString()) { mutableStateOf("Finalizado") }
    fun review(purchase: CardPurchase, status: String) {
        pendingStatus = status
        pendingId = purchase.id
    }
    fun isActive(purchase: CardPurchase) = purchase.stoppedAs == null && data.parts(purchase).any { it.month > month }
    val purchases = data.purchases.filter { purchase ->
        purchase.cardId == card.id && purchase.count > 1 &&
            (filter == 1 || isActive(purchase) == (filter == 0))
    }.sortedBy { it.end }
    val active = remember(data, card, month) { data.activeInstallmentTotals(card, month) }
    val colors = MaterialTheme.colorScheme
    val light = colors.surface.luminance() > .5f
    val purple = if (light) Color(0xFF6D4AFF) else Color(0xFFB49AFF)
    Surface(
        Modifier.fillMaxWidth(), shape = AlfaTokens.Card,
        color = if (light) lerp(colors.surface, colors.surfaceVariant, .43f) else lerp(colors.surface, purple, .12f),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Use actual instalment dates and net amounts, including discounts on advances.
            val elapsed = remember(data, card, month) {
                data.purchases.filter { it.cardId == card.id && it.count > 1 && isActive(it) }
                    .sumOf { purchase -> data.parts(purchase).filter { it.month <= month }.sumOf { it.cents } }
            }
            val total = elapsed + active.futureCents
            val progress = if (total > 0L) (elapsed.toDouble() / total).toFloat() else 0f
            FormLabel(card.name, br.com.contasalfa.app.ArcanumLineIcons.Card)
            Text("Parcelamentos ativos · ${active.count}", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
            AmountLine("Futuro", formatMoney(active.futureCents), strong = true)
            LinearProgressIndicator(progress = { progress }, color = purple, trackColor = colors.surfaceContainerHighest,
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(AlfaTokens.Pill))
            AmountLine("Até este mês", formatMoney(elapsed), monthLabel(month))
            AmountLine("Total do período", formatMoney(total))
            if (active.originalCents != total) OverviewLine("Original", "", formatMoney(active.originalCents))
        }
    }
    AlfaSegments(listOf("Ativos", "Todos", "Concluídos"), filter) { filter = it }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) {
            PanelTitle("Suas compras", br.com.contasalfa.app.ArcanumLineIcons.Cart)
        }
        Surface(shape = AlfaTokens.Pill, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
            Text(purchases.size.toString(), Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                .semantics { contentDescription = "Compras no filtro: ${purchases.size}" },
                style = MaterialTheme.typography.labelLarge)
        }
    }
    if (purchases.isEmpty()) FinanceCard {
        ReadingNote("Nenhum parcelamento neste recorte.")
        if (filter != 1) ContextAction(onClick = { filter = 1 }) { Text("Ver todos os parcelamentos") }
    }
    purchases.forEach { purchase ->
        key(purchase.id) {
            val overview = data.installmentOverview(purchase, month)
            val status = purchase.stoppedAs ?: if (isActive(purchase)) "Ativo" else "Finalizado"
            val parts = remember(data, purchase) { data.parts(purchase) }
            val thisMonth = parts.filter { it.month == month }
            // A primeira antecipação retira o SwipeToDismissBox. O estado pertence à compra.
            var expanded by rememberSaveable(purchase.id) { mutableStateOf(false) }
            val advances = remember(purchase) { purchase.advances() }
            var showingSchedule by rememberSaveable(purchase.id) { mutableStateOf(false) }
            val futureParts = parts.filter { it.month > month }
            val row: @Composable () -> Unit = {
                CardSection {
                    Column(Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("installment-${purchase.id}").clickable { expanded = !expanded }, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val shortMonth = java.time.format.DateTimeFormatter.ofPattern("MMM/yy", java.util.Locale.forLanguageTag("pt-BR"))
                        Text(purchase.name, style = MaterialTheme.typography.titleSmall)
                        val period = overview.end?.let { "${purchase.start.format(shortMonth)} – ${it.format(shortMonth)}" }
                        Text(listOfNotNull("${overview.elapsed}/${purchase.count} parcelas", period).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val amount = thisMonth.takeIf { it.isNotEmpty() }?.sumOf { it.cents }
                            Text(amount?.let { formatMoney(it) } ?: "Sem parcela no mês",
                                modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                            Text(if (expanded) "Recolher ▴" else "Parcelas ▾",
                                color = colors.primary, style = MaterialTheme.typography.labelMedium)
                        }
                        val elapsedParts = parts.filter { it.month <= month }.map { it.index }.toSet()
                        Canvas(Modifier.fillMaxWidth().height(6.dp).clip(AlfaTokens.Pill)) {
                            val cell = size.width / purchase.count
                            repeat(purchase.count) { i ->
                                drawRect(if (i + 1 in elapsedParts) purple else colors.surfaceContainerHighest,
                                    androidx.compose.ui.geometry.Offset(i * cell, 0f),
                                    androidx.compose.ui.geometry.Size(cell - minOf(2.dp.toPx(), cell * .25f), size.height))
                            }
                        }
                    }
                    if (!expanded) return@CardSection
                    StatusMark(status, if (status == "Ativo") colors.primary else colors.onSurfaceVariant)
                    if (thisMonth.size > 1) thisMonth.forEach { part ->
                        AmountLine("Parcela ${part.index}", formatMoney(part.cents), monthLabel(part.month))
                    }
                    val value = overview.remainingUniformAmount
                    val remainderLabel = if (value != null) "${overview.remainingCount} × ${formatMoney(value)}"
                        else "${overview.remainingCount} restantes"
                    AmountLine("Parcelas futuras", formatMoney(overview.remainingAmount), remainderLabel, strong = true)
                    overview.end?.let { AmountLine("Término", monthLabel(it)) }
                    if (futureParts.isNotEmpty()) {
                        OutlinedButton(onClick = { showingSchedule = !showingSchedule }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Text(if (showingSchedule) "Ocultar próximas parcelas" else "Ver próximas parcelas")
                        }
                        if (showingSchedule) futureParts.forEach { part ->
                            val invoice = data.invoice(card, part.month)
                            OverviewLine(
                                "${part.index}/${purchase.count} · ${monthLabel(part.month)}",
                                if (invoice.paid) "Fatura quitada" else "Vence ${invoice.due.format(transactionDateFormat)}",
                                formatMoney(part.cents),
                            )
                        }
                    }
                    if (purchase.stopMonth == null) {
                        if (advances.isNotEmpty()) {
                            MovementPanel("Parcelas antecipadas", br.com.contasalfa.app.ArcanumLineIcons.Swap,
                                advances.sortedBy { it.index }.map { "Parcela ${it.index}" to monthLabel(it.destination) },
                                "Desconto total" to formatMoney(advances.sumOf { it.discountCents }))
                        }
                        FilledTonalButton(onClick = { onAdvance(purchase) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Antecipar ou estornar parcelas") }
                    }
                    if (status == "Ativo" && purchase.advancedParts == null) {
                        ContextAction(modifier = Modifier.fillMaxWidth(), onClick = { review(purchase, "Finalizado") }) { Text("Encerrar após este mês") }
                        ContextAction(modifier = Modifier.fillMaxWidth(), onClick = { review(purchase, "Cancelado") }) { Text("Cancelar parcelas") }
                    }
                }
            }
            if (status == "Ativo" && purchase.advancedParts == null) {
                SwipeToDismissBox(
                    state = rememberSwipeToDismissBoxState(confirmValueChange = { target ->
                        when (target) {
                            SwipeToDismissBoxValue.EndToStart -> review(purchase, "Cancelado")
                            SwipeToDismissBoxValue.StartToEnd -> review(purchase, "Finalizado")
                            else -> Unit
                        }
                        false
                    }),
                    backgroundContent = {
                        Surface(Modifier.fillMaxSize(), shape = AlfaTokens.Card, color = MaterialTheme.colorScheme.errorContainer) {
                            Box(Modifier.fillMaxSize().padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                                ReadingNote("Cancelar  ←  Parcela  →  Encerrar")
                            }
                        }
                    },
                ) { row() }
            } else row()
        }
    }
    pendingId?.let { id ->
        data.purchases.firstOrNull { it.id == id && it.stoppedAs == null }?.let { purchase ->
            val cutoff = if (pendingStatus == "Cancelado") month else month.plusMonths(1)
            val preview = br.com.contasalfa.finance.previewInstallmentStop(data, purchase, cutoff)
            ArcanumSheet(
                onDismissRequest = { pendingId = null },
                title = { Text(if (pendingStatus == "Cancelado") "Cancelar parcelas?" else "Encerrar parcelamento?") },
                text = {
                    MovementPanel(purchase.name, br.com.contasalfa.app.ArcanumLineIcons.Calendar,
                        listOf("A partir de" to monthLabel(cutoff), "Parcelas retiradas" to preview.removedCount.toString()),
                        "Retirado do parcelamento" to formatMoney(preview.removedCents))
                    ReadingNote(if (pendingStatus == "Cancelado") "Inclui parcelas deste mês que possam ser retiradas."
                        else "Não altera esta fatura nem as anteriores.")
                    if (preview.protectedCount > 0) ReadingNote("Parcelas mantidas em faturas com pagamento · ${preview.protectedCount}")
                    if (preview.removedCount == 0) ReadingNote("Nenhuma parcela pode ser retirada neste recorte.", warning = true)
                },
                confirmButton = {
                    SheetButton(enabled = preview.removedCount > 0, destructive = true, onClick = {
                        pendingId = null
                        stop(purchase, pendingStatus)
                    }) { Text(if (pendingStatus == "Cancelado") "Confirmar cancelamento" else "Confirmar encerramento") }
                },
                dismissButton = { OutlinedButton(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), onClick = { pendingId = null }) { Text("Voltar") } },
            )
        }
    }
}

@Composable
private fun CardTimeline(
    data: CardSnapshot, card: BankCard, month: YearMonth,
    fixed: (YearMonth) -> Flow<List<FixedCommitment>>, summary: (YearMonth) -> Flow<MonthlySummary>,
) {
    val flow = remember(month) {
        combine((0L..5L).map { index ->
            val period = month.plusMonths(index)
            combine(fixed(period), summary(period)) { items, state ->
                CardTimelineInput(period, items.filter { it.competence == period && !it.income && it.installment == null },
                    if (state.recurringStatement) calculateMonthlyBudget(state, br.com.contasalfa.DemoEnvironment.today()).statementCents else 0)
            }
        }) { it.toList() }
    }
    val entries by flow.collectAsStateWithLifecycle(initialValue = emptyList())
    val months = remember(data, card, entries) { data.timeline(card, entries) }
    val scale = months.maxOfOrNull { it.totalCents }?.coerceAtLeast(1L) ?: 1L
    var opened by rememberSaveable(card.id, month.toString()) { mutableStateOf<String?>(null) }
    val colors = MaterialTheme.colorScheme
    FinanceCard {
        PanelTitle("Próximos 6 meses", br.com.contasalfa.app.ArcanumLineIcons.Calendar)
        Text(card.name, style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
        listOf("Parcelas" to colors.primary, "Fixos" to colors.secondary,
            "Faturas não detalhadas e recorrentes" to colors.tertiary).forEach { (label, tint) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(10.dp).background(tint, RoundedCornerShape(4.dp)))
                Text(label, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
        months.forEach { entry ->
            val parts = entry.bill.detailed
            val fixedAmount = entry.fixedCents
            val recurring = entry.recurringCents
            val total = entry.totalCents
            val freed = entry.freedCents
            Surface(onClick = { opened = entry.month.toString() },
                modifier = Modifier.fillMaxWidth().testTag("timeline-${entry.month}"),
                color = colors.surfaceContainerHigh, shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AmountLine(monthLabel(entry.month), formatMoney(total), strong = true)
                    Row(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)).background(colors.surfaceVariant)) {
                        if (parts > 0) Box(Modifier.weight(parts.toFloat()).fillMaxHeight().background(colors.primary))
                        if (fixedAmount > 0) Box(Modifier.weight(fixedAmount.toFloat()).fillMaxHeight().background(colors.secondary))
                        if (recurring > 0) Box(Modifier.weight(recurring.toFloat()).fillMaxHeight().background(colors.tertiary))
                        if (scale > total) Spacer(Modifier.weight((scale - total).toFloat()))
                    }
                    if (freed > 0) Text("Em ${monthLabel(entry.month.plusMonths(1)).lowercase(brazil)} você libera ${formatMoney(freed)} por mês",
                        style = MaterialTheme.typography.labelMedium, color = colors.primary)
                }
            }
        }
    }
    months.firstOrNull { it.month.toString() == opened }?.let { entry ->
        val bill = entry.bill
        ArcanumSheet(onDismissRequest = { opened = null }, title = { Text(monthLabel(entry.month)) }, text = {
            MovementPanel(card.name, br.com.contasalfa.app.ArcanumLineIcons.Card,
                listOf("Parcelas" to formatMoney(bill.detailed), "Fixos" to formatMoney(entry.fixedCents),
                    "Demais faturas" to formatMoney(entry.recurringCents)),
                "Total do mês" to formatMoney(entry.totalCents))
            bill.parts.forEach { AmountLine(it.purchase.name, formatMoney(it.cents), "Parcela ${it.index} de ${it.purchase.count}") }
            entry.fixed.forEach { AmountLine(it.name, formatMoney(it.cents), "Compromisso fixo") }
            if (entry.recurringCents > 0) AmountLine("Faturas previstas", formatMoney(entry.recurringCents))
            if (bill.total == 0L && entry.fixed.isEmpty() && entry.recurringCents == 0L) Text("Sem compromissos registrados.")
        })
    }
}

private val registrationCardColors = listOf(
    "Roxo" to 0xFFC5AEF7, "Pêssego" to 0xFFF5C49B, "Verde" to 0xFF9FD8C3,
    "Azul" to 0xFF9FB8FF, "Rosa" to 0xFFF0A8C8,
)

private val cardColors = listOf("Roxo" to 0xFF8067F2, "Azul" to 0xFF287FA8, "Verde" to 0xFF359971,
    "Laranja" to 0xFFD98149, "Rosa" to 0xFFC34B76, "Turquesa" to 0xFF346F74,
    "Preto" to 0xFF000000, "Branco" to 0xFFFFFFFF, "Cinza" to 0xFF808080, "Amarelo" to 0xFFFFD600)

@Composable
private fun CardForm(card: BankCard?, busy: Boolean, error: String?, close: () -> Unit, draft: List<String>,
    save: (String, Long, Int, Int, Long?, Int?) -> Unit) {
    var name by rememberSaveable { mutableStateOf((card?.name ?: draft.getOrNull(0)).orEmpty()) }
    var closing by rememberSaveable { mutableStateOf((card?.closeDay?.toString() ?: draft.getOrNull(3)).orEmpty()) }
    var due by rememberSaveable { mutableStateOf((card?.dueDay?.toString() ?: draft.getOrNull(4)).orEmpty()) }
    var limit by rememberSaveable { mutableStateOf((card?.limitCents ?: draft.getOrNull(1)?.toLongOrNull())?.let(::moneyInput).orEmpty()) }
    var color by rememberSaveable { mutableLongStateOf(card?.color ?: draft.getOrNull(2)?.toLongOrNull() ?: cardColors.first().second) }
    val c = closing.toIntOrNull()
    val d = due.toIntOrNull()
    val limitCents = parseMoney(limit)
    var ideal by rememberSaveable { mutableStateOf(card?.idealUsagePercent?.toString().orEmpty()) }
    val idealPercent = ideal.toIntOrNull()
    val idealValid = ideal.isBlank() || idealPercent?.let { it in 1..100 } == true
    val background = lerp(Color(color.toInt()), MaterialTheme.colorScheme.surface, .2f)
    val foreground = br.com.contasalfa.app.readableOn(background)
    var hsv by rememberSaveable {
        mutableStateOf(FloatArray(3).also { android.graphics.Color.colorToHSV(color.toInt(), it) })
    }
    ArcanumSheet(onDismissRequest = close, title = { Text(if (card == null) "Novo cartão" else "Editar cartão") }, text = {
        Surface(Modifier.fillMaxWidth().heightIn(min = if (compactTextSpace()) 188.dp else 152.dp), shape = AlfaTokens.Card,
            color = background, contentColor = foreground) {
            WalletCardFace(name.ifBlank { "Nome do cartão" }, limitCents, background, foreground)
        }
        AlfaField(name, { name = it }, { Text("Nome") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        SheetMoneyField(limit, { limit = it }, "Limite total · opcional", !busy)
        AlfaField(
            ideal, { ideal = it.filter { character -> character in '0'..'9' }.take(3) },
            label = { Text("Limite ideal (%) · opcional") },
            modifier = Modifier.fillMaxWidth(), enabled = !busy, singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
            supportingText = {
                val personal = idealCardUsageCents(limitCents, idealPercent)
                Text(when {
                    !idealValid -> "Informe um percentual de 1 a 100."
                    personal != null -> "Referência pessoal: ${formatMoney(personal)}"
                    else -> "Referência para o gráfico de utilização."
                })
            },
        )
        FormLabel("Ciclo da fatura", br.com.contasalfa.app.ArcanumLineIcons.Calendar)
        MetricGroup { slot ->
            AlfaField(closing, { closing = it.filter(Char::isDigit).take(2) }, { Text("Fechamento") }, modifier = slot.testTag("card-closing-day"),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
            AlfaField(due, { due = it.filter(Char::isDigit).take(2) }, { Text("Vencimento") }, modifier = slot,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
        }
        val cycleIssue = when {
            closing.isNotBlank() && (c == null || c !in 1..31) -> "O fechamento deve ficar entre os dias 1 e 31."
            due.isNotBlank() && (d == null || d !in 1..31) -> "O vencimento deve ficar entre os dias 1 e 31."
            else -> null
        }
        if (cycleIssue != null) ReadingNote(cycleIssue, warning = true)
        FormLabel("Cor do cartão", br.com.contasalfa.app.ArcanumLineIcons.Card)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = ((maxWidth + 6.dp) / 54.dp).toInt().coerceIn(1, 5)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                cardColors.chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { (label, choice) ->
                            val active = color == choice
                            val fill = Color(choice.toInt())
                            Surface(onClick = {
                                color = choice
                                hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(choice.toInt(), it) }
                            }, enabled = !busy, modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                .semantics { contentDescription = label; selected = active },
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                shape = RoundedCornerShape(14.dp), color = fill) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (active) Icon(br.com.contasalfa.app.ArcanumLineIcons.Check, null,
                                        tint = br.com.contasalfa.app.readableOn(fill))
                                }
                            }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        var tune by rememberSaveable { mutableStateOf(false) }
        DetailSwitch(tune, !busy, "Ajustar cor", "Recolher ajuste de cor") { tune = !tune }
        if (tune) {
            val swatch = Color(color.toInt())
            Surface(Modifier.fillMaxWidth(), color = swatch, shape = RoundedCornerShape(14.dp),
                contentColor = br.com.contasalfa.app.readableOn(swatch)) {
                Text("#%06X".format(color and 0xFFFFFFL), Modifier.padding(14.dp), style = MaterialTheme.typography.titleSmall)
            }
            listOf("Matiz", "Saturação", "Brilho").forEachIndexed { index, label ->
                val display = if (index == 0) "${kotlin.math.round(hsv[index]).toInt()}°"
                    else "${kotlin.math.round(hsv[index] * 100f).toInt()}%"
                AmountLine(label, display)
                Slider(
                    value = hsv[index],
                    onValueChange = { value ->
                        val updated = hsv.copyOf()
                        updated[index] = value
                        hsv = updated
                        color = android.graphics.Color.HSVToColor(updated).toLong() and 0xffffffffL
                    },
                    modifier = Modifier.semantics { contentDescription = "$label do cartão" },
                    enabled = !busy,
                    valueRange = if (index == 0) 0f..359f else 0f..1f,
                )
            }
            val initialColor = card?.color ?: draft.getOrNull(2)?.toLongOrNull() ?: cardColors.first().second
            OutlinedButton(onClick = {
                color = initialColor
                hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(initialColor.toInt(), it) }
            }, enabled = !busy && color != initialColor, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Restaurar cor inicial")
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }, confirmButton = {
        SheetButton(enabled = !busy && name.isNotBlank() && c != null && c in 1..31 && d != null && d in 1..31 &&
            idealValid && (limit.isBlank() || (limitCents ?: 0L) > 0L), onClick = {
            save(name, color, checkNotNull(c), checkNotNull(d), limitCents, idealPercent)
        }) { Text("Salvar cartão") }
    })
}

@Composable
private fun EarlyInvoicePayment(
    invoice: CardInvoice, today: LocalDate, busy: Boolean, error: String?, close: () -> Unit,
    register: (Long, LocalDate) -> Unit,
) {
    var amountText by rememberSaveable(invoice.card.id, invoice.month.toString(), invoice.remainingCents) {
        mutableStateOf(moneyInput(invoice.remainingCents))
    }
    var dateText by rememberSaveable(invoice.card.id, invoice.month.toString()) {
        mutableStateOf(today.format(transactionDateFormat))
    }
    val amount = parseMoney(amountText)
    val date = runCatching { LocalDate.parse(dateText, transactionDateFormat) }.getOrNull()
        ?.takeIf { it.format(transactionDateFormat) == dateText }
    val warning = when {
        invoice.paid || invoice.remainingCents <= 0L -> "Esta fatura não tem saldo em aberto."
        date == null || date > today || date >= invoice.due -> "Informe uma data até hoje e anterior ao vencimento."
        invoice.payments.any { it.date == date } -> "Já existe um pagamento nesse dia. Confira em Pagamentos e estornos."
        amount == null || amount !in 1L..invoice.remainingCents -> "Informe um valor até o saldo em aberto."
        amount == invoice.remainingCents && invoice.payments.any { it.date > date } ->
            "A quitação precisa ocorrer após os outros pagamentos."
        else -> null
    }
    ArcanumSheet(onDismissRequest = close, title = { Text("Registrar pagamento antecipado") }, text = {
        MovementPanel(invoice.card.name, br.com.contasalfa.app.ArcanumLineIcons.Card,
            listOf("Fatura" to monthLabel(invoice.month), "Vencimento" to invoice.due.format(transactionDateFormat),
                "Em aberto" to formatMoney(invoice.remainingCents)),
            if (warning == null && amount != null) "Saldo após o pagamento" to formatMoney(invoice.remainingCents - amount)
            else "Já pago" to formatMoney(invoice.paidCents))
        FormLabel("Pagamento já feito ao banco", br.com.contasalfa.app.ArcanumLineIcons.Check)
        SheetMoneyField(amountText, { amountText = it }, "Valor pago", !busy)
        AlfaField(dateText, { dateText = it.take(10) }, { Text("Data do pagamento · DD/MM/AAAA") },
            modifier = Modifier.fillMaxWidth(), enabled = !busy, singleLine = true)
        if (warning != null) ReadingNote(warning, warning = true)
        ReadingNote("O app não transfere dinheiro, antecipa parcelas ou altera o fechamento da fatura.")
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }, confirmButton = {
        SheetButton(enabled = !busy && warning == null, onClick = {
            if (warning == null && amount != null && date != null) register(amount, date)
        }) { Text("Registrar pagamento") }
    }, dismissButton = {
        ContextAction(onClick = close, enabled = !busy) { Text("Voltar") }
    })
}

@Composable
private fun ConfirmInvoiceValue(
    invoice: CardInvoice, busy: Boolean, error: String?, close: () -> Unit, save: (Long) -> Unit,
) {
    var text by rememberSaveable(invoice.card.id, invoice.month.toString(), invoice.total, invoice.saved?.actualCents) {
        mutableStateOf((invoice.saved?.actualCents ?: invoice.total).takeIf { it > 0L }?.let(::moneyInput).orEmpty())
    }
    val amount = parseMoney(text)
    ArcanumSheet(onDismissRequest = close, title = { Text("Confirmar valor") }, text = {
        MovementPanel(invoice.card.name, br.com.contasalfa.app.ArcanumLineIcons.Card,
            listOf("Fatura" to monthLabel(invoice.month), "Compras lançadas" to formatMoney(invoice.detailed)),
            "Total da fatura" to (amount?.let { formatMoney(maxOf(invoice.detailed, it)) } ?: "A definir"))
        SheetMoneyField(text, { text = it }, "Valor informado pelo banco", enabled = !busy)
        if (amount != null && amount < invoice.detailed) ReadingNote("O total inclui, no mínimo, as compras já lançadas.")
        if (amount == null && text.isNotBlank()) ReadingNote("Informe um valor maior que zero.", warning = true)
        ReadingNote("Confirmar o valor mantém a fatura aberta para novas compras e não registra pagamento.")
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }, confirmButton = {
        SheetButton(enabled = !busy && !invoice.paid && amount != null,
            onClick = { amount?.let(save) }) { Text("Confirmar valor") }
    }, dismissButton = {
        ContextAction(onClick = close, enabled = !busy) { Text("Voltar") }
    })
}

@Composable
private fun CorrectInvoice(invoice: CardInvoice, busy: Boolean, error: String?, reminder: Int?, minimum: Long?, close: () -> Unit, save: (Long?, Long?, Int?, Long?) -> Unit) {
    var expected by rememberSaveable { mutableStateOf(invoice.saved?.expectedCents?.let(::moneyInput).orEmpty()) }
    var actual by rememberSaveable { mutableStateOf(invoice.saved?.actualCents?.let(::moneyInput).orEmpty()) }
    var lead by rememberSaveable { mutableStateOf(reminder?.toString().orEmpty()) }
    val e = parseMoney(expected)
    val a = parseMoney(actual)
    var minimumText by rememberSaveable { mutableStateOf(minimum?.let(::moneyInput).orEmpty()) }
    val min = parseMoney(minimumText)
    ArcanumSheet(onDismissRequest = close, title = { Text("Corrigir valor da fatura") }, text = {
        MovementPanel(invoice.card.name, br.com.contasalfa.app.ArcanumLineIcons.Card,
            listOf("Fatura" to monthLabel(invoice.month), "Compras lançadas" to formatMoney(invoice.detailed)),
            "Total atual" to formatMoney(invoice.total))
        FormLabel("Valores do banco", br.com.contasalfa.app.ArcanumLineIcons.Edit)
        SheetMoneyField(expected, { expected = it }, "Valor esperado", !busy)
        SheetMoneyField(actual, { actual = it }, "Valor real", !busy)
        ReadingNote("O valor real tem prioridade. O total inclui, no mínimo, as compras já lançadas.")
        FormLabel("Pagamento e aviso", br.com.contasalfa.app.ArcanumLineIcons.Calendar)
        SheetMoneyField(minimumText, { minimumText = it }, "Mínimo da fatura (opcional)", !busy)
        if ((expected.isNotBlank() && e == null) || (actual.isNotBlank() && a == null) ||
            (minimumText.isNotBlank() && min == null)) ReadingNote("Informe valores positivos ou deixe os campos em branco.", warning = true)
        LeadDaysField(lead, { lead = it }, "Dias de antecedência · opcional")
        if (lead.isNotBlank() && lead.toIntOrNull()?.let { it in 0..30 } != true)
            ReadingNote("Escolha de 0 a 30 dias de antecedência.", warning = true)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }, confirmButton = {
        SheetButton(enabled = !busy && (expected.isBlank() || e != null) && (actual.isBlank() || a != null) &&
            (lead.isBlank() || lead.toIntOrNull()?.let { it in 0..30 } == true) &&
            (minimumText.isBlank() || min != null),
            onClick = { save(e, a, lead.toIntOrNull(), min) }) { Text("Salvar valores") }
    })
}

@Composable
private fun CardSection(content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = AlfaTokens.Card, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@Composable
private fun InvoiceComposition(invoice: CardInvoice) {
    val colors = MaterialTheme.colorScheme
    val income = incomeAccent()
    val paidInParts = invoice.parts.filter { it.purchase.count > 1 }.sumOf { it.cents }
    val oneTime = invoice.parts.filter { it.purchase.count == 1 }.sumOf { it.cents }
    val slices = listOf(
        Triple("Parcelas", paidInParts, colors.primary),
        Triple("À vista", oneTime, income),
        Triple("Sem detalhamento", invoice.remainder, colors.outline),
    ).filter { it.second > 0L }
    CardSection {
        Text("Composição", style = MaterialTheme.typography.titleMedium)
        if (slices.isEmpty()) Text("Nenhuma cobrança nesta fatura.")
        else {
            Row(Modifier.fillMaxWidth().height(10.dp).clip(AlfaTokens.Pill),
                horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                slices.forEach { (_, cents, color) -> Box(Modifier.weight(cents.toFloat()).fillMaxHeight().background(color)) }
            }
            slices.forEach { (label, cents, color) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(7.dp).clip(AlfaTokens.Pill).background(color))
                    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    Text(formatMoney(cents), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun InstallmentCard(data: CardSnapshot, card: BankCard, purchase: CardPurchase, month: YearMonth) {
    CardSection { InstallmentSummary(data, card, purchase, month) }
}

@Composable
private fun InstallmentSummary(data: CardSnapshot, card: BankCard, purchase: CardPurchase, month: YearMonth) {
    val colors = MaterialTheme.colorScheme
    val paidColor = incomeAccent()
    val parts = remember(data, purchase) { data.parts(purchase) }
    val paid = remember(data, card, parts) {
        parts.filter { data.invoice(card, it.month).paid }.mapTo(hashSetOf()) { it.index }
    }
    val overview = remember(data, purchase, month) { data.installmentOverview(purchase, month) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(34.dp).background(colors.surfaceContainerHighest, AlfaTokens.Card),
            contentAlignment = Alignment.Center) { Icon(Icons.Outlined.ShoppingCart, null, Modifier.size(24.dp)) }
        Column(Modifier.weight(1f)) {
            Text(purchase.name, style = MaterialTheme.typography.titleSmall)
            Text("${paid.size} de ${purchase.count} pagas", style = MaterialTheme.typography.bodySmall)
        }
        Column(horizontalAlignment = Alignment.End) {
            (overview.current?.cents ?: overview.remainingUniformAmount)?.let {
                Text(formatMoney(it), style = MaterialTheme.typography.labelLarge)
            }
            Text("Resta ${formatMoney(overview.remainingAmount)}", style = MaterialTheme.typography.bodySmall)
        }
    }
    Canvas(Modifier.fillMaxWidth().height(6.dp).clip(AlfaTokens.Pill)) {
        val count = purchase.count.coerceAtLeast(1)
        val cell = size.width / count
        val gap = minOf(2.dp.toPx(), cell * 0.25f)
        repeat(count) { index ->
            drawRect(
                color = if (index + 1 in paid) paidColor else colors.surfaceContainerHighest,
                topLeft = androidx.compose.ui.geometry.Offset(index * cell, 0f),
                size = androidx.compose.ui.geometry.Size(cell - if (index == count - 1) 0f else gap, size.height),
            )
        }
    }
}


@Composable
private fun InvoiceHistoryAction(
    label: String, detail: String, amount: String, overdue: Boolean = false,
    expanded: Boolean = false, settled: Boolean = false, open: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = open, modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraSmall, color = colors.surface,
        contentColor = colors.onSurface) {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleSmall)
                if (compactTextSpace()) Text(amount, style = MaterialTheme.typography.labelLarge)
                val tint = when {
                    overdue -> colors.error
                    settled -> br.com.contasalfa.app.incomeAccent()
                    else -> colors.tertiary
                }
                Surface(shape = AlfaTokens.Pill, color = tint.copy(alpha = .12f)) {
                    Text(detail, Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall, color = tint)
                }
            }
            if (!compactTextSpace()) Text(amount, style = MaterialTheme.typography.labelLarge)
            Text(if (expanded) "⌃" else "›", color = colors.onSurfaceVariant)
        }
    }
}

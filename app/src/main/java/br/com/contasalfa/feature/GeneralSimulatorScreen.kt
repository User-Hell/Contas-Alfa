package br.com.contasalfa.feature

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import br.com.contasalfa.app.ArcanumLineIcons
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.contasalfa.data.ScenarioStore
import br.com.contasalfa.data.CardSnapshot
import br.com.contasalfa.finance.*
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GeneralSimulatorScreen(store: ScenarioStore, currentReference: ScenarioReference?, cards: CardSnapshot = CardSnapshot()) {
    val scenarios by store.scenarios.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var registeredScenario by rememberSaveable { mutableStateOf<String?>(null) }
    var addingHypothesis by rememberSaveable { mutableStateOf(false) }
    var amount by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var startMonth by rememberSaveable { mutableStateOf<String?>(null) }
    var endMonth by rememberSaveable { mutableStateOf("") }
    var recurring by rememberSaveable { mutableStateOf(false) }
    var editingIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var expense by rememberSaveable { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    var action by rememberSaveable { mutableStateOf<String?>(null) }
    var comparisonIds by rememberSaveable(selected) { mutableStateOf(arrayListOf<String>()) }
    var renamed by rememberSaveable { mutableStateOf("") }
    var purchaseIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var advanceIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var sourceIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var shownRevision by rememberSaveable(selected) { mutableStateOf<Int?>(null) }
    var revisionsExpanded by rememberSaveable(selected) { mutableStateOf(false) }
    val editTarget = remember { BringIntoViewRequester() }
    var removalIndex by rememberSaveable(selected) { mutableStateOf<Int?>(null) }
    val active = scenarios.find { it.id == selected }
    fun resetHypothesis() {
        addingHypothesis = false
        editingIndex = null
        purchaseIndex = null
        advanceIndex = null
        sourceIndex = null
        description = ""
        amount = ""
        expense = true
        startMonth = null
        endMonth = ""
        recurring = false
    }
    fun persist(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = false
        scope.launch {
            try { action() }
            catch (failure: CancellationException) { throw failure }
            catch (_: Exception) { error = true }
            finally { busy = false }
        }
    }
    FinanceScreen(title = null, scrollKey = active?.id) {
        val back: (() -> Unit)? = if (active == null) LocalPageBack.current else {
            { if (!busy) { resetHypothesis(); selected = null } }
        }
        ReferenceHeader(back, null) {
            Text(if (active == null) "Meus cenários" else "Simulador financeiro", style = MaterialTheme.typography.titleMedium)
        }
        if (active == null) {
            if (scenarios.isEmpty()) {
                ArcanumEmptyState(br.com.contasalfa.app.ArcanumLineIcons.Chart, "Nenhum cenário",
                    "Simule uma compra ou imprevisto sem mexer nos seus registros.",
                    primaryLabel = "Novo cenário", onPrimary = if (!busy && currentReference != null) ({ creating = true }) else null)
            } else
            SectionCard {
                SectionLabel("Cenários salvos neste aparelho",scenarios.size)

                SheetButton(enabled = !busy && currentReference != null, onClick = { creating = true }) {
                    Text("Criar cenário")
                }
            }
            if (creating && currentReference != null) {
                val baseDate = LocalDate.ofEpochDay(currentReference.capturedEpochDay).format(transactionDateFormat)
                val saved = scenarios.firstOrNull { it.id == registeredScenario }
                fun coverage(count: Int) = currentReference.coverageFor(count)
                RegistrationWizard(
                    title = "Novo cenário",
                    steps = listOf(
                        RegistrationStep("Nome", "Como se chama o cenário?", placeholder = "Ex.: mudança de cidade"),
                        RegistrationStep("Horizonte", "Quanto tempo quer simular?", RegistrationInput.Choice,
                            options = listOf(6, 12, 24).map { RegistrationChoice(it.toString(), "$it meses", ArcanumLineIcons.Calendar, detail = coverage(it).detail) }),
                    ),
                    preview = { index, _ ->
                        if (index == 0) {
                            FormLabel("Base de $baseDate", ArcanumLineIcons.Calendar)
                            ReadingNote("As hipóteses ficam somente neste cenário. Seus lançamentos não mudam.")
                        }
                    },
                    reviewPanel = { values ->
                        val window = coverage(values[1].toInt())
                        MovementPanel(values[0].trim(), ArcanumLineIcons.Chart,
                            listOf("Base" to baseDate, "Horizonte solicitado" to "${window.requested} meses",
                                "Período disponível" to window.span), "Cobertura" to window.count)
                        if (window.known < window.requested) ReadingNote(
                            "O cenário mantém o prazo escolhido. Os meses sem base ficam sem valor.", warning = true)
                    },
                    receiptPanel = { values ->
                        val window = saved?.let { it.reference.coverageFor(it.displayHorizon) } ?: coverage(values[1].toInt())
                        MovementPanel(values[0].trim(), ArcanumLineIcons.Check,
                            listOf("Horizonte solicitado" to "${window.requested} meses", "Cobertura" to window.count),
                            "Período disponível" to window.span)
                        ReadingNote("Concluir abre o cenário para incluir hipóteses.")
                    },
                    busy = busy,
                    error = "Não foi possível salvar o cenário.".takeIf { error },
                    close = {
                        creating = false
                        registeredScenario?.let { selected = it }
                        registeredScenario = null
                    },
                    save = { values, done ->
                        val scenario = FinancialScenario(UUID.randomUUID().toString(), values[0].trim(), currentReference,
                            displayHorizon = values[1].toInt())
                        persist { store.save(scenario); registeredScenario = scenario.id; done() }
                    },
                    undo = { done -> registeredScenario?.let { id -> persist { store.delete(id); registeredScenario = null; done() } } },
                    tint = { RegistrationYellow },
                )
            }
            scenarios.forEach { scenario ->
                SectionCard {
                    val pressure = remember(scenario) { scenario.months().take(scenario.displayHorizon).scenarioPressure() }
                    PanelTitle(scenario.name, ArcanumLineIcons.Chart)
                    Text("Base de ${LocalDate.ofEpochDay(scenario.reference.capturedEpochDay).format(transactionDateFormat)}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    CoverageStrip(scenario.reference.coverageFor(scenario.displayHorizon))
                    AmountLine("Hipóteses", scenario.changes.size.toString())
                    AmountLine("Meses em déficit", if (pressure.lowest == null) "Sem base" else pressure.deficitMonths.toString(),
                        ink = if (pressure.deficitMonths > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("open-scenario-${scenario.id}"), enabled = !busy,
                            onClick = { resetHypothesis(); selected = scenario.id }) { Text("Abrir") }
                        OutlinedButton(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !busy, onClick = {
                            val copy = scenario.copy(id = UUID.randomUUID().toString(), name = "${scenario.name} (cópia)")
                            persist { store.save(copy); resetHypothesis(); selected = copy.id }
                        }) { Text("Duplicar") }
                    }
                }
            }
            // The reference arrives asynchronously. Keep existing scenario controls at stable coordinates.
            if (currentReference == null && scenarios.isNotEmpty()) {
                ReadingNote("Aguardando a referência do orçamento para criar outro cenário.")
            }
            currentReference?.let { reference ->
                val series = reference.margins.toSortedMap().entries.take(12)
                if (series.isNotEmpty() && series.all { it.value != null }) FinanceCard {
                    FormLabel("Simulador financeiro", ArcanumLineIcons.Trend)
                    Text("Margem livre antes da simulação", style = MaterialTheme.typography.labelMedium)
                    ReferenceBalanceTrace(series.map { checkNotNull(it.value) }, "Margem livre prevista por mês")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(monthLabel(series.first().key), style = MaterialTheme.typography.labelSmall)
                        Text(monthLabel(series.last().key), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        } else {
            val colors = MaterialTheme.colorScheme
            val months = remember(active) { active.months().take(active.displayHorizon) }
            val pressure = remember(months) { months.scenarioPressure() }
            val lowest = pressure.lowest
            val editorOpen = editingIndex != null || purchaseIndex != null || advanceIndex != null || sourceIndex != null
            val hypothesisStatuses = remember(active) { active.changeStatuses() }
            val totals = remember(months) { months.accumulatedScenarioMargins().lastOrNull() }
            SectionCard {
                PanelTitle(active.name, ArcanumLineIcons.Chart)
                ContextAction(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = { resetHypothesis(); selected = null }) {
                    Text("Cenários (${scenarios.size})")
                }
                ReadingNote("Simulação · Base de ${LocalDate.ofEpochDay(active.reference.capturedEpochDay).format(transactionDateFormat)}. Os registros reais não mudam.")
                CoverageStrip(active.reference.coverageFor(active.displayHorizon))
                AmountLine("Original (${months.size}m)",totals?.originalCents?.let(::formatMoney)?:"Sem base")
                AmountLine("Simulado (${months.size}m)",totals?.simulatedCents?.let(::formatMoney)?:"Sem base")
                androidx.compose.material3.HorizontalDivider()
                val impact=totals?.impactCents()
                AmountLine("Impacto líquido",impact?.let(::formatMoney)?:"Sem base","",true,
                    if(impact==null||impact==0L) colors.onSurface else if(impact<0) colors.error else br.com.contasalfa.app.incomeAccent())
            }
            SectionCard {
                PanelTitle("Trajetória Original × Simulada",br.com.contasalfa.app.ArcanumLineIcons.Trend)
                ScenarioImpactChart(active, months)
            }
            SectionCard {
                PanelTitle("Hipóteses do cenário",br.com.contasalfa.app.ArcanumLineIcons.List) {
                    androidx.compose.material3.FilledTonalButton(enabled = !busy && !editorOpen && months.isNotEmpty(), onClick = { addingHypothesis = true }) {
                        Text("+ Nova hipótese")
                    }
                }
                if (active.changes.isEmpty()) ArcanumEmptyMessage("Sem hipóteses neste cenário.")
                active.changes.forEachIndexed { index, item ->
                        val collides = item.advance?.let { move ->
                            active.changes.withIndex().any { (otherIndex, other) ->
                                otherIndex != index && other.enabled && other.advance?.let(move::conflictsWith) == true
                            }
                        } ?: active.changes.withIndex().any { (otherIndex, other) ->
                            otherIndex != index && other.enabled && other.officialChange != null &&
                                item.officialChange?.conflictsWith(other.officialChange) == true
                        }
                    if (index > 0) HorizontalDivider()
                    val period = when (item.lastMonth) {
                        item.month -> monthLabel(item.month)
                        null -> "Desde ${monthLabel(item.month)}"
                        else -> "${monthLabel(item.month)} a ${monthLabel(item.lastMonth)}"
                    }
                    val available = !busy && !editorOpen && (item.enabled || !collides)
                    Row(Modifier.fillMaxWidth().toggleable(item.enabled, enabled = available, role = Role.Checkbox) { enabled ->
                        val changes = active.changes.mapIndexed { i, change ->
                            if (i == index) change.copy(enabled = enabled) else change
                        }
                        persist { store.save(active.copy(changes = changes)) }
                    }.heightIn(min = 56.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(item.description, style = MaterialTheme.typography.titleSmall)
                            Text(period, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                            Text(formatMoney(item.presentedAmount()), style = MaterialTheme.typography.titleSmall)
                            Text(hypothesisStatuses[index].label, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        }
                        androidx.compose.material3.Checkbox(checked = item.enabled, enabled = available, onCheckedChange = null)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(modifier = Modifier.testTag("edit-hypothesis-$index"), enabled = !busy && !editorOpen, onClick = {
                            if (item.officialChange != null) {
                                resetHypothesis()
                                sourceIndex = index
                                return@OutlinedButton
                            }
                            if (item.advance != null) {
                                resetHypothesis()
                                advanceIndex = index
                                return@OutlinedButton
                            }
                            if (item.purchase != null) {
                                resetHypothesis()
                                purchaseIndex = index
                                return@OutlinedButton
                            }
                            editingIndex = index
                            startMonth = item.month.toString()
                            recurring = item.lastMonth != item.month
                            endMonth = if (recurring) item.lastMonth?.toString().orEmpty() else ""
                            description = item.description
                            expense = item.deltaCents < 0
                            amount = formatBalance(kotlin.math.abs(item.deltaCents))
                        }) { Text("Editar") }
                        OutlinedButton(enabled = !busy && !editorOpen, onClick = { removalIndex = index }) {
                            Text("Remover", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
            if (!editorOpen && months.isNotEmpty()) SectionCard {
                FormLabel("Outras simulações", ArcanumLineIcons.Sliders)
                ArcanumActionRow("Hipótese recorrente ou avançada", { editingIndex = -1 }, enabled = !busy)
                ArcanumActionRow("Simular aquisição", { purchaseIndex = -1 }, enabled = !busy)
                if (active.reference.officialSources.isNotEmpty()) {
                    ArcanumActionRow("Ajustar fonte oficial", { sourceIndex = -1 }, enabled = !busy)
                }
                if (active.reference.cardBills.isNotEmpty()) {
                    ArcanumActionRow("Simular antecipação de fatura", { advanceIndex = -1 }, enabled = !busy)
                }
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = lerp(colors.surfaceContainer, colors.primary, .09f),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FormLabel("Dados da referência", ArcanumLineIcons.Calendar)
                    Text("Referência v${active.referenceVersion} · ${LocalDate.ofEpochDay(active.reference.capturedEpochDay).format(transactionDateFormat)}",
                        style = MaterialTheme.typography.labelMedium)
                    val current = currentReference
                    if (current != null && !current.matches(active.reference)) {
                        Text("Os dados atuais diferem da referência salva.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    val day = active.reference.startDay
                    Text(if (day == null) "Referência legada. Atualize para aplicar a competência financeira atual."
                        else "Início da competência: dia $day.", style = MaterialTheme.typography.bodySmall)
                    Text("As hipóteses são salvas apenas neste cenário.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            ArcanumActionRow("Atualizar referência", {
                currentReference?.let { fresh -> persist { store.reviseReference(active.id, fresh) } }
            }, enabled = !busy && currentReference != null)
            if (active.previousReferences.isNotEmpty()) {
                SectionCard {
                    ContextAction(onClick = { revisionsExpanded = !revisionsExpanded }) { Text("Revisões da referência") }
                    if (revisionsExpanded) {
                        active.previousReferences.forEachIndexed { index, reference ->
                            ContextAction(onClick = { shownRevision = index }) {
                                Text("v${index + 1} · ${LocalDate.ofEpochDay(reference.capturedEpochDay).format(transactionDateFormat)}")
                            }
                        }
                    }
                    shownRevision?.let { index ->
                        active.previousReferences.getOrNull(index)?.let { reference ->
                            Text("Margem da referência v${index + 1}")
                            reference.margins.toSortedMap().entries.take(12).forEach { (month, margin) ->
                                Text("${monthLabel(month)} · ${margin?.let(::formatMoney) ?: "Sem base"}")
                            }
                            ContextAction(enabled = !busy, onClick = {
                                persist { store.reviseReference(active.id, reference); shownRevision = null }
                            }) { Text("Usar como nova revisão") }
                        }
                    }
                }
            }
            ArcanumActionRow("Renomear cenário", { renamed = active.name; action = "rename" }, enabled = !busy)
            OutlinedButton(onClick = { action = "delete" }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text("Excluir cenário", color = colors.error)
            }
            if (action != null) {
                val deleting = action == "delete"
                ArcanumSheet(
                    onDismissRequest = { if (!busy) action = null },
                    title = { Text(if (deleting) "Excluir cenário?" else "Renomear cenário") },
                    text = {
                        if (deleting) {
                            MovementPanel(active.name, ArcanumLineIcons.Chart,
                                listOf("Hipóteses" to active.changes.size.toString()), "Cobertura" to active.reference.coverageFor(active.displayHorizon).count)
                            ReadingNote("A exclusão remove o cenário e suas hipóteses. Os registros financeiros permanecem.", warning = true)
                        } else {
                            AmountLine("Nome atual", active.name)
                            OutlinedTextField(renamed, { renamed = it }, Modifier.fillMaxWidth(), enabled = !busy,
                                label = { Text("Nome do cenário") }, singleLine = true, isError = renamed.isBlank())
                            if (renamed.isBlank()) ReadingNote("Informe o nome do cenário.", warning = true)
                        }
                        if (error) ReadingNote("Não foi possível salvar o cenário.", warning = true)
                    },
                    confirmButton = {
                        SheetButton(destructive = deleting, enabled = !busy && (deleting || renamed.isNotBlank()), onClick = {
                            val newName = renamed.trim()
                            persist {
                                if (deleting) { store.delete(active.id); selected = null }
                                else store.save(active.copy(name = newName))
                                action = null
                            }
                        }) { Text(if (deleting) "Excluir" else "Salvar nome") }
                    },
                    dismissButton = { ContextAction(enabled = !busy, onClick = { action = null }) { Text("Cancelar") } },
                )
            }
            if (lowest?.simulatedCents != null) SectionCard {
                Text("Mês mais apertado", style = MaterialTheme.typography.titleMedium)
                Text(monthLabel(lowest.month), style = MaterialTheme.typography.labelMedium)
                AmountLine("Margem de referência", lowest.originalCents?.let(::formatMoney) ?: "Sem referência")
                AmountLine("Margem simulada", formatMoney(lowest.simulatedCents), strong = true,
                    ink = if (lowest.simulatedCents < 0L) colors.error else colors.onSurface)
            }
            if (months.isNotEmpty()) ScenarioBudgetPressure(months)
            if (editorOpen) {
                LaunchedEffect(active.id, editingIndex, purchaseIndex, advanceIndex, sourceIndex) {
                    withFrameNanos { }
                    editTarget.bringIntoView()
                }
            }
            val editing = editingIndex?.let(active.changes::getOrNull)
            val purchaseEditing = purchaseIndex
            val advanceEditing = advanceIndex
            val sourceEditing = sourceIndex
            if (editorOpen) Text(active.name,
                modifier = Modifier.bringIntoViewRequester(editTarget), style = MaterialTheme.typography.titleSmall)
            if (sourceEditing != null) {
                val old = active.changes.getOrNull(sourceEditing)
                val taken = active.changes.filterIndexed { index, _ ->
                    index != sourceEditing && hypothesisStatuses[index] == ScenarioChangeStatus.ACTIVE
                }
                    .flatMap { it.officialChange?.occurrences.orEmpty().map { occurrence -> occurrence.id } }.toSet()
                key(active.id, sourceEditing) {
                    ScenarioSourceEditor(active.reference, old, taken, busy, { sourceIndex = null }) { change ->
                        val changes = if (old == null) active.changes + change
                            else active.changes.mapIndexed { i, existing -> if (i == sourceEditing) change else existing }
                        persist { store.save(active.copy(changes = changes)); sourceIndex = null }
                    }
                }
            } else if (advanceEditing != null) {
                val old = active.changes.getOrNull(advanceEditing)
                val taken = active.changes.filterIndexed { index, change -> index != advanceEditing && change.enabled }
                    .mapNotNull { it.advance }
                key(active.id, advanceEditing) {
                    ScenarioAdvanceEditor(active.reference, old, taken, busy, { advanceIndex = null }) { change ->
                        val changes = if (old == null) active.changes + change
                            else active.changes.mapIndexed { i, existing -> if (i == advanceEditing) change else existing }
                        persist { store.save(active.copy(changes = changes)); advanceIndex = null }
                    }
                }
            } else if (purchaseEditing != null) {
                val old = active.changes.getOrNull(purchaseEditing)
                val baseline = remember(active, purchaseEditing) {
                    if (old == null) active else active.copy(
                        changes = active.changes.filterIndexed { index, _ -> index != purchaseEditing },
                    )
                }
                key(active.id, purchaseEditing) {
                    ScenarioPurchaseEditor(baseline, old, cards, busy, { purchaseIndex = null }) { change ->
                        val changes = if (old == null) active.changes + change
                            else active.changes.mapIndexed { i, existing -> if (i == purchaseEditing) change else existing }
                        persist { store.save(active.copy(changes = changes)); purchaseIndex = null }
                    }
                }
            }
            if (addingHypothesis) {
                var lastIndex by rememberSaveable(active.id) { mutableIntStateOf(-1) }
                var lastDescription by rememberSaveable(active.id) { mutableStateOf("") }
                var lastMonth by rememberSaveable(active.id) { mutableStateOf("") }
                var lastDelta by rememberSaveable(active.id) { mutableLongStateOf(0) }
                val monthsToChoose = months.map {
                    RegistrationChoice(it.month.toString(), monthLabel(it.month), ArcanumLineIcons.Calendar,
                        detail = it.simulatedCents?.let { available -> "Margem simulada: ${formatMoney(available)}" } ?: "Sem base")
                }
                fun draft(values: List<String>): ScenarioChange? {
                    val month = runCatching { YearMonth.parse(values[3]) }.getOrNull() ?: return null
                    val cents = values[2].toLongOrNull() ?: return null
                    return ScenarioChange(month, values[0].trim(), if (values[1] == "income") cents else -cents)
                }
                RegistrationWizard(
                    title = "Nova hipótese",
                    steps = listOf(
                        RegistrationStep("Nome", "Qual a hipótese?", placeholder = "Ex.: aluguel mais baixo"),
                        RegistrationStep("Tipo", "Que tipo é?", RegistrationInput.Choice,
                            options = listOf(
                                RegistrationChoice("purchase", "Compra", ArcanumLineIcons.Cart, detail = "Saída pontual"),
                                RegistrationChoice("unexpected", "Imprevisto", ArcanumLineIcons.Shield, detail = "Despesa não planejada"),
                                RegistrationChoice("income", "Receita", ArcanumLineIcons.Cash, detail = "Entrada pontual"))),
                        RegistrationStep("Valor", "Qual o valor?", RegistrationInput.Money),
                        RegistrationStep("Quando", "Quando acontece?", RegistrationInput.Choice, options = monthsToChoose),
                    ),
                    preview = { step, values ->
                        if (step == 0) {
                            FormLabel(active.name, ArcanumLineIcons.Chart)
                            ReadingNote("Esta hipótese vale para um mês. Para repetir, use a opção recorrente no cenário.")
                        }
                        if (step == 2) {
                            val incoming = values[1] == "income"
                            FormLabel(values[0], if (incoming) ArcanumLineIcons.Plus else ArcanumLineIcons.Minus)
                            ReadingNote(if (incoming) "Esta entrada aumenta a margem simulada." else "Esta saída reduz a margem simulada.")
                        }
                    },
                    reviewPanel = { values ->
                        val change = draft(values)
                        if (change == null) ReadingNote("Complete o valor e o mês para simular.", warning = true)
                        else {
                            val before = months.firstOrNull { it.month == change.month }?.simulatedCents
                            val after = remember(active, change) {
                                runCatching { active.copy(changes = active.changes + change).months()
                                    .firstOrNull { it.month == change.month }?.simulatedCents }.getOrNull()
                            }
                            MovementPanel(monthLabel(change.month), ArcanumLineIcons.Trend,
                                listOf("Margem atual" to (before?.let(::formatMoney) ?: "Sem base"),
                                    "Variação" to formatMoney(change.deltaCents)),
                                "Após a hipótese" to (after?.let(::formatMoney) ?: "Sem base"))
                        }
                    },
                    receiptPanel = {
                        MovementPanel(lastDescription, ArcanumLineIcons.Check,
                            listOf("Cenário" to active.name, "Competência" to monthLabel(YearMonth.parse(lastMonth))),
                            "Variação" to formatMoney(lastDelta))
                    },
                    busy = busy,
                    error = "Não foi possível salvar a hipótese.".takeIf { error },
                    close = { addingHypothesis = false },
                    save = { values, done ->
                        val change = checkNotNull(draft(values))
                        persist {
                            store.save(active.copy(changes = active.changes + change))
                            lastIndex = active.changes.size
                            lastDescription = change.description
                            lastMonth = change.month.toString()
                            lastDelta = change.deltaCents
                            done()
                        }
                    },
                    undo = { done ->
                        persist {
                            val saved = ScenarioChange(YearMonth.parse(lastMonth), lastDescription, lastDelta)
                            check(active.changes.getOrNull(lastIndex) == saved)
                            store.save(active.copy(changes = active.changes.filterIndexed { index, _ -> index != lastIndex }))
                            done()
                        }
                    },
                    tint = { RegistrationYellow },
                )
            }
            if (purchaseEditing == null && advanceEditing == null && sourceEditing == null && editingIndex != null) {
                val startInput = startMonth ?: months.firstOrNull()?.month?.toString().orEmpty()
                val start = parseScenarioMonth(startInput)
                val last = if (recurring && endMonth.isNotBlank()) parseScenarioMonth(endMonth) else null
                val invalidStart = start == null || (start !in active.reference.margins && start != editing?.month)
                val invalidEnd = recurring && endMonth.isNotBlank() &&
                    (last == null || start == null || last < start)
                val cents = parseMoney(amount)
                SectionCard {
                    Text(if (editing == null) "Nova hipótese" else "Editar hipótese",
                        style = MaterialTheme.typography.titleMedium)
                    editing?.let {
                        AmountLine("Valor salvo", formatMoney(it.deltaCents), monthLabel(it.month))
                        if (!it.enabled) ReadingNote("A hipótese continuará desativada após salvar. Ative na lista para aplicar o efeito.")
                    }
                    FormLabel("Frequência", ArcanumLineIcons.Repeat)
                    AlfaSegments(listOf("Pontual", "Mensal"), if (recurring) 1 else 0, enabled = !busy) { recurring = it == 1 }
                    OutlinedTextField(description, { description = it }, Modifier.fillMaxWidth(),
                        label = { Text("Descrição (opcional)") }, singleLine = true, enabled = !busy)
                    OutlinedTextField(amount, { amount = it }, Modifier.fillMaxWidth(),
                        label = { Text("Valor") }, prefix = { Text("R$") }, singleLine = true, enabled = !busy,
                        isError = amount.isNotBlank() && cents == null,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal))
                    if (amount.isNotBlank() && cents == null) ReadingNote("Informe um valor positivo em reais.", warning = true)
                    AlfaSegments(listOf("Reduz a margem", "Aumenta a margem"), if (expense) 0 else 1, enabled = !busy) {
                        expense = it == 0
                    }
                    FormLabel("Período", ArcanumLineIcons.Calendar)
                    OutlinedTextField(startInput, { startMonth = it }, Modifier.fillMaxWidth(),
                        label = { Text("Início (AAAA-MM)") }, singleLine = true, enabled = !busy,
                        isError = invalidStart,
                        supportingText = if (invalidStart) {
                            { Text("Informe um mês presente na referência.") }
                        } else null)
                    if (recurring) {
                        OutlinedTextField(endMonth, { endMonth = it }, Modifier.fillMaxWidth(),
                            label = { Text("Último mês (AAAA-MM)") }, singleLine = true, enabled = !busy,
                            isError = invalidEnd,
                            supportingText = { Text(if (invalidEnd) "Informe um mês a partir do início."
                                else "Deixe vazio para repetir sem data final.") })
                    }
                    if (cents != null && start != null && !invalidStart && !invalidEnd) {
                        AmountLine(if (recurring) "Variação por mês" else "Variação pontual",
                            formatMoney(if (expense) -cents else cents),
                            if (!recurring) monthLabel(start) else monthLabel(start) + " até " +
                                (last?.let { monthLabel(it) } ?: "o fim da projeção"), strong = true)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SheetButton(enabled = !busy && cents != null && !invalidStart && !invalidEnd, onClick = {
                            val value = checkNotNull(cents)
                            val first = checkNotNull(start)
                            val change = ScenarioChange(
                                first, description.trim().ifBlank { if (expense) "Despesa" else "Entrada" },
                                if (expense) -value else value,
                                if (recurring) last else first,
                                editing?.enabled ?: true,
                            )
                            val index = editingIndex
                            val changes = if (editing == null) active.changes + change
                                else active.changes.mapIndexed { i, item -> if (i == index) change else item }
                            persist { store.save(active.copy(changes = changes)); resetHypothesis() }
                        }) { Text(if (editing == null) "Adicionar hipótese" else "Salvar hipótese") }
                        ContextAction(enabled = !busy, onClick = { resetHypothesis() }) { Text("Cancelar") }
                    }
                }
            }
            val otherScenarios = scenarios.filter { it.id != active.id }
            if (otherScenarios.isNotEmpty()) SectionCard {
                Text("Corredor de hipóteses", style = MaterialTheme.typography.titleMedium)
                val visibleIds = comparisonIds.filter { id -> otherScenarios.any { it.id == id } }
                otherScenarios.forEach { other ->
                    val selected = other.id in visibleIds
                    FilterChip(
                        selected = selected,
                        onClick = {
                            comparisonIds = ArrayList(if (selected) visibleIds - other.id else visibleIds + other.id)
                        },
                        label = { Text(other.name) },
                        enabled = selected || visibleIds.size < 2,
                    )
                }
                val selectedScenarios = otherScenarios.filter { it.id in comparisonIds }
                val eligible = selectedScenarios.filter { active.reference.matches(it.reference) }
                if (eligible.size < selectedScenarios.size) {
                    ReadingNote("Atualize os cenários com referências diferentes para comparar sobre a mesma base.")
                }
                val first = eligible.firstOrNull()
                if (first != null) {
                    val comparison = remember(active, first) { active.compareWith(first).orEmpty() }
                    val third = eligible.getOrNull(1)
                    val thirdMonths = remember(third, active.displayHorizon) { third?.months().orEmpty().take(active.displayHorizon) }
                    val scenariosInCorridor = listOf(active, first) + listOfNotNull(third)
                    CoverageStrip(active.reference.coverageFor(active.displayHorizon))
                    ScenarioImpactChart(active, comparison.take(active.displayHorizon).map {
                        ScenarioMonth(it.month, it.firstCents, it.secondCents)
                    }, comparedWith = first, thirdScenario = third, thirdMonths = thirdMonths)
                    scenariosInCorridor.forEach { represented ->
                        val pressure = remember(represented, active.displayHorizon) { represented.months().take(active.displayHorizon).scenarioPressure() }
                        OverviewLine(represented.name, "Meses em déficit", pressure.deficitMonths.toString())
                    }
                }
            }
            val pendingRemoval = removalIndex?.let(active.changes::getOrNull)
            if (pendingRemoval != null) ArcanumSheet(
                onDismissRequest = { if (!busy) removalIndex = null },
                title = { Text("Remover hipótese?") },
                text = {
                    MovementPanel(pendingRemoval.description, ArcanumLineIcons.List,
                        listOf("Cenário" to active.name, "Início" to monthLabel(pendingRemoval.month)),
                        "Valor" to formatMoney(pendingRemoval.presentedAmount()))
                    ReadingNote("A remoção afeta somente este cenário.", warning = true)
                    if (error) ReadingNote("Não foi possível salvar o cenário.", warning = true)
                },
                confirmButton = {
                    SheetButton(destructive = true, enabled = !busy, onClick = {
                        val index = removalIndex
                        persist {
                            store.save(active.copy(changes = active.changes.filterIndexed { i, _ -> i != index }))
                            removalIndex = null
                        }
                    }) { Text("Remover hipótese") }
                },
                dismissButton = { ContextAction(enabled = !busy, onClick = { removalIndex = null }) { Text("Cancelar") } },
            )
        }
        if (error) Text("Não foi possível salvar o cenário.")
    }
}

private fun parseScenarioMonth(value: String): YearMonth? {
    if (!Regex("[0-9]{4}-[0-9]{2}").matches(value)) return null
    return runCatching { YearMonth.parse(value) }.getOrNull()
}

private fun ScenarioChange.presentedAmount(): Long = purchase?.quote()?.totalCents ?: advance?.cents
    ?: officialChange?.impactCents ?: deltaCents

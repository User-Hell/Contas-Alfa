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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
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
    FinanceScreen(title = null) {
        val back: (() -> Unit)? = if (active == null) LocalPageBack.current else {
            { if (!busy) { resetHypothesis(); selected = null } }
        }
        ReferenceHeader(back, null) {
            Text(if (active == null) "Meus cenários" else "Simulador financeiro", style = MaterialTheme.typography.titleMedium)
        }
        if (active == null) {
            currentReference?.let { reference ->
                val series = reference.margins.toSortedMap().entries.take(12)
                if (series.isNotEmpty() && series.all { it.value != null }) FinanceCard {
                    Text("Simulador financeiro", style = MaterialTheme.typography.titleMedium)
                    Text("Margem livre antes da simulação", style = MaterialTheme.typography.labelMedium)
                    ReferenceBalanceTrace(series.map { checkNotNull(it.value) }, "Margem livre prevista por mês")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(monthLabel(series.first().key), style = MaterialTheme.typography.labelSmall)
                        Text(monthLabel(series.last().key), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            if (scenarios.isEmpty()) {
                ArcanumEmptyState(br.com.contasalfa.app.ArcanumLineIcons.Chart, "Nenhum cenário",
                    "Simule uma compra ou imprevisto sem mexer nos seus registros.",
                    primaryLabel = "Novo cenário", onPrimary = if (!busy && currentReference != null) ({ creating = true }) else null)
            } else
            SectionCard {
                Text("Cenários salvos neste aparelho", style = MaterialTheme.typography.titleMedium)

                if (currentReference == null) Text("A referência financeira está indisponível no momento.")
                Button(enabled = !busy && currentReference != null, onClick = { creating = true }) {
                    Text("Criar cenário")
                }
            }
            if (creating && currentReference != null) {
                RegistrationWizard(
                    title = "Novo cenário",
                    steps = listOf(
                        RegistrationStep("Nome", "Como se chama o cenário?"),
                        RegistrationStep("Horizonte", "Quanto tempo quer simular?", RegistrationInput.Choice,
                            options = listOf(6, 12, 24).map { RegistrationChoice(it.toString(), "$it meses") }),
                    ),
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
                    Text(scenario.name, style = MaterialTheme.typography.titleMedium)
                    val pressure = remember(scenario) { scenario.months().take(scenario.displayHorizon).scenarioPressure() }
                    Text("${scenario.changes.size} hipóteses · ${pressure.deficitMonths} meses em déficit",
                        style = MaterialTheme.typography.labelMedium)
                    Text("Base de ${LocalDate.ofEpochDay(scenario.reference.capturedEpochDay).format(transactionDateFormat)}",
                        style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ContextAction(onClick = { resetHypothesis(); selected = scenario.id }) { Text("Abrir") }
                        ContextAction(enabled = !busy, onClick = {
                            val copy = scenario.copy(id = UUID.randomUUID().toString(), name = "${scenario.name} (cópia)")
                            persist { store.save(copy); resetHypothesis(); selected = copy.id }
                        }) { Text("Duplicar") }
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
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text("Ambiente isolado · Sem escrita real", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium,
                        color = colors.tertiary)
                    androidx.compose.material3.FilledTonalButton(enabled = !busy, onClick = {
                        resetHypothesis()
                        selected = null
                    }) { Text("Cenários (${scenarios.size})") }
                }
                Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = colors.background) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("Original (${months.size}m)", style = MaterialTheme.typography.labelSmall)
                            Text(totals?.originalCents?.let(::formatMoney) ?: "Sem base", style = MaterialTheme.typography.titleSmall)
                        }
                        Column(Modifier.weight(1f), horizontalAlignment = androidx.compose.ui.Alignment.End) {
                            Text("Simulado (${months.size}m)", style = MaterialTheme.typography.labelSmall)
                            Text(totals?.simulatedCents?.let(::formatMoney) ?: "Sem base", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
                OverviewLine("Impacto líquido", active.name, totals?.impactCents()?.let(::formatMoney) ?: "Sem base")
            }
            SectionCard {
                Text("Trajetória Original × Simulada", style = MaterialTheme.typography.titleMedium)
                ScenarioImpactChart(active, months)
            }
            SectionCard {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text("Hipóteses do cenário", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    androidx.compose.material3.FilledTonalButton(enabled = !busy && !editorOpen, onClick = { addingHypothesis = true }) {
                        Text("+ Nova hipótese")
                    }
                }
                if (active.changes.isEmpty()) Text("Sem hipóteses neste cenário.")
                active.changes.forEachIndexed { index, item ->
                        val collides = item.advance?.let { move ->
                            active.changes.withIndex().any { (otherIndex, other) ->
                                otherIndex != index && other.enabled && other.advance?.let(move::conflictsWith) == true
                            }
                        } ?: active.changes.withIndex().any { (otherIndex, other) ->
                            otherIndex != index && other.enabled && other.officialChange != null &&
                                item.officialChange?.conflictsWith(other.officialChange) == true
                        }
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(item.description, style = MaterialTheme.typography.titleSmall)
                            Text(hypothesisStatuses[index].label, style = MaterialTheme.typography.bodySmall)
                        }
                        androidx.compose.material3.Checkbox(checked = item.enabled, enabled = !busy && !editorOpen && (item.enabled || !collides),
                            onCheckedChange = { enabled ->
                                val changes = active.changes.mapIndexed { i, change ->
                                    if (i == index) change.copy(enabled = enabled) else change
                                }
                                persist { store.save(active.copy(changes = changes)) }
                            })
                    }
                }
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = lerp(colors.surfaceContainer, colors.primary, .09f),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(active.name, style = MaterialTheme.typography.headlineSmall)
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ContextAction(enabled = !busy, onClick = { resetHypothesis(); selected = null }) { Text("Meus cenários") }
                ContextAction(enabled = !busy && currentReference != null, onClick = {
                    currentReference?.let { fresh -> persist { store.reviseReference(active.id, fresh) } }
                }) { Text("Atualizar referência") }
            }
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
            Row {
                ContextAction(enabled = !busy, onClick = { renamed = active.name; action = "rename" }) { Text("Renomear cenário") }
                ContextAction(enabled = !busy, onClick = { action = "delete" }) { Text("Excluir cenário") }
            }
            if (action != null) {
                val deleting = action == "delete"
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { if (!busy) action = null },
                    title = { Text(if (deleting) "Excluir cenário?" else "Renomear cenário") },
                    text = {
                        if (deleting) Text(active.name)
                        else OutlinedTextField(renamed, { renamed = it }, label = { Text("Nome do cenário") }, singleLine = true)
                    },
                    confirmButton = {
                        ContextAction(enabled = !busy && (deleting || renamed.isNotBlank()), onClick = {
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
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("Margem de referência", style = MaterialTheme.typography.labelSmall)
                        Text(lowest.originalCents?.let(::formatMoney) ?: "Sem referência",
                            style = MaterialTheme.typography.titleSmall)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Margem simulada", style = MaterialTheme.typography.labelSmall)
                        Text(lowest.simulatedCents?.let(::formatMoney).orEmpty(),
                            style = MaterialTheme.typography.titleSmall)
                    }
                }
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
            if (editorOpen) Text("Editar hipótese do cenário",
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
            } else if (editing == null && months.isNotEmpty()) {
                androidx.compose.material3.FilledTonalButton(enabled = !busy, onClick = { purchaseIndex = -1 }) { Text("Simular aquisição") }
                if (active.reference.officialSources.isNotEmpty()) {
                    ContextAction(enabled = !busy, onClick = { sourceIndex = -1 }) { Text("Ajustar fonte oficial") }
                }
                if (active.reference.cardBills.isNotEmpty()) {
                    androidx.compose.material3.FilledTonalButton(enabled = !busy, onClick = { advanceIndex = -1 }) { Text("Simular antecipação de fatura") }
                }
            }
            if (editingIndex == null && purchaseEditing == null && advanceEditing == null && sourceEditing == null && months.isNotEmpty()) {
                ContextAction(enabled = !busy, onClick = { addingHypothesis = true }) { Text("Nova hipótese") }
                ContextAction(enabled = !busy, onClick = { editingIndex = -1 }) { Text("Hipótese recorrente ou avançada") }
            }
            if (addingHypothesis) {
                var lastIndex by rememberSaveable(active.id) { mutableIntStateOf(-1) }
                var lastDescription by rememberSaveable(active.id) { mutableStateOf("") }
                var lastMonth by rememberSaveable(active.id) { mutableStateOf("") }
                var lastDelta by rememberSaveable(active.id) { mutableLongStateOf(0) }
                val monthsToChoose = months.map { RegistrationChoice(it.month.toString(), monthLabel(it.month)) }
                RegistrationWizard(
                    title = "Nova hipótese",
                    steps = listOf(
                        RegistrationStep("Nome", "Qual a hipótese?"),
                        RegistrationStep("Tipo", "Que tipo é?", RegistrationInput.Choice,
                            options = listOf(RegistrationChoice("purchase", "Compra"), RegistrationChoice("unexpected", "Imprevisto"),
                                RegistrationChoice("income", "Receita"))),
                        RegistrationStep("Valor", "Qual o valor?", RegistrationInput.Money),
                        RegistrationStep("Quando", "Quando acontece?", RegistrationInput.Choice, options = monthsToChoose),
                    ),
                    busy = busy,
                    error = "Não foi possível salvar a hipótese.".takeIf { error },
                    close = { addingHypothesis = false },
                    save = { values, done ->
                        val change = ScenarioChange(YearMonth.parse(values[3]), values[0].trim(),
                            values[2].toLong() * if (values[1] == "income") 1 else -1)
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(!recurring, { recurring = false }, { Text("Pontual") }, enabled = !busy)
                        FilterChip(recurring, { recurring = true }, { Text("Mensal") }, enabled = !busy)
                    }
                    OutlinedTextField(description, { description = it }, Modifier.fillMaxWidth(),
                        label = { Text("Descrição (opcional)") }, singleLine = true, enabled = !busy)
                    OutlinedTextField(amount, { amount = it }, Modifier.fillMaxWidth(),
                        label = { Text("Valor") }, singleLine = true, enabled = !busy)
                    ContextAction(enabled = !busy, onClick = { expense = !expense }) {
                        Text(if (expense) "Reduz a margem" else "Aumenta a margem")
                    }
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ContextAction(enabled = !busy && cents != null && !invalidStart && !invalidEnd, onClick = {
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
                    Text("Atualize os cenários com referências diferentes para comparar sobre a mesma base.")
                }
                val first = eligible.firstOrNull()
                if (first != null) {
                    val comparison = remember(active, first) { active.compareWith(first).orEmpty() }
                    val third = eligible.getOrNull(1)
                    val thirdMonths = remember(third) { third?.months().orEmpty().take(active.displayHorizon) }
                    val scenariosInCorridor = listOf(active, first) + listOfNotNull(third)
                    Text("Margens de cada cenário no mesmo horizonte.")
                    ScenarioImpactChart(active, comparison.take(active.displayHorizon).map {
                        ScenarioMonth(it.month, it.firstCents, it.secondCents)
                    }, comparedWith = first, thirdScenario = third, thirdMonths = thirdMonths)
                    scenariosInCorridor.forEach { represented ->
                        val pressure = remember(represented) { represented.months().take(active.displayHorizon).scenarioPressure() }
                        OverviewLine(represented.name, "Meses em déficit", pressure.deficitMonths.toString())
                    }
                }
            }
            if (active.changes.isNotEmpty()) Text("Gerenciar hipóteses", style = MaterialTheme.typography.titleMedium)
            val pendingRemoval = removalIndex?.let(active.changes::getOrNull)
            if (pendingRemoval != null) AlertDialog(
                onDismissRequest = { removalIndex = null },
                title = { Text("Remover hipótese?") },
                text = { Text(pendingRemoval.description) },
                confirmButton = {
                    Button(enabled = !busy, onClick = {
                        val index = removalIndex
                        persist {
                            store.save(active.copy(changes = active.changes.filterIndexed { i, _ -> i != index }))
                            removalIndex = null
                        }
                    }) { Text("Remover hipótese") }
                },
                dismissButton = { ContextAction(onClick = { removalIndex = null }) { Text("Cancelar") } },
            )
            active.changes.forEachIndexed { index, item ->
                SectionCard {
                    val period = when (item.lastMonth) {
                        item.month -> monthLabel(item.month)
                        null -> "Desde ${monthLabel(item.month)}"
                        else -> "${monthLabel(item.month)} a ${monthLabel(item.lastMonth)}"
                    }
                    Column {
                        Text(item.description, style = MaterialTheme.typography.titleSmall)
                        val amountCents = item.purchase?.quote()?.totalCents ?: item.advance?.cents
                            ?: item.officialChange?.impactCents ?: item.deltaCents
                        Text("${formatMoney(amountCents)} · $period")
                        Text(hypothesisStatuses[index].label)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(enabled = !busy && !editorOpen, onClick = {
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
        }
        if (error) Text("Não foi possível salvar o cenário.")
    }
}

private fun parseScenarioMonth(value: String): YearMonth? {
    if (!Regex("[0-9]{4}-[0-9]{2}").matches(value)) return null
    return runCatching { YearMonth.parse(value) }.getOrNull()
}

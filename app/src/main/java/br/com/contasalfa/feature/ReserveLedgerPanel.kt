package br.com.contasalfa.feature

import br.com.contasalfa.app.readableRoleColor
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.ContentScale
import br.com.contasalfa.data.encodeProductPhoto
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.foundation.selection.toggleable
import br.com.contasalfa.finance.parseSettlementMoney
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.lerp
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.Modifier
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.contasalfa.app.ColorRole
import br.com.contasalfa.app.roleColor
import br.com.contasalfa.data.EMERGENCY_RESERVE_ID
import br.com.contasalfa.data.ReserveAccount
import br.com.contasalfa.data.ReserveAccountBalance
import br.com.contasalfa.data.ReserveLedgerRepository
import br.com.contasalfa.data.freeReserveCash
import br.com.contasalfa.data.effectiveEssentialCost
import br.com.contasalfa.finance.*
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun ReserveLedgerPanel(repository: ReserveLedgerRepository, budget: MonthlyBudget, month: YearMonth, financialMonthStart: Int, emergencyOnly: Boolean = false,
    essentialSources: List<br.com.contasalfa.finance.EssentialFixedSource> = emptyList(),
    detailId: String? = null, onGoalDetails: (String) -> Unit = {}) {
    val currentMonth = month == financialCompetence(br.com.contasalfa.DemoEnvironment.today(), financialMonthStart)
    val accounts by repository.state.collectAsStateWithLifecycle(emptyList())
    var editingEssentials by rememberSaveable { mutableStateOf(false) }
    var simulatedMonthly by rememberSaveable(detailId) { mutableStateOf<Long?>(null) }
    var focusedEditor by rememberSaveable { mutableStateOf<String?>(null) }
    var editorId by rememberSaveable { mutableStateOf<String?>(null) }
    var movementId by rememberSaveable { mutableStateOf<String?>(null) }
    var initialMovementDirection by rememberSaveable { mutableIntStateOf(0) }
    var archiveGoalId by rememberSaveable { mutableStateOf<String?>(null) }
    var goalMovementPicker by rememberSaveable { mutableStateOf(false) }
    var goalSort by rememberSaveable { mutableIntStateOf(0) }
    var goalOrdering by rememberSaveable { mutableStateOf(false) }
    var distribute by rememberSaveable { mutableStateOf(false) }
    var goalFilter by rememberSaveable { mutableIntStateOf(1) }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun write(close: () -> Unit, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                action()
                close()
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: IllegalArgumentException) {
                error = failure.message ?: "Confira os valores informados."
            } catch (_: Exception) {
                error = "Não foi possível salvar a operação."
            } finally {
                busy = false
            }
        }
    }

    val period = FinancialMonth(month, financialMonthStart)
    val history by repository.history.collectAsStateWithLifecycle(emptyList())
    val reserve = accounts.firstOrNull { it.account.id == EMERGENCY_RESERVE_ID }
    if (editingEssentials && reserve != null) {
        // The parent ledger already scrolls. A dialog gives the editor its own bounded viewport.
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { if (!busy) editingEssentials = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = true),
        ) {
            EssentialCostsEditor(reserve.account, essentialSources, period, reserve.savedCents, busy, error, { editingEssentials = false }) { costs ->
                write({ editingEssentials = false }) { repository.saveEssentialCosts(costs) }
            }
        }
        return
    }
    val goals = accounts.filter { it.account.id != EMERGENCY_RESERVE_ID }
    archiveGoalId?.let { id ->
        goals.firstOrNull { it.account.id == id }?.let { goal ->
            ArcanumSheet(
                onDismissRequest = { if (!busy) archiveGoalId = null },
                title = { Text("Arquivar meta?") },
                text = {
                    MovementPanel(goal.account.name, br.com.contasalfa.app.ArcanumLineIcons.Target,
                        listOf("Objetivo" to formatMoney(goal.account.targetCents),
                            "Aporte planejado" to formatMoney(goal.account.monthlyCents)),
                        "Ainda guardado" to formatMoney(goal.savedCents))
                    if (goal.savedCents != 0L) ReadingNote("Zere o saldo da meta antes de arquivar.", warning = true)
                    ReadingNote("A meta continuará no histórico de metas.")
                    error?.let { ReadingNote(it, warning = true) }
                },
                confirmButton = {
                    SheetButton(destructive = true, enabled = !busy && goal.savedCents == 0L, onClick = {
                        write({ archiveGoalId = null }) {
                            repository.changeGoalStatus(id, GoalStatus.valueOf(goal.account.status), GoalStatus.ARCHIVED)
                        }
                    }) { Text("Arquivar") }
                },
                dismissButton = { ContextAction(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = { archiveGoalId = null; error = null }) { Text("Cancelar") } },
            )
        }
    }
    val visibleGoals = goals.filter {
        when (goalFilter) {
            0 -> it.account.status == GoalStatus.ACTIVE.name
            2 -> it.account.status == GoalStatus.COMPLETED.name
            3 -> it.account.status == GoalStatus.PAUSED.name
            else -> true
        }
    }

    val orderedGoals = when (goalSort) {
        1 -> visibleGoals.sortedByDescending { limitUsageRatio(it.savedCents, it.account.targetCents) }
        2 -> visibleGoals.sortedByDescending { GoalPriority.valueOf(it.account.priority).ordinal }
        else -> visibleGoals
    }
    val goalMoves = remember(history) { history.filter { it.accountId != EMERGENCY_RESERVE_ID } }
    val activeGoals = goals.filter { it.account.status == GoalStatus.ACTIVE.name }.sortedByDescending { it.account.targetCents }
    val movableGoals = goals.filter { it.account.status != GoalStatus.ARCHIVED.name }
    fun openMovement(id: String?, direction: Int) {
        error = null
        initialMovementDirection = direction
        if (id == null) goalMovementPicker = true else movementId = id
    }

    @Composable
    fun AccountProgress(balance: ReserveAccountBalance) {
        val account = balance.account
        if (account.id == EMERGENCY_RESERVE_ID) {
            val essentialCost = account.effectiveEssentialCost(period)
            val coverage = reserveCoverageMonths(balance.savedCents, essentialCost)
            val targetCoverage = reserveCoverageMonths(account.targetCents, essentialCost)
            val months = reserveDesiredMonths(account.targetCents, essentialCost)
            val covered = reserveCoveredWholeMonths(balance.savedCents, essentialCost)
            if (coverage == null || targetCoverage == null || months == null || covered == null) {
                ReadingNote("Informe o custo essencial mensal para calcular a autonomia.")
            } else {
                HorizontalDivider()
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Autonomia estimada", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                    Text(coverage.setScale(1, java.math.RoundingMode.HALF_UP).toPlainString().replace('.', ','),
                        Modifier.testTag("reserve-autonomy"), style = MaterialTheme.typography.titleSmall)
                    Text(" de ", style = MaterialTheme.typography.bodySmall)
                    Text(targetCoverage.stripTrailingZeros().toPlainString().replace('.', ',') + " meses",
                        Modifier.testTag("reserve-target-coverage"), style = MaterialTheme.typography.titleSmall)
                }
                val description = "$covered meses completos cobertos, objetivo de $months meses"
                val meter = Modifier.fillMaxWidth().semantics { contentDescription = description }
                if (months > 12) androidx.compose.material3.LinearProgressIndicator(
                    progress = { limitUsageRatio(balance.savedCents, account.targetCents).coerceIn(0f, 1f) },
                    modifier = meter.height(8.dp))
                else Row(meter, horizontalArrangement = Arrangement.SpaceAround) {
                    repeat(months.toInt()) { index ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { ProtectionShield((coverage.toFloat() - index).coerceIn(0f, 1f), Modifier.size(24.dp, 28.dp)) }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val canMove = currentMonth && account.status != GoalStatus.ARCHIVED.name
            listOf("Aportar", "Retirar").forEachIndexed { direction, label ->
                val ink = androidx.compose.ui.graphics.Color(if (direction == 0) 0xFF77E7BC else 0xFFF6ABB3)
                OutlinedButton(modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 8.dp), shape = RoundedCornerShape(14.dp),
                    enabled = canMove && !busy && (direction == 0 || balance.savedCents > 0L),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ink.copy(alpha = .35f)),
                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                        containerColor = ink.copy(alpha = .12f), contentColor = ink),
                    onClick = { openMovement(account.id, direction) }) {
                    if (!compactTextSpace()) Text(if (direction == 0) "↑  " else "↓  ")
                    Text(label)
                }
            }
        }
    }

    if (detailId == null && !emergencyOnly && goals.isNotEmpty()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Objetivos", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text("${activeGoals.size} ativas · Livre ${formatMoney(freeReserveCash(budget))}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { showHistory = true }) {
                Icon(br.com.contasalfa.app.ArcanumLineIcons.List, "Histórico de movimentos")
            }
            androidx.compose.material3.FilledIconButton(onClick = { error = null; editorId = UUID.randomUUID().toString() }) {
                Icon(br.com.contasalfa.app.ArcanumLineIcons.Plus, "Nova meta")
            }
        }
    }
    var selectedGoalId by rememberSaveable { mutableStateOf<String?>(null) }
    if (detailId == null && !emergencyOnly && goals.isNotEmpty()) SectionCard(Modifier.padding(top = 6.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val selectedGoal = activeGoals.firstOrNull { it.account.id == selectedGoalId }
            val totals = selectedGoal?.let(::listOf) ?: goals.filter { it.account.status != GoalStatus.ARCHIVED.name }
            val summary = goalOverview(totals.map { it.savedCents to it.account.targetCents })
            val included = totals.mapTo(mutableSetOf()) { it.account.id }
            val net = remember(included, goalMoves, period) {
                reserveMonthlyTotals(goalMoves.filter { it.accountId in included && LocalDate.ofEpochDay(it.epochDay) in period }
                    .map { it.cents }).net
            }
            val income = br.com.contasalfa.app.incomeAccent()
            val palette = MaterialTheme.colorScheme
            Column(Modifier.fillMaxWidth().background(palette.primaryContainer.copy(alpha = .35f),
                RoundedCornerShape(20.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(selectedGoal?.account?.name ?: "Total reservado", style = MaterialTheme.typography.titleSmall)
                Text(formatMoney(summary.saved), style = MaterialTheme.typography.titleLarge)
                LinearProgressIndicator(progress = { limitUsageRatio(summary.saved, summary.target).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(7.dp), color = income, trackColor = palette.surface)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("de ${formatMoney(summary.target)}", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                        color = palette.onSurfaceVariant)
                    Text("${summary.percent}%", color = palette.onSurface, style = MaterialTheme.typography.labelLarge)
                }
                if (selectedGoal != null) ContextAction(onClick = { selectedGoalId = null },
                    modifier = Modifier.fillMaxWidth()) { Text("Ver geral") }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Restante" to summary.remaining, "Líquido no mês" to net).forEachIndexed { index, pair ->
                    androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(pair.first, modifier = Modifier.padding(end = 8.dp), color = palette.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium)
                        Text(formatMoney(pair.second), style = MaterialTheme.typography.titleSmall,
                            color = if (index == 1 && pair.second > 0) income else palette.onSurface)
                    }
                }
            }
            HorizontalDivider()
            if (activeGoals.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                activeGoals.forEachIndexed { goalIndex, goal ->
                    val progress = limitUsageRatio(goal.savedCents, goal.account.targetCents).coerceIn(0f, 1f)
                    val colors = MaterialTheme.colorScheme
                    val fill = roleColor(ColorRole.GOAL, listOf(androidx.compose.ui.graphics.Color(0xFFAABEFF),
                        androidx.compose.ui.graphics.Color(0xFF79C9AD), androidx.compose.ui.graphics.Color(0xFFE7B0D5))[goalIndex % 3])
                    val shape = RoundedCornerShape(16.dp)
                    Column(Modifier.width(148.dp).clip(shape).background(colors.surfaceContainerHigh)
                        .then(if (goal == selectedGoal) Modifier.border(2.dp, colors.primary, shape) else Modifier)
                        .selectable(selected = goal == selectedGoal, role = Role.RadioButton, onClick = {
                            selectedGoalId = goal.account.id.takeUnless { it == selectedGoalId }
                        }).padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ReferenceItemGlyph(goal.account.name, Modifier.size(24.dp), readableRoleColor(fill, colors.surfaceContainerHigh))
                            Text("${kotlin.math.round(progress * 100).toInt()}%", Modifier.weight(1f),
                                color = colors.onSurface, style = MaterialTheme.typography.titleSmall)
                        }
                        LinearProgressIndicator(progress = { progress }, color = readableRoleColor(fill, colors.surfaceContainerHigh),
                            trackColor = colors.outlineVariant, modifier = Modifier.fillMaxWidth().height(6.dp))
                        Text(goal.account.name, minLines = 2, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { openMovement(selectedGoal?.account?.id, 0) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(14.dp), colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = income, containerColor = income.copy(alpha = .10f)),
                    enabled = currentMonth && movableGoals.isNotEmpty()) { if (!compactTextSpace()) Text("+  ")
                        Text("Aportar") }
                OutlinedButton(onClick = { openMovement(selectedGoal?.account?.id, 1) }, modifier = Modifier.testTag("goal-withdraw").weight(1f).heightIn(min = 48.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(14.dp), colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = androidx.compose.ui.graphics.Color(0xFFE7B0D5), containerColor = androidx.compose.ui.graphics.Color(0xFF30272F)),
                    enabled = currentMonth && (selectedGoal?.let { it.savedCents > 0L } ?: movableGoals.any { it.savedCents > 0L })) { if (!compactTextSpace()) Text("−  ")
                        Text("Retirar") }
            }
            ArcanumActionRow("Distribuir dinheiro", { error = null; distribute = true },
                enabled = currentMonth && activeGoals.isNotEmpty())
        }
    }
    if (goalMovementPicker) {
        val options = movableGoals.filter { initialMovementDirection == 0 || it.savedCents > 0L }
        ArcanumSheet(onDismissRequest = { goalMovementPicker = false }, title = { Text("Escolher meta") }, text = {
            val withdrawing = initialMovementDirection == 1
            val colors = MaterialTheme.colorScheme
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FormLabel(if (withdrawing) "Retirar de" else "Aportar em", br.com.contasalfa.app.ArcanumLineIcons.Target)
                options.forEach { goal ->
                    val account = goal.account
                    androidx.compose.material3.Surface(onClick = {
                        goalMovementPicker = false
                        movementId = account.id
                    }, modifier = Modifier.fillMaxWidth().testTag("goal-picker-${account.id}"),
                        color = colors.surfaceContainerHigh, shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                ReferenceItemGlyph(account.name, Modifier.size(24.dp), colors.primary)
                                Text(account.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                            }
                            LinearProgressIndicator(progress = { limitUsageRatio(goal.savedCents, account.targetCents).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(5.dp))
                            Text(if (withdrawing) "Disponível para retirar" else "Guardado",
                                color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                            Text(formatMoney(goal.savedCents), style = MaterialTheme.typography.titleMedium)
                            if (!withdrawing) Text("Objetivo · ${formatMoney(account.targetCents)}",
                                color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        })
    }
    if (detailId == null && !emergencyOnly && goals.isNotEmpty()) {
        val tabs = listOf("Todas" to 1, "Ativas" to 0, "Pausadas" to 3, "Concluídas" to 2)
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(18.dp)).padding(4.dp)) {
            tabs.forEach { (label, key) ->
                val count = when (key) {
                    0 -> activeGoals.size
                    2 -> goals.count { it.account.status == GoalStatus.COMPLETED.name }
                    3 -> goals.count { it.account.status == GoalStatus.PAUSED.name }
                    else -> goals.size
                }
                Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                    .background(if (goalFilter == key) MaterialTheme.colorScheme.surfaceVariant else androidx.compose.ui.graphics.Color.Transparent)
                    .selectable(goalFilter == key, role = Role.Tab, onClick = { goalFilter = key }).padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label, style = MaterialTheme.typography.labelSmall)
                    Text(count.toString(), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text(if (goalFilter == 2) "Metas concluídas" else "Seus objetivos", style = MaterialTheme.typography.titleMedium)
            Box {
                androidx.compose.material3.FilledTonalButton(onClick = { goalOrdering = true }) { Text("Organizar") }
                DropdownMenu(expanded = goalOrdering, onDismissRequest = { goalOrdering = false }) {
                    listOf("Nome", "Progresso", "Prioridade").forEachIndexed { index, label ->
                        DropdownMenuItem(text = { Text(label) }, onClick = {
                            goalOrdering = false
                            goalSort = index
                        })
                    }
                }
            }
        }
        if (visibleGoals.isEmpty()) FinanceCard { Text("Nenhuma meta neste recorte.") }

    }
    if (detailId == null && !emergencyOnly && goals.isNotEmpty()) {
        orderedGoals.forEach { balance ->
            key(balance.account.id) {
                val account = balance.account
                if (goalFilter == 2) {
                    Surface(onClick = { onGoalDetails(account.id) }, modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(account.name, style = MaterialTheme.typography.titleSmall)
                                Text("Alvo de ${formatMoney(account.targetCents)}", style = MaterialTheme.typography.bodySmall)
                            }
                            Text(formatMoney(balance.savedCents), style = MaterialTheme.typography.titleSmall)
                            Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else GoalOverviewCard(
                    balance, goalMoves, month, financialMonthStart,
                    canMove = currentMonth && account.status != GoalStatus.ARCHIVED.name && !busy,
                    onDetails = { onGoalDetails(account.id) },
                    onEdit = { error = null; editorId = account.id },
                    onDeposit = { openMovement(account.id, 0) },
                    onWithdraw = { openMovement(account.id, 1) },
                )
            }
        }
        SectionCard {
            Text("Atividade recente", style = MaterialTheme.typography.titleMedium)
            if (goalMoves.isEmpty()) ArcanumEmptyMessage("Nenhum movimento registrado.")
            goalMoves.take(3).forEach { movement ->
                val goal = goals.firstOrNull { it.account.id == movement.accountId }
                OverviewLine(goal?.account?.name.orEmpty(), LocalDate.ofEpochDay(movement.epochDay).format(transactionDateFormat),
                    formatMoney(movement.cents))
            }
            androidx.compose.material3.FilledTonalButton(onClick = { showHistory = true }) { Text("Ver tudo") }
        }
    }

    if (detailId == null && !emergencyOnly && goals.isEmpty()) {
        ArcanumEmptyState(br.com.contasalfa.app.ArcanumLineIcons.Target, "Nenhuma meta ainda",
            "Defina um objetivo e acompanhe quanto falta para chegar lá.",
            primaryLabel = "Criar primeira meta", onPrimary = { error = null; editorId = UUID.randomUUID().toString() },
            suggestions = listOf("Viagem", "Casa nova", "Carro", "Estudos"))
    }
    if (emergencyOnly && reserve == null) {
        ArcanumEmptyState(br.com.contasalfa.app.ArcanumLineIcons.Shield, "Reserva ainda não configurada",
            "Guarde o equivalente a alguns meses do seu custo de vida.",
            primaryLabel = "Configurar reserva", onPrimary = { error = null; editorId = EMERGENCY_RESERVE_ID })
    }
    if (emergencyOnly && reserve != null) {
        var more by rememberSaveable { mutableStateOf(false) }
        var hidden by rememberSaveable { mutableStateOf(false) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(monthControlLabel(month), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            androidx.compose.material3.FilledTonalIconButton(colors = protectionIconColors(), onClick = { hidden = !hidden }, modifier = Modifier.size(48.dp)) {
                val ink = androidx.compose.material3.LocalContentColor.current
                val label = if (hidden) "Mostrar saldo" else "Ocultar saldo"
                androidx.compose.foundation.Canvas(Modifier.size(19.dp, 13.dp).semantics { contentDescription = label }) {
                    drawOval(ink, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
                    drawCircle(ink, size.height / 4)
                    if (hidden) drawLine(ink, androidx.compose.ui.geometry.Offset.Zero, androidx.compose.ui.geometry.Offset(size.width,size.height), 2.dp.toPx())
                }
            }
            Box {
                androidx.compose.material3.FilledTonalIconButton(colors = protectionIconColors(), onClick = { more = true }, modifier = Modifier.size(48.dp).semantics { contentDescription = "Opções da reserva" }) { Text("•••") }
                DropdownMenu(expanded = more, onDismissRequest = { more = false }) {
                    DropdownMenuItem(text = { Text("Editar") },
                        leadingIcon = { Icon(br.com.contasalfa.app.ArcanumLineIcons.Edit, null) }, onClick = { more = false; error = null; editorId = reserve.account.id })
                    DropdownMenuItem(text = { Text("Ver movimentações") },
                        leadingIcon = { Icon(br.com.contasalfa.app.ArcanumLineIcons.List, null) }, onClick = { more = false; showHistory = true })
                }
            }
        }
        val progress = goalOverview(listOf(reserve.savedCents to reserve.account.targetCents))
        ProtectionPanel {
            MetricGroup { slot ->
                Column(slot, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("SUA SEGURANÇA FINANCEIRA", style = MaterialTheme.typography.labelSmall)
                    Text(if (hidden) "••••" else formatMoney(reserve.savedCents), fontSize = 30.sp, style = MaterialTheme.typography.headlineMedium)
                    Text("de ${formatMoney(reserve.account.targetCents)} · ${progress.percent}%",
                        style = MaterialTheme.typography.labelLarge)
                }
                ProtectionShield(limitUsageRatio(reserve.savedCents, reserve.account.targetCents),
                    Modifier.size(90.dp, 102.dp))
            }
            AccountProgress(reserve)
        }
        val account = reserve.account
        account.referenceCents?.let { reference ->
            val replenishment = ReserveReplenishment(reference)
            val monthly = account.temporaryMonthlyCents ?: account.monthlyCents
            val months = replenishment.estimatedMonths(reserve.savedCents, monthly)
            ProtectionPanel(warning = true) {
                val amber = androidx.compose.ui.graphics.Color(0xFFE9C77D)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(br.com.contasalfa.app.ArcanumLineIcons.Shield, null, Modifier.size(17.dp), tint = amber)
                    Text("Recompor proteção", Modifier.weight(1f), color = amber, style = MaterialTheme.typography.titleSmall)
                    ReserveAdjust("Ajustar recomposição") { error = null; focusedEditor = "replenish" }
                }
                val goalLabel = if (account.targetCents == reference) "ao objetivo completo" else "à proteção anterior"
                Text("Faltam ${formatMoney(replenishment.deficitCents(reserve.savedCents))} para chegar $goalLabel (${formatMoney(reference)}).",
                    style = MaterialTheme.typography.bodySmall)
                val cost = account.effectiveEssentialCost(period)
                fun duration(amount: Long) = reserveCoverageMonths(amount, cost)
                    ?.setScale(1, java.math.RoundingMode.HALF_UP)?.toPlainString()?.replace('.', ',')?.plus("m") ?: "—"
                RecoveryTrack(reserve.savedCents, reference, account.targetCents)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val label = if (account.targetCents == reference) "Alvo" else "Anterior"
                    Text("Atual ${duration(reserve.savedCents)} · $label ${duration(reference)}", Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall)
                    Text(months?.let { "${formatMoney(monthly)}/m · ${it}m" } ?: "Sem previsão",
                        color = amber, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Construindo sua reserva", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            ReserveAdjust("Ajustar objetivo") { error = null; focusedEditor = "target" }
        }
        FinanceCard(compact = true) {
            val monthly = account.temporaryMonthlyCents ?: account.monthlyCents
            val remaining = (account.targetCents - reserve.savedCents).coerceAtLeast(0L)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Restante", style = MaterialTheme.typography.labelSmall)
                    Text(formatMoney(remaining), style = MaterialTheme.typography.titleMedium)
                }
                Column(Modifier.weight(1f)) {
                    Text("Aporte vigente", style = MaterialTheme.typography.labelSmall)
                    Text(formatMoney(monthly), style = MaterialTheme.typography.titleMedium)
                }
            }
            val estimate = if (monthly > 0) goalSchedule(account.targetCents, reserve.savedCents, monthly, emptyList()).planMonths else null
            if (estimate != null && estimate in 0L..1200L) {
                OverviewLine("Previsão de conclusão", "", monthLabel(month.plusMonths(estimate)))
            }
            ArcanumActionRow("Ajustar aporte habitual") { error = null; focusedEditor = "habitual" }
        }
        SectionCard {
            Text("Seu custo essencial", style = MaterialTheme.typography.titleMedium)
            account.essentialCosts?.let { br.com.contasalfa.data.decodeEssentialCosts(it) }.orEmpty().forEach {
                OverviewLine(it.name, if (it.lastDue?.let { due -> due < period.start } == true) "Encerrada" else "", formatMoney(it.cents))
            }
            androidx.compose.material3.FilledTonalButton(onClick = { error = null; editingEssentials = true }) { Text("Editar despesas essenciais") }
            OverviewLine("Custo mensal", "", account.effectiveEssentialCost(period)?.let(::formatMoney) ?: "Não definido")
            OverviewLine("Aporte habitual", "", formatMoney(account.monthlyCents))

        }
    }

    if (emergencyOnly && reserve != null) {
        ArcanumActionRow("Histórico da reserva") { showHistory = true }
        ReserveEvolution("Evolução da proteção", history, reserve.account.id, month, financialMonthStart)
        val confirmations by repository.costHistory.collectAsStateWithLifecycle(emptyList())
        var showCostHistory by rememberSaveable { mutableStateOf(false) }
        if (confirmations.isNotEmpty()) SectionCard {
            Text("Histórico de custos essenciais", style = MaterialTheme.typography.titleMedium)
            ContextAction(onClick = { showCostHistory = !showCostHistory }) {
                Text(if (showCostHistory) "Recolher histórico" else "Ver confirmações")
            }
            if (showCostHistory) confirmations.forEach { confirmation ->
                val autonomy = reserveCoverageMonths(confirmation.coverageBalanceCents, confirmation.costCents)
                val coverage = autonomy?.stripTrailingZeros()?.toPlainString()?.replace('.', ',')
                OverviewLine(
                    LocalDate.ofEpochDay(confirmation.dateEpochDay).format(transactionDateFormat),
                    coverage?.let { "$it meses de cobertura na confirmação" } ?: "Cobertura indisponível",
                    formatMoney(confirmation.costCents),
                )
            }
        }
        SectionCard {
            Text("Movimentações recentes", style = MaterialTheme.typography.titleMedium)
            val recent = history.filter { it.accountId == reserve.account.id }.take(3)
            if (recent.isEmpty()) ArcanumEmptyMessage("Nenhum movimento registrado.")
            recent.forEach { movement ->
                OverviewLine(if (movement.cents > 0) "Aporte" else "Retirada",
                    LocalDate.ofEpochDay(movement.epochDay).format(transactionDateFormat), formatMoney(movement.cents))
            }
            androidx.compose.material3.FilledTonalButton(onClick = { showHistory = true }) { Text("Ver tudo") }
        }
    }
    if (detailId != null) {
        val detail = goals.firstOrNull { it.account.id == detailId }
        if (detail != null) {
            val context = LocalContext.current
            if (detail.account.status == GoalStatus.COMPLETED.name ||
                (detail.account.targetCents > 0 && detail.savedCents >= detail.account.targetCents)) {
                FinanceCard {
                    Text("OBJETIVO CONCLUÍDO", color = br.com.contasalfa.app.incomeAccent(), style = MaterialTheme.typography.labelSmall)
                    Text(detail.account.name, style = MaterialTheme.typography.titleLarge)
                    Text("Valor guardado", style = MaterialTheme.typography.bodySmall)
                    Text(formatMoney(detail.savedCents), style = MaterialTheme.typography.headlineMedium)
                }
            }
            val photo by remember(repository, detailId) { repository.observeGoalPhoto(detailId) }
                .collectAsStateWithLifecycle(null)
            val bitmap = rememberProductBitmap(photo?.jpeg)
            val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                if (uri != null) write({}) {
                    repository.setGoalPhoto(detailId, encodeProductPhoto(context.contentResolver, uri))
                }
            }
            var removePhoto by rememberSaveable(detailId) { mutableStateOf(false) }
            val account = detail.account
            val state = GoalStatus.valueOf(account.status)
            val status = when (state) {
                GoalStatus.ACTIVE -> "Ativa"
                GoalStatus.PAUSED -> "Pausada"
                GoalStatus.COMPLETED -> "Concluída"
                GoalStatus.ARCHIVED -> "Arquivada"
            }
            val colors = MaterialTheme.colorScheme
            val accent = roleColor(ColorRole.GOAL, androidx.compose.ui.graphics.Color(0xFFAABEFF))
            val green = br.com.contasalfa.app.incomeAccent()
            val total = goalOverview(listOf(detail.savedCents to account.targetCents))
            val canMove = currentMonth && !busy && state != GoalStatus.ARCHIVED
            var options by rememberSaveable(detailId) { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(monthControlLabel(month), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant)
                        Box {
                            androidx.compose.material3.FilledTonalIconButton(colors = protectionIconColors(), onClick = { options = true },
                                modifier = Modifier.size(48.dp).semantics { contentDescription = "Opções da meta" }) { Text("•••") }
                            if (options) ArcanumSheet(onDismissRequest = { options = false },
                                title = { Text(account.name) },
                                text = {
                                    StatusMark(status)
                                    AmountLine("Guardado", formatMoney(detail.savedCents), "Objetivo de ${formatMoney(account.targetCents)}")
                                    ArcanumActionRow("Editar", { options = false; error = null; editorId = detailId }, enabled = !busy)
                                    if (state != GoalStatus.COMPLETED) ArcanumActionRow(
                                        if (state == GoalStatus.ACTIVE) "Pausar meta" else "Reativar meta", {
                                            options = false
                                            val next = if (state == GoalStatus.ACTIVE) GoalStatus.PAUSED else GoalStatus.ACTIVE
                                            write({}) { repository.changeGoalStatus(account.id, state, next) }
                                        }, enabled = !busy)
                                    if (photo != null) ArcanumActionRow("Remover foto da meta",
                                        { options = false; removePhoto = true }, enabled = !busy)
                                    if (state != GoalStatus.ARCHIVED) {
                                        androidx.compose.material3.HorizontalDivider()
                                        ArcanumActionRow("Arquivar meta", { options = false; error = null; archiveGoalId = account.id },
                                            enabled = !busy && detail.savedCents == 0L)
                                        if (detail.savedCents > 0L) ReadingNote("Retire o saldo antes de arquivar.", warning = true)
                                    }
                                })

                        }
            }
            Surface(Modifier.fillMaxWidth(), color = colors.surface, shape = RoundedCornerShape(18.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant)) {
                Column(Modifier.background(Brush.verticalGradient(listOf(accent.copy(alpha = .09f),
                    androidx.compose.ui.graphics.Color.Transparent))).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Surface(onClick = { picker.launch("image/*") }, enabled = !busy, modifier = Modifier.size(66.dp),
                            shape = RoundedCornerShape(20.dp), color = accent.copy(alpha = .12f)) {
                            if (bitmap != null) Image(bitmap, "Trocar foto da meta", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            else Box(contentAlignment = Alignment.Center) {
                                Icon(br.com.contasalfa.app.ArcanumLineIcons.Target, "Adicionar foto da meta", Modifier.size(28.dp), tint = accent)
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                val priority = listOf("Baixa", "Média", "Alta")[GoalPriority.valueOf(account.priority).ordinal]
                                for (label in listOf("● $priority", status)) {
                                    Surface(shape = RoundedCornerShape(50), color = colors.surfaceVariant) {
                                        Text(label, Modifier.padding(horizontal = 8.dp, vertical = 3.dp), fontSize = 11.sp)
                                    }
                                }
                            }
                            Text(account.name, fontSize = 19.sp, lineHeight = 23.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        }

                    }
                    Column(Modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(formatMoney(detail.savedCents), style = MaterialTheme.typography.headlineSmall,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("de ${formatMoney(account.targetCents)}", Modifier.weight(1f), color = colors.onSurfaceVariant, fontSize = 12.sp)
                            Text("${total.percent}%", color = green, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(colors.surfaceVariant)) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(limitUsageRatio(detail.savedCents, account.targetCents).coerceIn(0f, 1f))
                            .background(accent, RoundedCornerShape(50)))
                    }
                    MetricGroup { slot ->
                        Text("Restante ${formatMoney(total.remaining)}", slot, fontSize = 12.sp)
                        Text("Plano " + if (account.monthlyCents > 0L) formatMoney(account.monthlyCents) + "/mês" else "—", fontSize = 12.sp)
                    }
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("+ Guardar", "− Retirar").forEachIndexed { direction, label ->
                            val tint = if (direction == 0) green else colors.error
                            FilledTonalButton(modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 8.dp), shape = RoundedCornerShape(14.dp),
                                colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                                    containerColor = tint.copy(alpha = .14f), contentColor = tint),
                                enabled = canMove && (direction == 0 || detail.savedCents > 0),
                                onClick = { openMovement(account.id, direction) }) { Text(label) }
                        }
                    }
                    error?.let { Text(it, color = colors.error) }
                }
            }
            if (removePhoto) ArcanumSheet(
                onDismissRequest = { if (!busy) removePhoto = false },
                title = { Text("Remover foto da meta?") },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (bitmap != null) Surface(shape = RoundedCornerShape(16.dp)) {
                            Image(bitmap, "Foto atual", Modifier.size(64.dp), contentScale = ContentScale.Crop)
                        }
                        Text(account.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    }
                    ReadingNote("Só a imagem será removida. O saldo e o histórico da meta continuam disponíveis.")
                    error?.let { Text(it, color = colors.error) }
                },
                confirmButton = { SheetButton(enabled = !busy, destructive = true, onClick = {
                    write({ removePhoto = false }) { repository.setGoalPhoto(detailId, null) }
                }) { Text("Remover foto") } },
                dismissButton = { ContextAction(modifier = Modifier.fillMaxWidth(), enabled = !busy,
                    onClick = { removePhoto = false }) { Text("Cancelar") } },
            )
            GoalWhatIf(detail, month) {
                simulatedMonthly = it
                error = null
                focusedEditor = "goal"
            }
            SectionCard {
                Text("Planejamento", style = MaterialTheme.typography.titleMedium)
                GoalPlanSummary(detail, goalMoves, month, financialMonthStart)
                ContextAction(enabled = detail.account.status != GoalStatus.ARCHIVED.name,
                    onClick = { simulatedMonthly = null; error = null; focusedEditor = "goal" }) { Text("Ajustar planejamento") }
            }
            SectionCard {
                Text("Movimentações", style = MaterialTheme.typography.titleMedium)
                val recent = history.filter { it.accountId == detailId }.take(3)
                if (recent.isEmpty()) ArcanumEmptyMessage("Nenhum movimento registrado.")
                recent.forEach {
                    OverviewLine(if (it.cents < 0) "Retirada" else "Aporte",
                        LocalDate.ofEpochDay(it.epochDay).format(transactionDateFormat), formatMoney(it.cents))
                }
                androidx.compose.material3.FilledTonalButton(onClick = { showHistory = true }) { Text("Ver tudo") }
            }
            ReserveEvolution("Evolução da meta", history, detailId, month, financialMonthStart)
        }
    }

    focusedEditor?.let { action ->
        val value = if (action == "goal") goals.firstOrNull { it.account.id == detailId } else reserve
        if (value != null) key(action, value.account.id) {
            ContributionPlanEditor(action, value, value.account.effectiveEssentialCost(period), busy, error,
                proposalMonthly = simulatedMonthly.takeIf { action == "goal" },
                close = { if (!busy) focusedEditor = null },
                configureRecovery = { temporary, fullTarget, end ->
                    write({ focusedEditor = null }) { repository.configureRecovery(value.account, temporary, fullTarget, end) }
                }) { cents, deadline, habitual ->
                write({ focusedEditor = null }) {
                    when (action) {
                        "target" -> repository.setEmergencyTarget(checkNotNull(cents), habitual)
                        else -> repository.saveContributionPlan(value.account.id, cents ?: 0L, deadline)
                    }
                }
            }
        }
    }
    editorId?.let { id ->
        key(id) {
            val current = accounts.firstOrNull { it.account.id == id }
            var registered by rememberSaveable { mutableStateOf<String?>(null) }
            var goalDraft by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
            var advanced by rememberSaveable { mutableStateOf(false) }
            val close = { if (!busy) editorId = null }
            if (id != EMERGENCY_RESERVE_ID && (current == null) && !advanced) {
                fun pace(values: List<String>, months: Long): String {
                    val target = values[1].toLongOrNull() ?: return "Defina o valor"
                    return formatMoney(target / months + if (target % months == 0L) 0L else 1L)
                }
                fun term(n: Long?) = n?.let { monthLabel(month.plusMonths(it)) } ?: "Sem prazo"
                RegistrationWizard(
                    title = "Nova meta",
                    steps = listOf(
                        RegistrationStep("Nome", "Como se chama a meta?", placeholder = "Ex.: viagem de férias"),
                        RegistrationStep("Valor", "Quanto quer juntar?", RegistrationInput.Money),
                        RegistrationStep("Prazo", "Em quanto tempo?", RegistrationInput.Choice,
                            contextualOptions = { values ->
                                listOf(6L to "6 meses", 12L to "1 ano", 24L to "2 anos").map { (n, label) ->
                                    RegistrationChoice(n.toString(), label, br.com.contasalfa.app.ArcanumLineIcons.Calendar,
                                        detail = "${term(n)} · ${pace(values, n)}/mês")
                                } + RegistrationChoice("none", "Sem prazo", br.com.contasalfa.app.ArcanumLineIcons.Target,
                                    detail = "Definir o ritmo depois")
                            }),
                    ),
                    close = close, busy = busy, error = error, tint = { RegistrationYellow },
                    onAlternativeDraft = { goalDraft = ArrayList(it) },
                    alternative = "Opções avançadas" to { advanced = true },
                    preview = { index, values ->
                        if (index == 1) MovementPanel(values[0], br.com.contasalfa.app.ArcanumLineIcons.Target,
                            listOf("Saldo inicial" to formatMoney(0L)),
                            "Objetivo" to (values[1].toLongOrNull()?.let(::formatMoney) ?: "A definir"), Modifier.padding(top = 12.dp))
                    },
                    reviewPanel = { values ->
                        val n = values[2].toLongOrNull()
                        MovementPanel(values[0], br.com.contasalfa.app.ArcanumLineIcons.Target,
                            listOf("Prazo" to term(n), "Sugestão mensal" to (n?.let { pace(values, it) } ?: "Livre")),
                            "Objetivo" to formatMoney(values[1].toLong()))
                        ReadingNote("Criar a meta não movimenta seu saldo.")
                    },
                    receiptPanel = { values ->
                        MovementPanel(values[0], br.com.contasalfa.app.ArcanumLineIcons.Check,
                            listOf("Prazo" to term(values[2].toLongOrNull()), "Aporte mensal" to "Não definido"),
                            "Objetivo" to formatMoney(values[1].toLong()))
                    },
                    save = { values, done ->
                        val newId = UUID.randomUUID().toString()
                        val desired = values[2].toLongOrNull()?.let { month.plusMonths(it).toString() }
                        write(done) {
                            repository.save(ReserveAccount(newId, values[0].trim(), values[1].toLong(), 0,
                                GoalPriority.MEDIUM.name, GoalStatus.ACTIVE.name, null, desiredMonth = desired))
                            registered = newId
                        }
                    },
                    undo = { done -> registered?.let { newId ->
                        write(done) { repository.undoGoalRegistration(newId); registered = null }
                    } },
                )
            } else ReserveAccountEditor(id, current, busy, error, close, goalDraft, month) { account ->
                write({ editorId = null }) { repository.save(account) }
            }
        }
    }
    movementId?.let { id ->
        accounts.firstOrNull { it.account.id == id }?.let { balance ->
            key(id) {
                val emergency = id == EMERGENCY_RESERVE_ID
                val action = RegistrationStep("Ação", "O que você quer fazer?", RegistrationInput.Choice,
                    options = listOf(RegistrationChoice("deposit", "Aportar", br.com.contasalfa.app.ArcanumLineIcons.Plus, detail = "Guardar parte do saldo livre"),
                        RegistrationChoice("withdraw", "Retirar", br.com.contasalfa.app.ArcanumLineIcons.Minus, detail = "Devolver ao saldo livre")))
                val value = RegistrationStep("Valor", "Quanto?", RegistrationInput.Money)
                val selectable = goals.filter { it.account.status != GoalStatus.ARCHIVED.name }
                val steps = if (emergency) listOf(action, value,
                    RegistrationStep("Origem", "De onde sai o dinheiro?", RegistrationInput.Choice,
                        options = listOf(RegistrationChoice("source", if (initialMovementDirection == 0) "Saldo livre" else "Dinheiro guardado")),
                        contextualOptions = { answers ->
                            val withdrawal = answers[0] == "withdraw"
                            listOf(RegistrationChoice("source", if (withdrawal) "Dinheiro guardado" else "Saldo livre",
                                br.com.contasalfa.app.ArcanumLineIcons.Swap,
                                detail = if (withdrawal) "Destino · saldo livre" else "Destino · reserva"))
                        }))
                else listOf(action, RegistrationStep("Meta", "Em qual meta?", RegistrationInput.Choice,
                    options = selectable.map { RegistrationChoice(it.account.id, it.account.name, br.com.contasalfa.app.ArcanumLineIcons.Target,
                        detail = "Guardado · ${formatMoney(it.savedCents)}") }), value)
                var operation by rememberSaveable { mutableStateOf<String?>(null) }
                var movementAccount by rememberSaveable { mutableStateOf<String?>(null) }
                var receipt by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
                RegistrationWizard(
                    title = if (emergency) "Movimentar reserva" else "Movimentar meta",
                    steps = steps,
                    initial = listOf(if (initialMovementDirection == 0) "deposit" else "withdraw", if (emergency) "" else id, ""),
                    busy = busy, error = error,
                    close = { if (!busy) movementId = null },
                    tint = { if (it[0] == "withdraw") RegistrationPink else RegistrationGreen },
                    saveLabel = "Registrar movimento",
                    blockingReason = { index, answers ->
                        val position = if (emergency) 1 else 2
                        val selected = if (emergency) balance else selectable.firstOrNull { it.account.id == answers[1] }
                        val amount = answers[position].toLongOrNull()
                        if ((index == position || index == null) && answers[0] == "withdraw" &&
                            selected != null && amount != null && amount > selected.savedCents)
                            "Você pode retirar até ${formatMoney(selected.savedCents)}." else null
                    },
                    preview = { index, answers ->
                        val position = if (emergency) 1 else 2
                        val selected = if (emergency) balance else selectable.firstOrNull { it.account.id == answers[1] }
                        if (selected != null && (index == position || index == 0)) {
                            val withdrawal = answers[0] == "withdraw"
                            val amount = if (index == position) answers[position].toLongOrNull() else null
                            val projected = selected.savedCents + (amount ?: 0L) * if (withdrawal) -1 else 1
                            MovementPanel(selected.account.name, br.com.contasalfa.app.ArcanumLineIcons.Target,
                                listOf("Objetivo" to formatMoney(selected.account.targetCents)),
                                if (amount == null || projected < 0) "Guardado agora" to formatMoney(selected.savedCents)
                                else "Após o movimento" to formatMoney(projected), Modifier.padding(top = 12.dp))
                        }
                    },
                    reviewPanel = { answers ->
                        val selected = if (emergency) balance else selectable.firstOrNull { it.account.id == answers[1] }
                        val amount = answers[if (emergency) 1 else 2].toLongOrNull()
                        if (selected != null && amount != null) {
                            val withdrawal = answers[0] == "withdraw"
                            MovementPanel(selected.account.name, br.com.contasalfa.app.ArcanumLineIcons.Swap,
                                listOf("Guardado agora" to formatMoney(selected.savedCents),
                                    (if (withdrawal) "Retirada" else "Aporte") to formatMoney(amount)),
                                "Guardado após a operação" to formatMoney(selected.savedCents + if (withdrawal) -amount else amount))
                        }
                    },
                    receiptPanel = { answers ->
                        val selected = if (emergency) balance else accounts.firstOrNull { it.account.id == movementAccount }
                        MovementPanel(selected?.account?.name ?: "Movimento", br.com.contasalfa.app.ArcanumLineIcons.Check,
                            listOf("Data" to br.com.contasalfa.DemoEnvironment.today().format(transactionDateFormat)),
                            (if (answers[0] == "withdraw") "Retirada registrada" else "Aporte registrado") to
                                formatMoney(answers[if (emergency) 1 else 2].toLong()), Modifier.padding(top = 12.dp))
                    },
                    save = { answers, done ->
                        val account = if (emergency) id else answers[1]
                        val amount = answers[if (emergency) 1 else 2].toLong() * if (answers[0] == "withdraw") -1 else 1
                        val newOperation = UUID.randomUUID().toString()
                        write(done) {
                            val values = repository.registerMovement(newOperation, br.com.contasalfa.DemoEnvironment.today(), account, amount)
                            operation = newOperation
                            movementAccount = account
                            receipt = ArrayList(values.map { it?.toString().orEmpty() })
                        }
                    },
                    undo = { done ->
                        val savedOperation = operation
                        val savedAccount = movementAccount
                        if (savedOperation != null && savedAccount != null) write(done) {
                            repository.undoMovementRegistration(savedOperation, savedAccount, receipt.map(String::toLongOrNull))
                            operation = null
                            movementAccount = null
                        }
                    },
                )
            }
        }
    }
    if (distribute) {
        GoalDistributionEditor(accounts, freeReserveCash(budget), busy, error, { if (!busy) distribute = false }) { operation, amounts ->
            write({ distribute = false }) { repository.move(operation, br.com.contasalfa.DemoEnvironment.today(), amounts) }
        }
    }
    if (showHistory) {
        val movements = history.filter { (it.accountId == EMERGENCY_RESERVE_ID) == emergencyOnly && (detailId == null || it.accountId == detailId) }
        val rhythmByGoal = remember(accounts, movements, month, financialMonthStart) {
            goals.filter { !emergencyOnly && (detailId == null || it.account.id == detailId) && it.account.status == GoalStatus.ACTIVE.name }
                .associate { balance ->
                    val entries = movements.filter { it.accountId == balance.account.id }.map {
                        LocalDate.ofEpochDay(it.epochDay) to it.cents
                    }
                    val net = completeGoalPeriods(entries, month, financialMonthStart)
                    balance.account.id to (balance.account.name to goalContributionPace(balance.account.monthlyCents, net))
                }
        }
        ReserveDestination(emergencyOnly, onDismissRequest = { showHistory = false }, title = { Text(if (emergencyOnly) "Movimentações da reserva" else "Histórico de movimentos") }, text = {
            val period = FinancialMonth(month, financialMonthStart)
            val monthEntries = movements.filter { LocalDate.ofEpochDay(it.epochDay) in period }
            val totals = remember(monthEntries) { reserveMonthlyTotals(monthEntries.map { it.cents }) }
            var query by rememberSaveable { mutableStateOf("") }
            val names = accounts.associate { it.account.id to it.account.name }
            val shortDate = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")
            MovementPanel(monthLabel(month), br.com.contasalfa.app.ArcanumLineIcons.Calendar,
                listOf("Aportes brutos" to formatMoney(totals.deposits), "Retiradas" to formatMoney(totals.withdrawals)),
                "Resultado do mês" to formatMoney(totals.net))
            if (rhythmByGoal.isNotEmpty()) {
                var expanded by rememberSaveable { mutableStateOf(false) }
                val behind = rhythmByGoal.values.count { it.second == GoalContributionPace.BELOW }
                androidx.compose.material3.OutlinedButton(onClick = { expanded = !expanded },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(if (expanded) "Ocultar ritmo" else "Ritmo das metas", style = MaterialTheme.typography.titleSmall)
                        Text(if (behind > 0) "Abaixo do plano · $behind" else "Metas ativas · ${rhythmByGoal.size}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                    Icon(if (expanded) br.com.contasalfa.app.ArcanumLineIcons.Minus else br.com.contasalfa.app.ArcanumLineIcons.Plus, null)
                }
                if (expanded) FinanceCard(compact = true) {
                    Text("Até três meses completos anteriores", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    rhythmByGoal.values.forEach { (name, pace) ->
                        val label = when (pace) {
                            GoalContributionPace.ABOVE -> "Acima do plano"
                            GoalContributionPace.ON_PLAN -> "Dentro do plano"
                            GoalContributionPace.BELOW -> "Abaixo do plano"
                            GoalContributionPace.INSUFFICIENT_HISTORY -> "Histórico insuficiente"
                            GoalContributionPace.NO_PLAN -> "Sem aporte planejado"
                        }
                        OverviewLine(name, "", label)
                    }
                }
            }
            if (movements.isEmpty()) ArcanumEmptyMessage("Nenhum movimento registrado.")
            var kind by rememberSaveable { mutableIntStateOf(0) }
            FormLabel("Histórico completo", br.com.contasalfa.app.ArcanumLineIcons.List)
            AlfaField(query, { query = it }, { Text(if (emergencyOnly) "Buscar movimento ou data…" else "Buscar meta, movimento ou data") }, singleLine = true)
            AlfaSegments(listOf("Todas", "Aportes", "Retiradas"), kind) { kind = it }
            val visibleMovements = movements.filter {
                val date = LocalDate.ofEpochDay(it.epochDay)
                val label = if (it.cents > 0) "Aporte" else "Retirada"
                (kind == 0 || if (kind == 1) it.cents > 0L else it.cents < 0L) &&
                    "${names[it.accountId].orEmpty()} $label ${date.format(shortDate)} $date ${date.dayOfMonth}/${date.monthValue}/${date.year} ${monthLabel(YearMonth.from(date))} ${formatMoney(kotlin.math.abs(it.cents))}".contains(query.trim(), true)
            }
            if (query.isNotEmpty() || kind != 0) {
                if (visibleMovements.isNotEmpty()) {
                    val filtered = reserveMonthlyTotals(visibleMovements.map { it.cents })
                    AmountLine("Resultado do filtro · ${visibleMovements.size}", formatMoney(filtered.net), strong = true)
                }
                ContextAction(onClick = { query = ""; kind = 0 }) { Text("Limpar filtros") }
            }
            if (visibleMovements.isEmpty() && movements.isNotEmpty()) ArcanumEmptyMessage("Sem movimentos neste filtro.")
            if (emergencyOnly) {
                visibleMovements.sortedByDescending { it.epochDay }.groupBy { YearMonth.from(LocalDate.ofEpochDay(it.epochDay)) }
                    .forEach { (date, entries) ->
                        val net = reserveMonthlyTotals(entries.map { it.cents }).net
                        ReserveHistoryMonth(monthLabel(date), entries, net)
                    }
            } else visibleMovements.sortedByDescending { it.epochDay }.forEach { movement ->
                val name = names[movement.accountId].orEmpty()
                OverviewLine(name, "${LocalDate.ofEpochDay(movement.epochDay).format(shortDate)} · ${if (movement.cents > 0) "Aporte" else "Retirada"}",
                    (if (movement.cents > 0) "+" else "") + formatMoney(movement.cents))
            }
        })
    }
}

@Composable
private fun GoalOverviewCard(
    balance: ReserveAccountBalance, movements: List<br.com.contasalfa.data.ReserveMovement>,
    month: YearMonth, startDay: Int, canMove: Boolean, onDetails: () -> Unit,
    onEdit: () -> Unit, onDeposit: () -> Unit, onWithdraw: () -> Unit,
) {
    val account = balance.account
    val status = GoalStatus.valueOf(account.status)
    val label = when (status) {
        GoalStatus.ACTIVE -> "Ativa"
        GoalStatus.PAUSED -> "Pausada"
        GoalStatus.COMPLETED -> "Concluída"
        GoalStatus.ARCHIVED -> "Arquivada"
    }
    val totals = goalOverview(listOf(balance.savedCents to account.targetCents))
    val progress = limitUsageRatio(balance.savedCents, account.targetCents).coerceIn(0f, 1f)
    val colors = MaterialTheme.colorScheme
    val accent = roleColor(ColorRole.GOAL, androidx.compose.ui.graphics.Color(0xFFAABEFF))
    var actions by rememberSaveable(account.id) { mutableStateOf(false) }
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
        color = if (status == GoalStatus.ARCHIVED) colors.surfaceContainer
            else lerp(colors.surfaceContainer, accent, .12f)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                StatusMark(label,if(status==GoalStatus.ACTIVE)colors.primary else colors.onSurfaceVariant)
                Box {
                    IconButton(onClick = { actions = true }) { Icon(Icons.Default.MoreVert, "Opções de ${account.name}") }
                    DropdownMenu(expanded = actions, onDismissRequest = { actions = false }) {
                        DropdownMenuItem(text = { Text("Editar") }, onClick = { actions = false; onEdit() })
                        if (balance.savedCents > 0L) DropdownMenuItem(
                            text = { Text("Retirar") }, enabled = canMove,
                            onClick = { actions = false; onWithdraw() },
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(account.name,style=MaterialTheme.typography.titleSmall,color=colors.onSurface)
                    Text(formatMoney(balance.savedCents),style=MaterialTheme.typography.headlineSmall,color=colors.onSurface)
                    Text("de ${formatMoney(account.targetCents)}",color=colors.onSurfaceVariant,style=MaterialTheme.typography.bodySmall)
                }
                if(!compactTextSpace()) Surface(Modifier.size(52.dp), shape = RoundedCornerShape(14.dp),
                    color = lerp(colors.surface, accent, .14f)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Star, null, tint = colors.primary) }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(4) { index ->
                    val segment = (progress * 4f - index).coerceIn(0f, 1f)
                    LinearProgressIndicator(progress = { segment }, modifier = Modifier.weight(1f).height(5.dp))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(0, 25, 50, 75, 100).forEach { level ->
                    Text("$level%", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
            }
            Text("${totals.percent}% concluído · Falta ${formatMoney(totals.remaining)}",
                style = MaterialTheme.typography.bodySmall)
            Surface(color = colors.surface, shape = RoundedCornerShape(12.dp)) {
                Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("Guardar por mês", style = MaterialTheme.typography.labelSmall)
                        Text(formatMoney(account.monthlyCents), style = MaterialTheme.typography.bodyMedium)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Prazo desejado", style = MaterialTheme.typography.labelSmall)
                        val deadline = account.desiredMonth?.takeIf(::isDesiredMonth)?.let { monthLabel(YearMonth.parse(it)) }
                        Text(deadline ?: "Sem prazo", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (status == GoalStatus.PAUSED) Text("Plano pausado", style = MaterialTheme.typography.bodySmall)
            if (status == GoalStatus.ACTIVE) {
                val schedule = rememberGoalSchedule(balance, movements, month, startDay)
                Text(goalPaceLabel(schedule.pace), style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant)
            }
            MetricGroup { slot ->
                OutlinedButton(onClick = onDetails, modifier = slot.heightIn(min = 48.dp).testTag("goal-details-${account.id}")) { Text("Ver detalhes") }
                FilledTonalButton(onClick = onDeposit, modifier = slot.heightIn(min = 48.dp), enabled = canMove) { Text("Guardar") }
            }
        }
    }
}

@Composable
private fun rememberGoalSchedule(balance: ReserveAccountBalance, movements: List<br.com.contasalfa.data.ReserveMovement>,
    month: YearMonth, startDay: Int): GoalSchedule {
    val account = balance.account
    val entries = remember(movements, account.id, month, startDay) {
        completeGoalPeriods(movements.filter { it.accountId == account.id }.map {
            LocalDate.ofEpochDay(it.epochDay) to it.cents
        }, month, startDay)
    }
    return goalSchedule(account.targetCents, balance.savedCents, account.monthlyCents, entries)
}

private fun goalPaceLabel(pace: GoalContributionPace): String = when (pace) {
    GoalContributionPace.ABOVE -> "Acima do plano"
    GoalContributionPace.ON_PLAN -> "Dentro do plano"
    GoalContributionPace.BELOW -> "Abaixo do plano"
    GoalContributionPace.NO_PLAN -> "Sem aporte planejado"
    GoalContributionPace.INSUFFICIENT_HISTORY -> "Histórico insuficiente"
}

@Composable
private fun GoalPlanSummary(balance: ReserveAccountBalance, movements: List<br.com.contasalfa.data.ReserveMovement>,
    month: YearMonth, startDay: Int) {
    val account = balance.account
    val schedule = rememberGoalSchedule(balance, movements, month, startDay)
    OverviewLine("Prazo desejado", "", account.desiredMonth ?: "Sem prazo definido")
    OverviewLine("Guardar por mês", "", formatMoney(account.monthlyCents))
    if (account.status == GoalStatus.PAUSED.name || account.status == GoalStatus.ARCHIVED.name) {
        Text(if (account.status == GoalStatus.PAUSED.name) "Plano pausado" else "Meta arquivada")
        return
    }
    fun duration(months: Long): String = when (months) {
        0L -> "Objetivo alcançado"
        1L -> "1 mês"
        else -> "$months meses"
    }
    OverviewLine("Pelo aporte planejado", "", schedule.planMonths?.let(::duration) ?: "Sem estimativa")
    OverviewLine("Pelo ritmo atual", goalPaceLabel(schedule.pace), schedule.actualMonths?.let(::duration) ?: "Sem previsão")
    if (balance.savedCents < account.targetCents) {
        fun comparison(delta: Long) = when {
            delta == 0L -> "No prazo desejado"
            delta < 0 -> "${-delta} mês(es) antes do prazo"
            else -> "$delta mês(es) depois do prazo"
        }
        compareGoalDeadline(month, account.desiredMonth, schedule.planMonths)?.let {
            OverviewLine("Plano × prazo", "", comparison(it))
        }
        compareGoalDeadline(month, account.desiredMonth, schedule.actualMonths)?.let {
            OverviewLine("Ritmo × prazo", "", comparison(it))
        }
    }
}

@Composable
private fun ReserveAccountEditor(id: String, current: ReserveAccountBalance?, busy: Boolean, error: String?,
    close: () -> Unit, draft: List<String>, draftMonth: YearMonth, save: (ReserveAccount) -> Unit) {
    val emergency = id == EMERGENCY_RESERVE_ID
    var name by rememberSaveable { mutableStateOf(current?.account?.name ?: if (emergency) "Reserva de emergência" else draft.firstOrNull().orEmpty()) }
    var target by rememberSaveable { mutableStateOf((current?.account?.targetCents ?: draft.getOrNull(1)?.toLongOrNull())?.let(::moneyInput).orEmpty()) }
    var monthly by rememberSaveable { mutableStateOf(current?.account?.monthlyCents?.takeIf { it > 0L }?.let(::moneyInput).orEmpty()) }
    var priority by rememberSaveable { mutableStateOf(current?.account?.priority ?: GoalPriority.MEDIUM.name) }
    var status by rememberSaveable { mutableStateOf(current?.account?.status ?: GoalStatus.ACTIVE.name) }
    val targetCents = parseMoney(target)
    val monthlyCents = if (monthly.isBlank()) 0L else parseSettlementMoney(monthly)
    var deadline by rememberSaveable {
        mutableStateOf(current?.account?.desiredMonth ?: draft.getOrNull(2)?.toLongOrNull()?.let { draftMonth.plusMonths(it).toString() }.orEmpty())
    }
    val validDeadline = deadline.isBlank() || isDesiredMonth(deadline)
    var essentials by rememberSaveable { mutableStateOf(current?.account?.essentialMonthlyCents?.let(::moneyInput).orEmpty()) }
    var temporary by rememberSaveable { mutableStateOf(current?.account?.temporaryMonthlyCents?.let(::moneyInput).orEmpty()) }
    val essentialCents = parseMoney(essentials)
    val temporaryCents = parseSettlementMoney(temporary)
    val validEssentials = essentials.isBlank() || (essentialCents ?: 0L) > 0L
    val validTemporary = temporary.isBlank() || temporaryCents != null
    val recovering = emergency && current?.account?.referenceCents != null
    ArcanumSheet(onDismissRequest = close, title = { Text(if (emergency) "Reserva de emergência" else "Meta") }, text = {
        AlfaField(name, { name = it }, { Text("Nome") }, modifier = Modifier.fillMaxWidth(), enabled = !busy, singleLine = true)
        FormLabel("Progresso", br.com.contasalfa.app.ArcanumLineIcons.Target)
        SheetMoneyField(target, { target = it }, "Objetivo", !busy)
        if (targetCents != null && targetCents > 0L) {
            val saved = current?.savedCents ?: 0L
            MovementPanel("Posição da conta", br.com.contasalfa.app.ArcanumLineIcons.Target,
                listOf("Guardado" to formatMoney(saved)), "Falta juntar" to formatMoney((targetCents - saved).coerceAtLeast(0L)))
        } else if (target.isNotEmpty()) ReadingNote("O objetivo precisa ser maior que zero.", warning = true)
        FormLabel("Planejamento", br.com.contasalfa.app.ArcanumLineIcons.Calendar)
        SheetMoneyField(monthly, { monthly = it }, "Aporte mensal planejado", !busy)
        if (monthlyCents == null) ReadingNote("Revise o aporte mensal.", warning = true)
        else if (monthlyCents == 0L) ReadingNote("Sem aporte mensal planejado.")
        if (emergency && current?.account?.essentialCosts == null) SheetMoneyField(essentials, { essentials = it }, "Custo essencial mensal", !busy)
        if (emergency && current == null && essentialCents != null && targetCents != null && targetCents > 0L) {
            reserveCoverageMonths(targetCents, essentialCents)?.let { months ->
                AmountLine("Proteção desejada", months.setScale(1, java.math.RoundingMode.HALF_UP)
                    .toPlainString().replace('.', ',') + " meses", strong = true)
            }
            ReadingNote("O objetivo não constitui depósito. A reserva começa sem saldo.")
        }
        if (!validEssentials) ReadingNote("Informe um custo positivo ou deixe vazio.", warning = true)
        if (recovering) SheetMoneyField(temporary, { temporary = it }, "Aporte temporário de recomposição", !busy)
        if (recovering) {
            if (!validTemporary) ReadingNote("Revise o aporte temporário.", warning = true)
            else if (monthlyCents != null) MovementPanel("Durante a recomposição", br.com.contasalfa.app.ArcanumLineIcons.Swap,
                listOf("Após o plano" to formatMoney(monthlyCents)),
                "Agora" to (if (temporaryCents == 0L) "Pausado" else formatMoney(temporaryCents ?: monthlyCents)))
            AlfaSegments(listOf("Usar habitual", "Pausar"),
                when { temporary.isBlank() -> 0; temporaryCents == 0L -> 1; else -> -1 }, enabled = !busy) {
                temporary = if (it == 0) "" else "0"
            }
        }
        if (!emergency) {
            AlfaField(deadline, { deadline = it }, { Text("Prazo desejado · AAAA-MM (opcional)") }, modifier = Modifier.fillMaxWidth(), enabled = !busy, singleLine = true)
            if (!validDeadline) Text("Informe um mês válido no formato AAAA-MM.", color = MaterialTheme.colorScheme.error)
            FormLabel("Prioridade", br.com.contasalfa.app.ArcanumLineIcons.Target)
            AlfaSegments(listOf("Baixa", "Média", "Alta"), GoalPriority.valueOf(priority).ordinal, enabled = !busy) {
                priority = GoalPriority.entries[it].name
            }
            if (current != null) {
                FormLabel("Status", br.com.contasalfa.app.ArcanumLineIcons.Check)
                AlfaSegments(listOf("Ativa", "Pausada", "Concluída", "Arquivada"), GoalStatus.valueOf(status).ordinal, enabled = !busy) {
                    status = GoalStatus.entries[it].name
                }
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }, confirmButton = {
        SheetButton(enabled = !busy && validEssentials && validTemporary && validDeadline && name.isNotBlank() && targetCents != null && targetCents > 0 && monthlyCents != null,
            onClick = { save(ReserveAccount(id, name.trim(), checkNotNull(targetCents), checkNotNull(monthlyCents), priority, status, null,
                essentialMonthlyCents = essentialCents.takeIf { emergency && essentials.isNotBlank() },
                temporaryMonthlyCents = temporaryCents.takeIf { recovering && temporary.isNotBlank() },
                desiredMonth = deadline.takeIf { !emergency && it.isNotBlank() })) }) {
            Text("Salvar")
        }
    })
}

@Composable
private fun GoalDistributionEditor(accounts: List<ReserveAccountBalance>, free: Long, busy: Boolean, error: String?,
    close: () -> Unit, confirm: (String, Map<String, Long>) -> Unit) {
    val operation = rememberSaveable { UUID.randomUUID().toString() }
    var amount by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableIntStateOf(0) }
    val requested = parseMoney(amount) ?: 0L
    val targets = accounts.filter { it.account.id != EMERGENCY_RESERVE_ID }.map {
        val account = it.account
        GoalDistributionTarget(account.id, account.targetCents, it.savedCents, account.monthlyCents,
            GoalPriority.valueOf(account.priority), GoalStatus.valueOf(account.status))
    }
    var manual by rememberSaveable { mutableStateOf(false) }
    var beganManual by rememberSaveable { mutableStateOf(false) }
    var excluded by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var draft by rememberSaveable(stateSaver = listSaver<Map<String, String>, String>(
        save = { it.flatMap { (id, value) -> listOf(id, value) } },
        restore = { it.chunked(2).associate { pair -> pair[0] to pair[1] } },
    )) { mutableStateOf(emptyMap()) }
    val distribution = remember(requested, free, targets, mode, excluded) {
        suggestGoalDistribution(requested, free, targets.filterNot { it.id in excluded }, GoalDistributionMode.entries[mode])
    }
    val eligible = targets.filter {
        it.id !in excluded && it.capacityCents > 0 &&
            (it.status == GoalStatus.ACTIVE || manual && it.status == GoalStatus.PAUSED)
    }
    val amounts = if (manual) eligible.mapNotNull { goal ->
        parseMoney(draft[goal.id].orEmpty())?.takeIf { it > 0 }?.let { goal.id to it }
    }.toMap() else distribution.amounts
    val distributed = amounts.values.sum()
    val invalid = distributed > requested || distributed > free || eligible.any { goal ->
        val raw = draft[goal.id].orEmpty()
        manual && raw.isNotBlank() && (parseMoney(raw) == null || (amounts[goal.id] ?: 0L) > goal.capacityCents)
    }
    ArcanumSheet(onDismissRequest = close, title = { Text("Distribuir dinheiro") }, text = {
        AmountLine("Saldo livre",formatMoney(free),strong=true)
        SheetMoneyField(amount, { amount = it }, "Valor para distribuir", !busy)
        AlfaSegments(listOf("Automático", "Manual"), if (manual) 1 else 0, enabled = !busy) {
            if (it == 1 && !beganManual) {
                draft = distribution.amounts.mapValues { entry -> moneyInput(entry.value) }
                excluded = ArrayList((excluded + targets.filter { goal -> goal.status == GoalStatus.PAUSED }.map { goal -> goal.id }).distinct())
                beganManual = true
            }
            manual = it == 1
        }
        if (!manual) AlfaSegments(listOf("Igualmente", "Planejamento", "Prioridade"), mode, enabled = !busy) { mode = it }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            accounts.forEach { balance ->
                val id = balance.account.id
                val goal = targets.firstOrNull { it.id == id }
                if (goal != null && goal.capacityCents > 0 &&
                    (goal.status == GoalStatus.ACTIVE || manual && goal.status == GoalStatus.PAUSED)) {
                    val included = id !in excluded
                    val scheme = MaterialTheme.colorScheme
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(if (included) scheme.primary.copy(alpha = .09f) else scheme.surfaceContainer)
                        .toggleable(included, enabled = !busy, role = androidx.compose.ui.semantics.Role.Checkbox) { checked ->
                            excluded = ArrayList(if (checked) excluded - id else excluded + id)
                        }.heightIn(min = 52.dp).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Checkbox(checked = included, enabled = !busy, onCheckedChange = null)
                        Column(Modifier.weight(1f)) {
                            Text(balance.account.name, style = MaterialTheme.typography.titleSmall)
                            val prefix = if (goal.status == GoalStatus.PAUSED) "Pausada · " else ""
                            Text("${prefix}Faltam ${formatMoney(goal.capacityCents)}", style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant)
                        }
                    }
                    if (id !in excluded) {
                        if (manual) {
                            val input = draft[id].orEmpty()
                            val value = parseMoney(input)
                            Column(Modifier.testTag("allocation-$id")) {
                                SheetMoneyField(input, { draft = draft + (id to it) }, "Aporte", !busy)
                                if (value != null && value > goal.capacityCents) {
                                    ReadingNote("Excede o objetivo em ${formatMoney(value - goal.capacityCents)}.", warning = true)
                                    ContextAction(enabled = !busy, onClick = {
                                        draft = draft + (id to moneyInput(goal.capacityCents))
                                    }) { Text("Usar o limite da meta") }
                                } else if (input.isNotBlank() && value == null) {
                                    ReadingNote("Informe um valor positivo ou deixe vazio.", warning = true)
                                } else if (value != null) AmountLine("Após o aporte", formatMoney(balance.savedCents + value))
                            }
                        } else {
                            OverviewLine("Aporte sugerido", "Guardado: ${formatMoney(balance.savedCents)}",
                                formatMoney(amounts[id] ?: 0L))
                        }
                    }
                }
            }
        }
        if (invalid) ReadingNote(when {
            distributed > free -> "O total ultrapassa o saldo livre."
            distributed > requested -> "A soma ultrapassa o valor para distribuir."
            else -> "Confira os valores e o limite de cada meta."
        }, warning = true)
        else if (requested > 0L) MovementPanel("Distribuição", br.com.contasalfa.app.ArcanumLineIcons.Swap,
            listOf("Distribuído" to formatMoney(distributed), "Não distribuído" to formatMoney(requested - distributed)),
            "Saldo livre após distribuição" to formatMoney(free - distributed))
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }, confirmButton = {
        SheetButton(enabled = !busy && !invalid && amounts.isNotEmpty(),
            onClick = { confirm(operation, amounts) }) { Text("Confirmar distribuição") }
    })
}

@Composable
internal fun GoalLedgerScreen(
    repository: ReserveLedgerRepository, budget: MonthlyBudget, month: YearMonth, financialMonthStart: Int,
    changeMonth: (YearMonth) -> Unit, back: () -> Unit, tools: () -> Unit, onGoalDetails: (String) -> Unit,
) {
    FinanceScreen(title = null, referencePalette = ReferencePalette.GOALS) {
        var selectMonth by rememberSaveable { mutableStateOf(false) }
        ReferenceHeader(back, tools) {
            ContextAction(onClick = { selectMonth = !selectMonth }) {
                Text("Metas de Economia", style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface)
            }
        }
        if (selectMonth) MonthPill(month, true, changeMonth)
        ReserveLedgerPanel(repository, budget, month, financialMonthStart, onGoalDetails = onGoalDetails)
    }
}

@Composable
internal fun ReserveHeader(title: String, month: YearMonth, change: (YearMonth) -> Unit, back: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    ReferenceHeader(back, null) {
        val ink = androidx.compose.material3.LocalContentColor.current
        ContextAction(onClick = { expanded = !expanded }) {
            Text(when (title) { "Reserva de emergência" -> "Reserva"; "Detalhes da meta" -> "Detalhes da Meta"; else -> title }, style = MaterialTheme.typography.titleMedium, color = ink)
        }
    }
    if (expanded) MonthPill(month, true, change)
}


private data class GoalCurve(val points: List<Float>, val months: Int?)

// Only a preview. Neither the hypothetical return nor the extra deposit enters the ledger.
private fun goalCurve(balance: ReserveAccountBalance, monthly: Long, extra: Long, halfPercent: Long): GoalCurve {
    val target = balance.account.targetCents.toDouble()
    val factor = Math.pow(1.0 + halfPercent / 200.0, 1.0 / 12.0)
    var saved = balance.savedCents.toDouble() + extra
    val points = mutableListOf<Float>()
    for (elapsed in 0..120) {
        points.add((saved / target).toFloat().coerceIn(0f, 1f))
        if (saved >= target) return GoalCurve(points, elapsed)
        if (monthly == 0L && halfPercent == 0L) break
        saved = saved * factor + monthly
    }
    return GoalCurve(points, null)
}

@Composable
private fun GoalWhatIf(balance: ReserveAccountBalance, month: YearMonth, review: (Long) -> Unit) {
    val account = balance.account
    if (account.targetCents <= 0 || balance.savedCents >= account.targetCents ||
        account.status in listOf(GoalStatus.COMPLETED.name, GoalStatus.ARCHIVED.name)) return
    var amount by rememberSaveable(account.id, account.monthlyCents) {
        mutableLongStateOf(account.monthlyCents.takeIf { it > 0 } ?: 25000L)
    }
    var extra by rememberSaveable(account.id) { mutableLongStateOf(0L) }
    var rate by rememberSaveable(account.id) { mutableLongStateOf(0L) }
    val base = remember(balance) { goalCurve(balance, account.monthlyCents, 0, 0) }
    val scenario = remember(balance, amount, extra, rate) { goalCurve(balance, amount, extra, rate) }
    val colors = MaterialTheme.colorScheme
    val accent = roleColor(ColorRole.GOAL, androidx.compose.ui.graphics.Color(0xFFAABEFF))
    fun eta(count: Int?, stationary: Boolean): String = count?.let {
        val date = month.plusMonths(it.toLong())
        date.format(java.time.format.DateTimeFormatter.ofPattern("MMM yy", java.util.Locale.forLanguageTag("pt-BR")))
            .replace(".", "").replaceFirstChar { ch -> ch.uppercase() } + " (${it}m)"
    } ?: if (stationary) "Sem avanço" else "Mais de 10 anos"
    FinanceCard {
        PanelTitle("Simulador “E se?”", br.com.contasalfa.app.ArcanumLineIcons.Trend)
        val ink = readableRoleColor(accent, colors.background)
        Column(Modifier.fillMaxWidth().background(colors.background, RoundedCornerShape(14.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            @Composable fun CurveKey(label: String, forecast: String, simulated: Boolean) {
                val tone = if (simulated) ink else colors.onSurfaceVariant
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    androidx.compose.foundation.Canvas(Modifier.size(24.dp, 10.dp)) {
                        drawLine(tone, androidx.compose.ui.geometry.Offset(0f, center.y),
                            androidx.compose.ui.geometry.Offset(size.width, center.y), 2.dp.toPx(),
                            pathEffect = if (simulated) null else androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                                floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        Text(forecast, style = MaterialTheme.typography.titleSmall, color = tone)
                    }
                }
            }
            CurveKey("Plano atual", eta(base.months, account.monthlyCents == 0L), false)
            CurveKey("Simulado", eta(scenario.months, amount == 0L && (rate == 0L || balance.savedCents + extra == 0L)), true)
            if (scenario.months != null && base.months != null) {
                val delta = scenario.months - base.months
                val interval = if (kotlin.math.abs(delta) == 1) "1 mês" else "${kotlin.math.abs(delta)} meses"
                StatusMark(when {
                    delta == 0 -> "Mesmo prazo"
                    delta > 0 -> "$interval depois"
                    else -> "$interval antes"
                })
            }
        }
        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(100.dp).background(colors.background, RoundedCornerShape(14.dp)).padding(16.dp)) {
            val span = maxOf(1, scenario.points.lastIndex, base.points.lastIndex)
            listOf(base, scenario).forEachIndexed { index, curve ->
                val path = androidx.compose.ui.graphics.Path()
                curve.points.forEachIndexed { i, value ->
                    val x = size.width * i / span
                    val y = size.height * (1f - value)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, if (index == 0) colors.onSurfaceVariant else ink,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = if (index == 0) 1.8.dp.toPx() else 2.5.dp.toPx(),
                        pathEffect = if (index == 0) androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                            floatArrayOf(4.dp.toPx(), 4.dp.toPx())) else null))
            }
        }
        GoalSlider("Aporte mensal", amount, 2500, maxOf(150000, account.monthlyCents), formatMoney(amount)) { amount = it }
        GoalSlider("Aporte extra hoje", extra, 5000, 250000, formatMoney(extra)) { extra = it }
        GoalSlider("Rendimento est. (a.a.)", rate, 1, 36, "${rate / 2}${if (rate % 2 == 0L) "" else ",5"}%") { rate = it }
        ReadingNote("Só o aporte mensal segue para revisão. O extra e o rendimento são hipóteses.")
        androidx.compose.material3.Button(onClick = { review(amount) }, modifier = Modifier.fillMaxWidth()) {
            Text("Revisar ${formatMoney(amount)}/mês")
        }
        if (extra != 0L || rate != 0L || amount != account.monthlyCents) {
            ContextAction(modifier = Modifier.fillMaxWidth(), onClick = {
                amount = account.monthlyCents
                extra = 0L
                rate = 0L
            }) { Text("Restaurar plano atual") }
        }
    }
}

@Composable
private fun GoalSlider(label: String, value: Long, step: Long, limit: Long, display: String, change: (Long) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            androidx.compose.material3.FilledTonalIconButton(onClick = { change((value - step).coerceAtLeast(0)) },
                modifier = Modifier.size(48.dp).semantics { contentDescription = "Diminuir $label" },
                enabled = value > 0) { Text("−") }
            Text(display, Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                style = MaterialTheme.typography.titleSmall)
            androidx.compose.material3.FilledTonalIconButton(onClick = { change((value + step).coerceAtMost(limit)) },
                modifier = Modifier.size(48.dp).semantics { contentDescription = "Aumentar $label" },
                enabled = value < limit) { Text("+") }
        }
        ReferenceRange(value = value.toFloat(), tint = roleColor(ColorRole.GOAL, androidx.compose.ui.graphics.Color(0xFFAABEFF)), onValueChange = {
            change(if (it >= limit.toFloat()) limit else (Math.round(it.toDouble() / step) * step).coerceIn(0L, limit))
        }, valueRange = 0f..limit.toFloat())
    }
}

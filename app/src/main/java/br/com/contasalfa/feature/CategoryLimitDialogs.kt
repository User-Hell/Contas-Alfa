package br.com.contasalfa.feature

import br.com.contasalfa.app.ArcanumLineIcons
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.*

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import br.com.contasalfa.finance.limitUsageRatio
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.contasalfa.data.limitCategoryKey
import br.com.contasalfa.finance.nextCategoryLimit
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.com.contasalfa.data.CategoryLimit
import br.com.contasalfa.data.CategoryLimitChange
import br.com.contasalfa.finance.ScheduledCategoryLimit
import kotlinx.coroutines.flow.Flow
import br.com.contasalfa.data.LimitIcon
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.defaultLimitIcon
import br.com.contasalfa.data.isUncategorized
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.categorySpending
import br.com.contasalfa.finance.CategoryLimitAllocation
import br.com.contasalfa.finance.parseMoney

internal data class LimitTemplate(val name: String, val cents: Long, val icon: LimitIcon)

internal val limitTemplates = listOf(
    LimitTemplate("Mercado e alimentação", 40_000, LimitIcon.GROCERIES),
    LimitTemplate("Restaurantes e delivery", 20_000, LimitIcon.DELIVERY),
    LimitTemplate("Transporte", 20_000, LimitIcon.TRANSPORT),
    LimitTemplate("Lazer e compras", 10_000, LimitIcon.LEISURE),
    LimitTemplate("Saúde e imprevistos", 10_000, LimitIcon.HEALTH),
)

@Composable
internal fun LimitSuggestions(
    limits: List<CategoryLimit>,
    busy: Boolean,
    error: String?,
    onClose: () -> Unit,
    onSave: (CategoryLimitChange, () -> Unit) -> Unit,
    transactions: List<TransactionEntity>,
    scheduledLimits: Flow<Map<String, ScheduledCategoryLimit>>? = null,
) {
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var hidden by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val template = limitTemplates.firstOrNull { it.name == editing }
    if (template != null) {
        LimitEditor(
            limits = limits, busy = busy, error = error, onClose = { editing = null },
            transactions = transactions, scheduledLimits = scheduledLimits,
            suggestedName = template.name, suggestedCents = template.cents, suggestedIcon = template.icon,
            onDiscard = {
                hidden = ArrayList(hidden + template.name)
                editing = null
            },
            onSave = { change, finished ->
                onSave(change) {
                    hidden = ArrayList(hidden + template.name)
                    finished()
                }
            },
        )
        return
    }

    val available = limitTemplates.filter { item ->
        item.name !in hidden && limits.none { it.name.equals(item.name, ignoreCase = true) }
    }
    ArcanumSheet(
        onDismissRequest = onClose,
        title = { Text("Sugestões de categorias") },
        text = {
            if (available.isEmpty()) ArcanumEmptyMessage("Você já revisou as sugestões.")
            else SectionLabel("Para revisar", available.size)
            available.forEach { item ->
                Surface(onClick = { editing = item.name }, enabled = !busy, shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        LimitGlyph(item.icon)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(item.name, style = MaterialTheme.typography.titleSmall)
                            Text(formatMoney(item.cents), style = MaterialTheme.typography.bodyMedium)
                            Text("Revisar", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        Icon(br.com.contasalfa.app.ArcanumLineIcons.Edit, null)
                    }
                }
            }
        },
        confirmButton = { SheetButton(onClick = onClose) { Text("Concluir") } },
    )
}

internal class LimitRegistrationAccess(
    val create: (CategoryLimitChange, () -> Unit) -> Unit,
    val undo: (CategoryLimitChange, () -> Unit) -> Unit,
    val rules: Flow<br.com.contasalfa.data.RegistrationRules>,
    val week: Flow<List<TransactionEntity>>,
    val weekly: (String, Long?, Long?, () -> Unit) -> Unit,
)

@Composable
internal fun LimitEditor(
    limits: List<CategoryLimit>,
    busy: Boolean,
    error: String?,
    onClose: () -> Unit,
    onSave: (CategoryLimitChange, () -> Unit) -> Unit,
    current: CategoryLimit? = null,
    categories: List<String> = emptyList(),
    suggestedName: String = "",
    suggestedCents: Long? = null,
    suggestedIcon: LimitIcon = LimitIcon.GENERAL,
    onDiscard: (() -> Unit)? = null,
    transactions: List<TransactionEntity>,
    scheduledLimits: Flow<Map<String, ScheduledCategoryLimit>>? = null,
    registration: LimitRegistrationAccess? = null,
) {
    var entered by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var advanced by rememberSaveable { mutableStateOf(false) }
    if (current == null && registration != null && !advanced) {
        val used = limits.map { it.name.lowercase() }.toSet()
        val rules by registration.rules.collectAsStateWithLifecycle(br.com.contasalfa.data.RegistrationRules())
        val week by registration.week.collectAsStateWithLifecycle(emptyList())
        val choices = (listOf(suggestedName) + categories + limits.map { it.name } +
            rules.weeklyLimits.values.map { it.name } + limitTemplates.map { it.name })
            .filterNot(::isUncategorized).distinctBy(::limitCategoryKey)
        var savedName by rememberSaveable { mutableStateOf<String?>(null) }
        var savedCents by rememberSaveable { mutableStateOf(0L) }
        var recurringRegistration by rememberSaveable { mutableStateOf(false) }
        var registeredWeekly by rememberSaveable { mutableStateOf(false) }
        var previousWeekly by rememberSaveable { mutableStateOf<Long?>(null) }
        val offered = (choices + listOfNotNull(savedName)).distinctBy { it.lowercase() }
        val weeklyOption = RegistrationChoice("weekly", "Semanal", ArcanumLineIcons.Calendar,
            detail = "De segunda a domingo")
        fun periodTitle(key: String) = when (key) {
            "weekly" -> "Semanal"
            "monthly" -> "Mensal · recorrente"
            else -> "Mensal · só neste mês"
        }
        RegistrationWizard(
            title = "Novo limite",
            steps = listOf(
                RegistrationStep("Categoria", "Para qual categoria?", RegistrationInput.Choice,
                    options = offered.map { name -> RegistrationChoice(name, name,
                        br.com.contasalfa.app.ArcanumLineIcons.category(defaultLimitIcon(name)),
                        detail = if (name.lowercase() in used) "Mensal definido · opção semanal" else null) }),
                RegistrationStep("Valor", "Qual o limite?", RegistrationInput.Money),
                RegistrationStep("Período", "Por quanto tempo vale?", RegistrationInput.Choice,
                    contextualOptions = { answers ->
                        if (answers[0].lowercase() in used && (registeredWeekly || savedName != answers[0])) listOf(weeklyOption)
                        else listOf(RegistrationChoice("one", "Mensal · só neste mês", ArcanumLineIcons.Gauge,
                            detail = "Sem repetição"),
                            RegistrationChoice("monthly", "Mensal · recorrente", ArcanumLineIcons.Repeat,
                                detail = "Também nos meses seguintes"), weeklyOption)
                    }),
            ),
            initial = listOf(suggestedName, suggestedCents?.toString().orEmpty(), ""),
            busy = busy, error = error, close = onClose,
            onAlternativeDraft = { entered = ArrayList(it) },
            alternative = "Categoria e opções avançadas" to { advanced = true },
            preview = { step, values ->
                if (step == 0 && values[0].isNotBlank() && values[1].toLongOrNull() != null) {
                    MovementPanel("Rascunho", ArcanumLineIcons.Gauge,
                        listOf("Categoria" to values[0]), "Valor informado" to formatMoney(values[1].toLong()))
                }
                if (step == 1) {
                    MovementPanel(values[0], ArcanumLineIcons.category(defaultLimitIcon(values[0])),
                        listOf("Gasto na semana" to formatMoney(categorySpending(week, values[0]).cents)),
                        "Gasto no mês" to formatMoney(categorySpending(transactions, values[0]).cents))
                }
                if (step == 2 && values[0].lowercase() in used) {
                    ReadingNote("Já existe um limite mensal para esta categoria. O semanal é independente.")
                }
            },
            reviewPanel = review@{ values ->
                val cents = values[1].toLongOrNull()
                if (cents == null) {
                    ReadingNote("Complete o valor antes de salvar.", warning = true)
                    return@review
                }
                val weekly = values[2] == "weekly"
                val spent = categorySpending(if (weekly) week else transactions, values[0]).cents
                val remaining = cents - spent
                MovementPanel(values[0], ArcanumLineIcons.category(defaultLimitIcon(values[0])),
                    listOf("Período" to periodTitle(values[2]), "Utilizado" to formatMoney(spent)),
                    "Novo limite" to formatMoney(cents))
                ReadingNote(if (remaining >= 0) "Restam ${formatMoney(remaining)} do limite"
                    else "Gastos atuais excedem o limite em ${formatMoney(-remaining)}", warning = remaining < 0)
            },
            receiptPanel = { values ->
                MovementPanel(values[0], ArcanumLineIcons.category(defaultLimitIcon(values[0])),
                    listOf("Período" to periodTitle(values[2])), "Limite registrado" to formatMoney(values[1].toLong()))
            },
            save = { values, done ->
                val change = CategoryLimitChange(null, values[0], values[1].toLong(),
                    defaultLimitIcon(values[0]), recurring = values[2] == "monthly")
                val weekly = values[2] == "weekly"
                val previous = rules.weeklyLimits[limitCategoryKey(change.name)]?.cents
                val complete = {
                    savedName = change.name
                    savedCents = checkNotNull(change.cents)
                    recurringRegistration = change.recurring
                    registeredWeekly = weekly
                    previousWeekly = previous
                    done()
                }
                if (weekly) registration.weekly(change.name, previous, change.cents, complete)
                else registration.create(change, complete)
            },
            undo = { done ->
                savedName?.let { name ->
                    val complete = { savedName = null; done() }
                    if (registeredWeekly) registration.weekly(name, savedCents, previousWeekly, complete)
                    else registration.undo(CategoryLimitChange(null, name, savedCents, defaultLimitIcon(name), recurringRegistration), complete)
                }
            },
        )
        return
    }
    var name by rememberSaveable { mutableStateOf(current?.name ?: entered.firstOrNull() ?: suggestedName) }
    var amount by rememberSaveable { mutableStateOf((current?.baseCents ?: if (entered.isEmpty()) suggestedCents else entered.getOrNull(1)?.toLongOrNull())?.let(::moneyInput).orEmpty()) }
    var iconName by rememberSaveable { mutableStateOf((current?.symbol ?: entered.firstOrNull()?.takeIf { it.isNotBlank() && it != suggestedName }?.let { defaultLimitIcon(it) } ?: suggestedIcon).name) }
    var confirmingRemoval by rememberSaveable { mutableStateOf(false) }
    var recurring by rememberSaveable { mutableStateOf(current?.recurring == true) }
    var carry by rememberSaveable { mutableStateOf(current?.carry == true) }
    val icon = LimitIcon.valueOf(iconName)
    val value = parseMoney(amount)?.takeIf { it > 0 }
    val inherited = if (recurring && carry && current?.carry == true) current.cents - current.baseCents else 0L
    val allocation = value?.let { CategoryLimitAllocation(it, inherited) }
    val scheduled = scheduledLimits?.collectAsStateWithLifecycle(initialValue = null)?.value
    val spending = remember(transactions, name, current?.name) {
        val category = current?.name ?: name.trim()
        categorySpending(transactions, category).cents
    }
    val duplicate = limits.any { it.name != current?.name && it.name.equals(name.trim(), ignoreCase = true) }
    ArcanumSheet(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text(if (current == null) "Novo limite" else "Editar limite") },
        text = {
            Column(Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AlfaField(name, { name = it }, label = { Text("Categoria") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !busy && current?.recurring != true)
                if (current == null && categories.isNotEmpty()) {
                    val suggestions = categories.filterNot(::isUncategorized).distinctBy(::limitCategoryKey).take(8)
                    if (suggestions.isNotEmpty()) {
                        FlowRow(Modifier.fillMaxWidth().testTag("limit-suggestions"),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            suggestions.forEach { category ->
                                val selected = limitCategoryKey(name) == limitCategoryKey(category)
                                FilterChip(selected = selected, onClick = {
                                    name = category
                                    iconName = defaultLimitIcon(category).name
                                }, modifier = Modifier.heightIn(min = 48.dp),
                                    label = { Text(category) }, enabled = !busy)
                            }
                        }
                    }
                }
                val colors = MaterialTheme.colorScheme
                current?.month?.let { Text(monthLabel(java.time.YearMonth.parse(it)), style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant) }
                suggestedCents?.let { ReadingNote("Sugestão inicial de " + formatMoney(it) + ". Ajuste antes de usar.") }
                FormLabel("Limite mensal", br.com.contasalfa.app.ArcanumLineIcons.Gauge)
                BasicTextField(
                    value = amount,
                    onValueChange = { raw ->
                        val normalized = raw.replace('.', ',')
                        if (normalized.matches(Regex("""\d{0,9}(,\d{0,2})?"""))) amount = normalized
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        .background(colors.surfaceContainerHigh, MaterialTheme.shapes.medium)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .semantics { contentDescription = "Limite mensal" },
                    enabled = !busy,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = MaterialTheme.typography.titleLarge.copy(
                        textAlign = TextAlign.Center, color = colors.onSurface),
                    cursorBrush = SolidColor(colors.primary),
                    decorationBox = { field ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("R$", style = MaterialTheme.typography.titleMedium)
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                if (amount.isBlank()) Text("0,00", style = MaterialTheme.typography.titleLarge,
                                    color = colors.onSurfaceVariant)
                                field()
                            }
                        }
                    },
                )

                val excess = allocation != null && spending > allocation.effectiveCents
                Surface(shape = MaterialTheme.shapes.large,
                    color = if (excess) colors.errorContainer else colors.surfaceContainer) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!isUncategorized(name.trim()) && allocation != null) {
                            val ratio = limitUsageRatio(spending, allocation.effectiveCents)
                            val remaining = allocation.effectiveCents - spending
                            Text(name.trim(), style = MaterialTheme.typography.titleSmall)
                            LinearProgressIndicator(progress = { ratio.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(),
                                color = if (excess) colors.error else colors.primary)
                            Text("${(ratio * 100).toInt()}% utilizado", style = MaterialTheme.typography.labelMedium)
                            Text(if (excess) "Excedido: ${formatMoney(-remaining)}"
                                else "Restante: ${formatMoney(remaining)}", style = MaterialTheme.typography.titleSmall)
                            Text("Limite: ${formatMoney(allocation.effectiveCents)}", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    var choosingIcon by rememberSaveable { mutableStateOf(false) }
                    FormLabel("Ícone", ArcanumLineIcons.category(icon))
                    ArcanumActionRow(if (choosingIcon) "Fechar opções" else icon.label,
                        { choosingIcon = !choosingIcon }, Modifier.testTag("limit-icon-selector"), !busy)
                    if (choosingIcon) FlowRow(Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LimitIcon.entries.forEach { option ->
                            FilterChip(selected = option == icon, onClick = {
                                iconName = option.name
                                choosingIcon = false
                            }, modifier = Modifier.heightIn(min = 48.dp).testTag("limit-icon-${option.name}"),
                                label = { Text(option.label) }, leadingIcon = { LimitGlyph(option) }, enabled = !busy)
                        }
                    }
                }
                LimitOption("Neste mês e nos próximos", recurring, !busy && current?.recurring != true) { recurring = it }
                if (recurring) LimitOption("Acumular sobra do limite", carry, !busy) { carry = it }
                if (current != null && current.cents > current.baseCents) {
                    Text("Base ${formatMoney(current.baseCents)} · acumulado ${formatMoney(current.cents - current.baseCents)}")
                }
                if (recurring && allocation != null && (scheduledLimits == null || scheduled != null)) {
                    val future = scheduled?.get(limitCategoryKey(name))
                    val next = nextCategoryLimit(allocation, spending, carry, future)
                    Text(
                        if (next == null) "Limite do próximo mês: regra encerrada"
                        else "Estimativa para o próximo mês: ${formatMoney(next.effectiveCents)}",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Text(
                        if (future == null) "Considera os gastos registrados e a continuidade desta regra."
                        else "Considera os gastos registrados e a configuração do próximo mês.",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                if (duplicate) Text("Já existe um limite com esse nome no mês.", color = MaterialTheme.colorScheme.error)
                else error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (current != null) ContextAction(modifier = Modifier.fillMaxWidth(), enabled = !busy,
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = colors.errorContainer,
                        contentColor = colors.onErrorContainer), onClick = {
                    confirmingRemoval = true
                }) { Text("Remover limite") }
                if (onDiscard != null) ContextAction(onClick = onDiscard, enabled = !busy) { Text("Descartar sugestão") }
            }
        },
        confirmButton = {
            SheetButton(enabled = !busy && value != null && !isUncategorized(name.trim()) && !duplicate, onClick = {
                onSave(CategoryLimitChange(current?.name, name, checkNotNull(value), icon, recurring, recurring && carry), onClose)
            }) { Text(if (suggestedCents == null) "Salvar" else "Usar limite") }
        },
        dismissButton = { ContextAction(modifier = Modifier.fillMaxWidth(), onClick = onClose, enabled = !busy) { Text("Cancelar") } },
    )
    if (confirmingRemoval && current != null) {
        LimitRemoval(current, busy, error, { confirmingRemoval = false }) {
            confirmingRemoval = false
            onSave(CategoryLimitChange(current.name, current.name, null, icon, current.recurring), onClose)
        }
    }

}

@Composable
private fun LimitOption(label: String, checked: Boolean, enabled: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(checked, enabled, Role.Switch, onValueChange = change).heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked, null, enabled = enabled)
    }
}

@Composable
internal fun LimitRemoval(limit: CategoryLimit, busy: Boolean, error: String?, close: () -> Unit, remove: () -> Unit) {
    ArcanumSheet(onDismissRequest = { if (!busy) close() }, title = { Text("Remover limite?") },
        text = {
            MovementPanel(limit.name, br.com.contasalfa.app.ArcanumLineIcons.Gauge,
                listOf("Competência" to monthLabel(java.time.YearMonth.parse(limit.month)),
                    "Frequência" to if (limit.recurring) "Recorrente" else "Só neste mês"),
                "Limite atual" to formatMoney(limit.cents))
            ReadingNote(if (limit.recurring) "A regra será encerrada neste mês. Os meses anteriores e os lançamentos serão preservados."
                else "O limite deste mês será removido. Seus lançamentos serão preservados.", warning = true)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        },
        confirmButton = { SheetButton(enabled = !busy, destructive = true, onClick = remove) { Text("Remover") } },
        dismissButton = { ContextAction(enabled = !busy, onClick = close) { Text("Cancelar") } })
}

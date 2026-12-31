package br.com.contasalfa.feature

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import br.com.contasalfa.finance.limitUsageRatio
import androidx.compose.foundation.verticalScroll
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
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                if (available.isEmpty()) Text("Você já revisou as sugestões.")
                else ReadingNote("Toque numa categoria para rever o nome, o ícone e o valor antes de usar.")
                available.forEach { item ->
                    ListItem(
                        headlineContent = { Text(item.name) },
                        supportingContent = { Text(formatMoney(item.cents)) },
                        leadingContent = { LimitGlyph(item.icon) },
                        trailingContent = {
                            ContextAction(onClick = { editing = item.name }, enabled = !busy) { Text("Revisar") }
                        },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                    )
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
        RegistrationWizard(
            title = "Novo limite",
            steps = listOf(
                RegistrationStep("Categoria", "Para qual categoria?", RegistrationInput.Choice,
                    options = offered.map { name -> RegistrationChoice(name, name,
                        br.com.contasalfa.app.ArcanumLineIcons.category(defaultLimitIcon(name))) }),
                RegistrationStep("Valor", "Qual o limite?", RegistrationInput.Money),
                RegistrationStep("Período", "Por quanto tempo vale?", RegistrationInput.Choice,
                    hint = "A semana começa na segunda e termina no domingo.",
                    contextualOptions = { answers ->
                        if (answers[0].lowercase() in used && registeredWeekly) listOf(RegistrationChoice("weekly", "Semanal"))
                        else if (answers[0].lowercase() in used && savedName != answers[0]) listOf(RegistrationChoice("weekly", "Semanal"))
                        else listOf(RegistrationChoice("one", "Mensal · só neste mês"),
                            RegistrationChoice("monthly", "Mensal · recorrente"), RegistrationChoice("weekly", "Semanal"))
                    }),
            ),
            initial = listOf(suggestedName, suggestedCents?.toString().orEmpty(), ""),
            busy = busy, error = error, close = onClose,
            onAlternativeDraft = { entered = ArrayList(it) },
            alternative = "Categoria e opções avançadas" to { advanced = true },
            impact = { values ->
                values[1].toLongOrNull()?.let { cents ->
                    val remaining = cents - categorySpending(if (values[2] == "weekly") week else transactions, values[0]).cents
                    if (remaining >= 0) "Restam ${formatMoney(remaining)} do limite"
                    else "Gastos atuais excedem o limite em ${formatMoney(-remaining)}"
                }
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
    var iconName by rememberSaveable { mutableStateOf((current?.symbol ?: suggestedIcon).name) }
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
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AlfaField(name, { name = it }, label = { Text("Categoria") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !busy && current?.recurring != true)
                if (current == null && categories.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        categories.filterNot(::isUncategorized).take(8).forEach { category ->
                            AssistChip(onClick = { name = category; iconName = defaultLimitIcon(category).name },
                                label = { Text(category) }, enabled = !busy)
                        }
                    }
                }
                val colors = MaterialTheme.colorScheme
                Text("Limite mensal", style = MaterialTheme.typography.labelLarge)
                BasicTextField(
                    value = amount,
                    onValueChange = { raw ->
                        val normalized = raw.replace('.', ',')
                        if (normalized.matches(Regex("""\d{0,9}(,\d{0,2})?"""))) amount = normalized
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        .semantics { contentDescription = "Limite mensal" },
                    enabled = !busy,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = MaterialTheme.typography.headlineMedium.copy(
                        textAlign = TextAlign.Center, color = colors.onSurface),
                    cursorBrush = SolidColor(colors.primary),
                    decorationBox = { field ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("R$", style = MaterialTheme.typography.titleMedium)
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                if (amount.isBlank()) Text("0,00", style = MaterialTheme.typography.headlineMedium,
                                    color = colors.onSurfaceVariant)
                                field()
                            }
                        }
                    },
                )
                current?.month?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
                val excess = allocation != null && spending > allocation.effectiveCents
                Surface(shape = MaterialTheme.shapes.large,
                    color = if (excess) colors.errorContainer else colors.surfaceContainer) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!isUncategorized(name.trim()) && allocation != null) {
                            val ratio = limitUsageRatio(spending, allocation.effectiveCents)
                            val remaining = allocation.effectiveCents - spending
                            Row(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(Modifier.size(60.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(progress = { ratio.coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxSize(),
                                        color = if (excess) colors.error else colors.primary)
                                    Text("${(ratio * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                                }
                                Column {
                                    Text(name.trim(), style = MaterialTheme.typography.titleSmall)
                                    Text(if (excess) "Excedido: ${formatMoney(-remaining)}"
                                        else "Restante: ${formatMoney(remaining)}")
                                    Text("Limite: ${formatMoney(allocation.effectiveCents)}",
                                        style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        Text("Ícone", style = MaterialTheme.typography.labelLarge)
                        Row(Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LimitIcon.entries.forEach { option ->
                                FilterChip(selected = option == icon, onClick = { iconName = option.name },
                                    label = { Text(option.label) }, leadingIcon = { LimitGlyph(option) }, enabled = !busy)
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Neste mês e nos próximos", Modifier.weight(1f))
                    Switch(recurring, { recurring = it }, enabled = !busy && current?.recurring != true)
                }
                if (recurring) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Acumular sobra do limite", Modifier.weight(1f))
                    Switch(carry, { carry = it }, enabled = !busy)
                }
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
                if (current != null) ContextAction(enabled = !busy, onClick = {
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
        dismissButton = { ContextAction(onClick = onClose, enabled = !busy) { Text("Cancelar") } },
    )
    if (confirmingRemoval && current != null) {
        AlertDialog(
            onDismissRequest = { if (!busy) confirmingRemoval = false },
            title = { Text("Remover limite?") },
            text = {
                Text(if (current.recurring) "A regra será encerrada neste mês. Os meses anteriores serão preservados."
                    else "O limite deste mês será removido. Seus lançamentos serão preservados.")
            },
            confirmButton = {
                ContextAction(enabled = !busy, onClick = {
                    confirmingRemoval = false
                    onSave(CategoryLimitChange(current.name, current.name, null, icon, current.recurring), onClose)
                }) { Text("Remover") }
            },
            dismissButton = {
                ContextAction(onClick = { confirmingRemoval = false }) { Text("Cancelar") }
            },
        )
    }

}

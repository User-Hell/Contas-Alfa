package br.com.contasalfa.feature

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.com.contasalfa.data.CategoryLimit
import br.com.contasalfa.data.CategoryLimitChange
import br.com.contasalfa.data.LimitIcon
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.defaultLimitIcon
import br.com.contasalfa.data.isUncategorized
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.categorySpending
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
) {
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var hidden by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val template = limitTemplates.firstOrNull { it.name == editing }
    if (template != null) {
        LimitEditor(
            limits = limits, busy = busy, error = error, onClose = { editing = null },
            transactions = transactions,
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
                else Text("Toque numa categoria para rever o nome, o ícone e o valor antes de usar.")
                available.forEach { item ->
                    ListItem(
                        headlineContent = { Text(item.name) },
                        supportingContent = { Text(formatMoney(item.cents)) },
                        leadingContent = { LimitGlyph(item.icon) },
                        trailingContent = {
                            TextButton(onClick = { editing = item.name }, enabled = !busy) { Text("Revisar") }
                        },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                    )
                }
            }
        },
        confirmButton = { SheetButton(onClick = onClose) { Text("Concluir") } },
    )
}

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
) {
    var name by rememberSaveable { mutableStateOf(current?.name ?: suggestedName) }
    var amount by rememberSaveable { mutableStateOf((current?.cents ?: suggestedCents)?.let(::moneyInput).orEmpty()) }
    var iconName by rememberSaveable { mutableStateOf((current?.symbol ?: suggestedIcon).name) }
    val icon = LimitIcon.valueOf(iconName)
    val value = parseMoney(amount)?.takeIf { it > 0 }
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
                    modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !busy)
                if (current == null && categories.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        categories.filterNot(::isUncategorized).take(8).forEach { category ->
                            AssistChip(onClick = { name = category; iconName = defaultLimitIcon(category).name },
                                label = { Text(category) }, enabled = !busy)
                        }
                    }
                }
                SheetMoneyField(amount, { amount = it }, "Limite mensal", !busy)
                if (!isUncategorized(name.trim()) && value != null) {
                    ArcanumPanel(MaterialTheme.colorScheme.primary) {
                        LimitRow(name.trim(), spending, value, expandable = false, icon = icon)
                    }
                }
                Text("Ícone", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LimitIcon.entries.forEach { option ->
                        FilterChip(selected = option == icon, onClick = { iconName = option.name },
                            label = { Text(option.label) }, leadingIcon = { LimitGlyph(option) }, enabled = !busy)
                    }
                }
                if (duplicate) Text("Já existe um limite com esse nome no mês.", color = MaterialTheme.colorScheme.error)
                else error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (current != null) TextButton(enabled = !busy, onClick = {
                    onSave(CategoryLimitChange(current.name, current.name, null, icon), onClose)
                }) { Text("Remover limite") }
                if (onDiscard != null) TextButton(onClick = onDiscard, enabled = !busy) { Text("Descartar sugestão") }
            }
        },
        confirmButton = {
            SheetButton(enabled = !busy && value != null && !isUncategorized(name.trim()) && !duplicate, onClick = {
                onSave(CategoryLimitChange(current?.name, name, checkNotNull(value), icon), onClose)
            }) { Text(if (suggestedCents == null) "Salvar" else "Usar limite") }
        },
        dismissButton = { TextButton(onClick = onClose, enabled = !busy) { Text("Cancelar") } },
    )
}

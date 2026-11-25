package br.com.contasalfa.feature

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.List
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.contasalfa.app.AlfaTokens
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.data.LimitIcon
import br.com.contasalfa.data.isUncategorized
import br.com.contasalfa.data.TransactionType
import br.com.contasalfa.finance.MonthlySummary
import br.com.contasalfa.finance.formatMoney
import java.time.YearMonth

@Composable
internal fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = AlfaTokens.Card,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
    }
}

@Composable
internal fun SectionHeading(title: String, icon: ImageVector, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, null, Modifier.size(19.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (action != null) TextButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 2.dp)) {
            Text(action, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Icon(Icons.Default.KeyboardArrowRight, null, Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
internal fun MonthPill(month: YearMonth, change: (YearMonth) -> Unit) {
    Surface(shape = AlfaTokens.Pill, color = MaterialTheme.colorScheme.surface) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { change(month.minusMonths(1)) }) {
                Icon(Icons.Default.KeyboardArrowLeft, "Mês anterior")
            }
            val monthName = monthLabel(month)
            val label = if (month.year == YearMonth.now().year) monthName.substringBefore(" de ") else monthName
            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            IconButton(onClick = { change(month.plusMonths(1)) }) {
                Icon(Icons.Default.KeyboardArrowRight, "Próximo mês")
            }
        }
    }
}

@Composable
internal fun OverviewLine(label: String, subtitle: String, amount: String, total: Boolean = false) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, fontWeight = FontWeight.Bold,
                style = if (total) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium)
            if (subtitle.isNotEmpty()) Text(subtitle, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(amount, fontWeight = FontWeight.Bold,
            style = if (total) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge)
    }
}

internal fun categoryExpenses(transactions: List<TransactionEntity>, name: String) =
    transactions.filter { entry ->
        val categoryMatches = if (isUncategorized(name)) isUncategorized(entry.category)
            else entry.category.equals(name, ignoreCase = true)
        entry.type == TransactionType.EXPENSE && entry.creditGroup == null && categoryMatches
    }

@Composable
internal fun LimitRow(name: String, used: Long, limit: Long?, transactions: List<TransactionEntity> = emptyList(),
    onEdit: ((Long) -> Unit)? = null, expandable: Boolean = true, icon: LimitIcon = LimitIcon.GENERAL,
    onConfigure: (() -> Unit)? = null) {
    var open by rememberSaveable(name) { mutableStateOf(false) }
    val ratio = limit?.let { (used.toDouble() / it.coerceAtLeast(1)).toFloat() } ?: 0f
    val progress by animateFloatAsState(ratio.coerceIn(0f, 1f), tween(320), label = name)
    val turn by animateFloatAsState(if (open) 180f else 0f, tween(180), label = "Detalhes")
    val tint = if (ratio > 1f && expandable) MaterialTheme.colorScheme.error
        else if (expandable) MaterialTheme.colorScheme.primary else AlfaTokens.Income
    Column {
        Row(Modifier.fillMaxWidth().clip(AlfaTokens.Card)
            .clickable(enabled = expandable || onConfigure != null) {
                if (onConfigure != null) onConfigure() else open = !open
            }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(shape = AlfaTokens.Pill, color = MaterialTheme.colorScheme.background) {
                Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                    LimitGlyph(icon)
                }
            }
            BoxWithConstraints(Modifier.weight(1f)) {
                val inline = onConfigure == null && maxWidth >= 228.dp &&
                    LocalDensity.current.fontScale <= 1.15f && used < 100_000_000 && (limit ?: 0L) < 100_000_000
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (inline) {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LimitName(name, Modifier.weight(1f))
                            LimitAmounts(used, limit)
                        }
                    } else {
                        LimitName(name)
                        if (onConfigure != null) {
                            Text(if (used == 0L) "Definir limite" else "${formatMoney(used)} gastos · Definir limite",
                                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else LimitAmounts(used, limit)
                    }
                    if (limit != null) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(5.dp),
                        color = tint, trackColor = MaterialTheme.colorScheme.outlineVariant, strokeCap = StrokeCap.Round)
                }
            }
            if (onConfigure != null) {
                Icon(Icons.Default.KeyboardArrowRight, null, Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            } else if (expandable) {
                Icon(Icons.Default.KeyboardArrowDown, if (open) "Recolher" else "Expandir",
                    Modifier.size(20.dp).rotate(turn), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        AnimatedVisibility(open) {
            Column(Modifier.padding(start = 8.dp, top = 4.dp, bottom = 6.dp)) {
                TransactionList(transactions, onEdit)
            }
        }
    }
}

@Composable
private fun LimitName(name: String, modifier: Modifier = Modifier) {
    Text(name, modifier, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun LimitAmounts(used: Long, limit: Long?) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(formatMoney(used), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        if (limit != null) Text("de ${formatMoney(limit)}", style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun LimitGlyph(icon: LimitIcon) {
    val glyph = when (icon) {
        LimitIcon.GENERAL -> Icons.Outlined.List
        LimitIcon.GROCERIES -> Icons.Outlined.ShoppingCart
        LimitIcon.DELIVERY -> Icons.Outlined.Send
        LimitIcon.TRANSPORT -> Icons.Outlined.Place
        LimitIcon.LEISURE -> Icons.Outlined.Star
        LimitIcon.HEALTH -> Icons.Outlined.FavoriteBorder
    }
    Icon(glyph, null, Modifier.size(19.dp))
}

@Composable
internal fun StatementCard(summary: MonthlySummary, transactions: List<TransactionEntity>,
    onEdit: (Long) -> Unit, onPayment: (Boolean) -> Unit, onHistory: () -> Unit) {
    val total = maxOf(summary.creditCents, summary.expectedCreditCents)
    var expanded by rememberSaveable(summary.month.toString()) { mutableStateOf(false) }
    SectionCard {
        SectionHeading("Cartão do mês", Icons.Default.List, if (expanded) "Fechar" else "Detalhar") {
            expanded = !expanded
        }
        val value = formatMoney(total)
        Row(Modifier.fillMaxWidth().clip(AlfaTokens.Card).clickable { expanded = !expanded },
            verticalAlignment = Alignment.Bottom) {
            Text(value.substringBeforeLast(','), style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold)
            Text("," + value.substringAfterLast(','), style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 4.dp))
        }
        AnimatedVisibility(expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OverviewLine("Compras lançadas", "", formatMoney(summary.creditCents))
                OverviewLine("Não detalhado", "", formatMoney(total - summary.creditCents))
                TransactionList(transactions.filter { it.creditGroup != null }, onEdit)
                Row {
                    if (total > 0) TextButton(onClick = { onPayment(!summary.creditPaid) }) {
                        Text(if (summary.creditPaid) "Reabrir fatura" else "Marcar como paga")
                    }
                    TextButton(onClick = onHistory) { Text("Editar previsão") }
                }
            }
        }
    }
}

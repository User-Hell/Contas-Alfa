package br.com.contasalfa.ui.rebuild

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class SamplePlanValues(val salary: Long, val extra: Long, val fixed: Long,
    val credit: Long, val limits: Long, val savings: Long) {
    val income get() = salary + extra
    val distribution get() = listOf(fixed, credit, limits, savings)
    val total get() = distribution.sum()
}
private val planFixture = SamplePlanValues(250000, 50000, 90000, 48000, 97000, 30000)
private val planNames = listOf("Contas fixas", "Cartões e parcelas", "Limites de gastos", "Dinheiro a guardar")
private val planColors = listOf(Warning, Accent, Expense, Income)
private val planDefault = YearMonth.of(2026, 12)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlanComposition(back: () -> Unit, openLimits: () -> Unit, openGoal: (Boolean) -> Unit, open: (String) -> Unit) {
    var month by remember { mutableStateOf(planDefault) }
    var plans by remember { mutableStateOf(mapOf(planDefault to planFixture,
        planDefault.minusMonths(1) to planFixture.copy(extra = 0))) }
    val stored = plans[month] ?: SamplePlanValues(0, 0, 0, 0, 0, 0)
    var draft by remember { mutableStateOf<SamplePlanValues?>(null) }
    var edit by remember { mutableIntStateOf(-1) }
    var amount by remember { mutableStateOf("") }
    val displayed = draft ?: stored
    androidx.activity.compose.BackHandler(draft != null) { draft = null }
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (draft != null) draft = null else back() }) { Icon(Icons.Default.ArrowBack, "Voltar") }
            Text(if (draft == null) "Planejar" else "Ajustar plano",
                Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            if (draft != null) TextButton(onClick = { draft = stored }) { Text("Restaurar") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { month = month.minusMonths(1) }, enabled = draft == null) {
                Icon(Icons.Default.KeyboardArrowLeft, "Mês anterior")
            }
            Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("pt-BR")))
                .replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium)
            IconButton(onClick = { month = month.plusMonths(1) }, enabled = draft == null) {
                Icon(Icons.Default.KeyboardArrowRight, "Próximo mês")
            }
        }
        PlanSummary(displayed, if (draft == null) ({ draft = stored }) else null)
        if (draft == null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Distribuição do mês", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { draft = stored }) { Text("Ajustar") }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Panel).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)) {
                planNames.forEachIndexed { index, label ->
                    val value = stored.distribution[index]
                    PlanLine(label, money(value))
                    PlanBar(value, stored.income, planColors[index], 28)
                }
            }
            TextButton(onClick = openLimits) { Text("Limites por categoria") }
            Text("Seus objetivos", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(Triple("Impressora 3D", 75000L, 250000L),
                    Triple("Reserva de emergência", 120000L, 500000L),
                    Triple("Viagem", 45000L, 180000L)).forEachIndexed { index, (name, current, target) ->
                    Column(Modifier.width(204.dp).height(126.dp).clip(RoundedCornerShape(18.dp)).background(Panel)
                        .clickable { openGoal(index == 1) }.padding(13.dp), verticalArrangement = Arrangement.SpaceBetween) {
                        Text(if (index == 1) "Reserva" else "Meta", color = Muted, style = MaterialTheme.typography.labelSmall)
                        Text(name, style = MaterialTheme.typography.titleSmall)
                        Text("${money(current)} / ${money(target)}", style = MaterialTheme.typography.bodySmall)
                        PlanBar(current, target, if (index == 1) Income else Accent, 7)
                    }
                }
            }
            Text("Ferramentas", style = MaterialTheme.typography.titleMedium)
            listOf(listOf("Limites" to "Controle por categoria", "Metas" to "Objetivos e aportes"),
                listOf("Simulador" to "Compare possibilidades", "Projeções" to "Horizonte financeiro")).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { (name, description) -> Box(Modifier.weight(1f).clickable { open(name) }) {
                        Plate { Text(name, style = MaterialTheme.typography.titleSmall); Text(description, color = Muted, style = MaterialTheme.typography.labelSmall) }
                    } }
                }
            }
            Plate { RouteRow("Calendário", "Compromissos ›") { open("Calendário") } }
        } else {
            val current = checkNotNull(draft)
            Text("Entradas previstas", style = MaterialTheme.typography.titleMedium)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp)).background(Panel).padding(12.dp)) {
                listOf("Salário" to current.salary, "Trabalho extra" to current.extra).forEachIndexed { index, (name, value) ->
                    if (index > 0) HorizontalDivider(color = Input)
                    Column(Modifier.fillMaxWidth().clickable { amount = units(value); edit = index }.padding(vertical = 10.dp)) {
                        PlanLine(name, money(value), Income)
                        Text(if (index == 0) "05 · Recebido" else "30 · Previsto", color = Muted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Text("Compromissos", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(current.fixed, current.credit).forEachIndexed { index, value ->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Panel).padding(12.dp)) {
                        Text(planNames[index], color = Muted, style = MaterialTheme.typography.labelMedium)
                        Text(money(value), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            Text("Distribuição ajustável", style = MaterialTheme.typography.titleMedium)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp)).background(Panel).padding(12.dp)) {
                listOf(current.limits, current.savings).forEachIndexed { index, value ->
                    Column(Modifier.fillMaxWidth().clickable { amount = units(value); edit = index + 2 }.padding(vertical = 6.dp)) {
                        PlanLine(planNames[index + 2], money(value))
                    }
                    val ceiling = maxOf(1L, current.income, value)
                    Slider(value = (value.toFloat() / ceiling).coerceIn(0f, 1f), onValueChange = {
                        val cents = (it * ceiling).toLong()
                        draft = if (index == 0) current.copy(limits = cents) else current.copy(savings = cents)
                    })
                }
            }
            Button(onClick = { plans = plans + (month to current); draft = null },
                modifier = Modifier.fillMaxWidth()) { Text("Salvar planejamento") }
        }
        Text("Dados demonstrativos", color = Muted, style = MaterialTheme.typography.labelSmall)
    }
    if (edit >= 0) ModalBottomSheet(onDismissRequest = { edit = -1 }, containerColor = Panel) {
        val label = listOf("Salário", "Trabalho extra", "Limites de gastos", "Dinheiro a guardar")[edit]
        val cents = amount.replace(',', '.').toBigDecimalOrNull()?.let {
            runCatching { it.movePointRight(2).longValueExact() }.getOrNull()
        }?.takeIf { it in 0..999_999_999 }
        Column(Modifier.fillMaxWidth().imePadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(label, style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(amount, { amount = it }, Modifier.fillMaxWidth(), prefix = { Text("R$ ") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
            Button(onClick = {
                val current = checkNotNull(draft)
                val value = checkNotNull(cents)
                draft = when (edit) {
                    0 -> current.copy(salary = value)
                    1 -> current.copy(extra = value)
                    2 -> current.copy(limits = value)
                    else -> current.copy(savings = value)
                }
                edit = -1
            }, enabled = cents != null, modifier = Modifier.fillMaxWidth()) { Text("Aplicar valor") }
        }
    }
}

private fun units(value: Long) = java.math.BigDecimal.valueOf(value, 2).toPlainString().replace('.', ',')

@Composable
private fun PlanSummary(values: SamplePlanValues, adjust: (() -> Unit)?) {
    val available = values.income - values.total
    val ratio = if (values.income > 0) values.total.toFloat() / values.income else null
    val tint = if (available < 0) Expense else Income
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Panel).padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)) {
        PlanLine("Planejamento mensal", if (available < 0) "Plano furado" else "No plano", tint)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Disponível para distribuir", color = Muted, style = MaterialTheme.typography.labelMedium)
                Text(money(available), color = tint, style = MaterialTheme.typography.headlineMedium)
                if (adjust != null) TextButton(onClick = adjust) { Text("Ajustar plano") }
            }
            Box(Modifier.size(79.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize().padding(4.dp)) {
                    drawArc(Input, -90f, 360f, false, style = Stroke(7.dp.toPx()))
                    if (ratio != null) drawArc(tint, -90f, ratio.coerceIn(0f, 1f) * 360f, false, style = Stroke(7.dp.toPx()))
                }
                Text(ratio?.let { "${(100 * it).toInt()}%" } ?: "—")
            }
        }
        HorizontalDivider(color = Input)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column { Text("Entradas previstas", color = Muted); Text(money(values.income)) }
            Column(horizontalAlignment = Alignment.End) { Text("Total planejado", color = Muted); Text(money(values.total)) }
        }
    }
}

@Composable
private fun PlanLine(label: String, value: String, color: Color = Ink) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(value, color = color, style = MaterialTheme.typography.labelLarge, softWrap = false)
    }
}

@Composable
private fun PlanBar(value: Long, total: Long, color: Color, height: Int) {
    Box(Modifier.fillMaxWidth().height(height.dp).clip(RoundedCornerShape(height.dp / 2)).background(color.copy(alpha = .16f))) {
        if (total > 0 && value > 0) Box(Modifier.fillMaxHeight().fillMaxWidth((value.toFloat() / total).coerceIn(0f, 1f))
            .clip(RoundedCornerShape(height.dp / 2)).background(color.copy(alpha = .8f)))
    }
}

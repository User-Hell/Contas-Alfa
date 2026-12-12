package br.com.contasalfa.ui.rebuild

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class SampleCard(val name: String, val tint: Color, val limit: Long, val used: Long,
    val ideal: Int, val invoice: Long, val cut: Int, val due: Int, val plans: List<SamplePlan>)
private data class SamplePlan(val name: String, val amount: Long, val paid: Int, val total: Int, val adjustment: Long = 0)
private val sampleCards = listOf(
    SampleCard("Nubank", Color(0xFFC3AEF9), 150000, 90000, 55, 48000, 20, 27,
        listOf(SamplePlan("Notebook", 24000, 2, 5), SamplePlan("Celular", 16000, 3, 4))),
    SampleCard("Inter", Color(0xFFF4C598), 220000, 72000, 40, 32000, 16, 23,
        listOf(SamplePlan("Mesa", 12000, 1, 4), SamplePlan("Monitor", 15000, 2, 4))),
    SampleCard("Cartão principal", Color(0xFF9ED3C6), 300000, 110000, 45, 60000, 12, 19,
        listOf(SamplePlan("Cadeira", 28000, 2, 5), SamplePlan("Curso", 14000, 1, 3))),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WalletComposition(back: () -> Unit) {
    var cards by remember { mutableStateOf(sampleCards) }
    val pager = rememberPagerState { cards.size }
    val card = cards[pager.currentPage]
    var panel by remember { mutableStateOf("") }
    var accountName by remember { mutableStateOf("") }
    var amountInput by remember { mutableStateOf("") }
    var idealInput by remember { mutableStateOf("55") }
    var closingInput by remember { mutableStateOf("20") }
    var dueInput by remember { mutableStateOf("27") }
    var partsInput by remember { mutableIntStateOf(0) }
    var history by remember { mutableStateOf(false) }
    var historyFilter by remember { mutableIntStateOf(0) }
    var historyYear by remember { mutableIntStateOf(2026) }
    var tintIndex by remember { mutableIntStateOf(2) }
    androidx.activity.compose.BackHandler(history) { history = false }
    var month by remember { mutableStateOf(YearMonth.of(2026, 12)) }
    var paid by remember { mutableStateOf(emptySet<Pair<Int, YearMonth>>()) }
    var invoiceSheet by remember { mutableStateOf(false) }
    var planSheet by remember { mutableStateOf<SamplePlan?>(null) }
    val invoiceKey = pager.currentPage to month
    val hasInvoice = month == YearMonth.of(2026, 12)
    val settled = invoiceKey in paid
    val monthLabel = month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("pt-BR")))
        .replaceFirstChar { it.uppercase() }
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (history) history = false else back() }) { Icon(Icons.Default.ArrowBack, "Voltar") }
            Text(if (history) "Histórico de faturas" else "Cartões", Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            if (!history) TextButton(onClick = { accountName = ""; amountInput = ""; panel = "Novo cartão" }) { Text("+") }
        }
        if (history) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { historyYear-- }) { Text("‹") }; Text(historyYear.toString())
                    TextButton(onClick = { historyYear++ }) { Text("›") }
                }
                Plate(card.tint.copy(alpha = .21f)) {
                    Text(card.name, style = MaterialTheme.typography.titleMedium)
                    LineItem("Total pago no ano", money(if (historyYear == 2026 && settled) card.invoice else 0))
                }
                RebuildPills(listOf("Em aberto", "Todas", "Pagas"), historyFilter) { historyFilter = it }
                if (historyYear == 2026 && (historyFilter == 1 || settled == (historyFilter == 2))) {
                    Plate { RouteRow("Dezembro · ${if (settled) "Paga" else "Pendente"}", money(card.invoice)) { invoiceSheet = true } }
                } else Text("Nenhuma fatura neste recorte.", color = Muted)
            }
        } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { month = month.minusMonths(1) }) { Icon(Icons.Default.KeyboardArrowLeft, "Mês anterior") }
            Text(monthLabel, style = MaterialTheme.typography.titleMedium)
            IconButton(onClick = { month = month.plusMonths(1) }) { Icon(Icons.Default.KeyboardArrowRight, "Próximo mês") }
        }
        HorizontalPager(pager, contentPadding = PaddingValues(start = 20.dp, end = 53.dp), pageSpacing = 12.dp) { index ->
            val item = cards[index]
            Column(Modifier.fillMaxWidth().height(144.dp).clip(RoundedCornerShape(22.dp)).background(item.tint).padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween) {
                Text(item.name, color = Night, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Box(Modifier.size(30.dp, 22.dp).clip(RoundedCornerShape(5.dp)).background(Night.copy(alpha = .24f)))
                Text("Limite total · ${money(item.limit)}", color = Night, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
            cards.indices.forEach { index ->
                Box(Modifier.size(if (index == pager.currentPage) 9.dp else 6.dp)
                    .clip(CircleShape).background(if (index == pager.currentPage) Accent else Muted))
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).clip(RoundedCornerShape(22.dp))
            .background(Panel).padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Fatura · $monthLabel", style = MaterialTheme.typography.titleSmall)
                Text(if (!hasInvoice) "Sem fatura" else if (settled) "Paga" else "Pendente",
                    color = if (settled) Income else Muted, style = MaterialTheme.typography.labelMedium)
            }
            Text(if (hasInvoice) money(card.invoice) else "—", style = MaterialTheme.typography.headlineMedium)
            Row(Modifier.fillMaxWidth()) {
                Text("Fechamento · ${card.cut}", Modifier.weight(1f), color = Muted)
                Text("Vencimento · ${card.due}", color = Muted)
            }
            HorizontalDivider(color = Input)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(15.dp)) {
                UsageRing(card)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Utilizado · ${money(card.used)}")
                    Text("Disponível · ${money(card.limit - card.used)}", color = Income)
                }
            }
            Button(onClick = { invoiceSheet = true }, enabled = hasInvoice, modifier = Modifier.fillMaxWidth()) {
                Text("Gerenciar fatura")
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 17.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            TextButton(onClick = { accountName = ""; amountInput = ""; panel = "Nova compra" }) { Text("Nova compra") }
            TextButton(onClick = { panel = "Parcelamentos" }) { Text("Parcelamentos") }
            TextButton(onClick = { history = true }) { Text("Histórico") }
        }
        Text("Parcelamentos ativos", Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.titleMedium)
        card.plans.forEach { plan ->
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).clip(RoundedCornerShape(16.dp))
                .background(Panel).clickable { planSheet = plan }.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(plan.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    Text("${money(plan.amount)}/mês")
                }
                Text("${plan.paid} de ${plan.total} parcelas pagas", color = Muted, style = MaterialTheme.typography.bodySmall)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(plan.total) { index ->
                        Box(Modifier.weight(1f).height(6.dp).clip(CircleShape)
                            .background(if (index < plan.paid) Accent else Input))
                    }
                }
            }
        }
        Text("Dados demonstrativos", Modifier.padding(horizontal = 20.dp),
            color = Muted, style = MaterialTheme.typography.labelSmall)
        }
    }
    if (panel.isNotEmpty()) ModalBottomSheet(onDismissRequest = { panel = "" }, containerColor = Panel) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(panel, style = MaterialTheme.typography.titleLarge)
            if (panel == "Parcelamentos") {
                if (card.plans.isEmpty()) Text("Nenhum parcelamento ativo.")
                card.plans.forEach { item ->
                    RouteRow(item.name, money(item.amount)) { panel = ""; planSheet = item }
                }
            } else {
                val newCard = panel == "Novo cartão"
                val amount = demoCents(amountInput)
                val parts = listOf(1, 3, 6, 12)[partsInput]
                if (newCard) Plate(paletteDark[tintIndex].copy(alpha = .23f)) {
                    Text(accountName.ifBlank { "Nome do cartão" }, style = MaterialTheme.typography.titleLarge)
                    Text("▰", color = paletteDark[tintIndex])
                    Text("Limite total · ${money(amount)}")
                }
                OutlinedTextField(accountName, { accountName = it }, Modifier.fillMaxWidth(),
                    label = { Text(if (newCard) "Nome" else "Descrição") })
                OutlinedTextField(amountInput, { amountInput = it }, Modifier.fillMaxWidth(),
                    label = { Text(if (newCard) "Limite total" else "Valor da compra") }, prefix = { Text("R$ ") })
                if (newCard) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(closingInput, { closingInput = it }, Modifier.weight(1f), label = { Text("Fechamento") })
                        OutlinedTextField(dueInput, { dueInput = it }, Modifier.weight(1f), label = { Text("Vencimento") })
                    }
                    OutlinedTextField(idealInput, { idealInput = it }, Modifier.fillMaxWidth(), label = { Text("Uso ideal (%)") })
                    RebuildPills(paletteNames, tintIndex) { tintIndex = it }
                } else {
                    LineItem("Cartão", card.name)
                    RebuildPills(listOf("À vista", "3×", "6×", "12×"), partsInput) { partsInput = it }
                    if (parts > 1) LineItem("Primeira parcela", money(amount / parts + amount % parts))
                    if (card.used + amount > card.limit) Text("Compra acima do limite demonstrativo.", color = Warning)
                }
                Button(onClick = {
                    if (newCard) cards = cards + SampleCard(accountName.trim(), paletteDark[tintIndex], amount,
                        0, idealInput.toIntOrNull()?.coerceIn(0, 100) ?: 55, 0,
                        closingInput.toIntOrNull()?.coerceIn(1, 31) ?: 20, dueInput.toIntOrNull()?.coerceIn(1, 31) ?: 27, emptyList())
                    else {
                        val item = SamplePlan(accountName.trim(), amount / parts, 0, parts, amount % parts)
                        cards = cards.mapIndexed { index, existing ->
                            if (index != pager.currentPage) existing
                            else existing.copy(used = existing.used + amount,
                                invoice = existing.invoice + item.amount + item.adjustment, plans = existing.plans + item)
                        }
                    }
                    panel = ""
                }, enabled = accountName.isNotBlank() && amount >= (if (newCard) 1L else parts.toLong()),
                    modifier = Modifier.fillMaxWidth()) { Text(if (newCard) "Salvar cartão" else "Registrar compra") }
            }
        }
    }
    if (invoiceSheet) ModalBottomSheet(onDismissRequest = { invoiceSheet = false }, containerColor = Panel) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Gerenciar fatura", style = MaterialTheme.typography.titleLarge)
            Text("${card.name} · $monthLabel", color = Muted)
            Text(money(card.invoice), style = MaterialTheme.typography.headlineMedium)
            card.plans.forEach { Text("${it.name} · ${money(it.amount)}") }
            Button(onClick = { paid = if (settled) paid - invoiceKey else paid + invoiceKey; invoiceSheet = false },
                modifier = Modifier.fillMaxWidth()) { Text(if (settled) "Desfazer pagamento" else "Marcar como paga") }
        }
    }
    planSheet?.let { plan ->
        ModalBottomSheet(onDismissRequest = { planSheet = null }, containerColor = Panel) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(plan.name, style = MaterialTheme.typography.titleLarge)
                Text(card.name, color = Muted)
                repeat(plan.total) { index ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Parcela ${index + 1} · ${if (index < plan.paid) "Paga" else "Em aberto"}")
                        Text(money(plan.amount + if (index == 0) plan.adjustment else 0L))
                    }
                }
            }
        }
    }
}

@Composable
private fun UsageRing(card: SampleCard) {
    val fraction = card.used.toFloat() / card.limit
    Box(Modifier.size(76.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val width = 6.dp.toPx()
            val origin = Offset(width, width)
            val bounds = Size(size.width - 2 * width, size.height - 2 * width)
            val stroke = Stroke(width, cap = StrokeCap.Round)
            drawArc(Input, -90f, 360f, false, origin, bounds, style = stroke)
            drawArc(if (fraction * 100 > card.ideal) Expense else Accent, -90f,
                360f * fraction.coerceIn(0f, 1f), false, origin, bounds, style = stroke)
            val angle = Math.toRadians(card.ideal * 3.6 - 90)
            val vector = Offset(kotlin.math.cos(angle).toFloat(), kotlin.math.sin(angle).toFloat())
            drawLine(Ink, center + vector * (size.minDimension / 2 - width * 1.9f),
                center + vector * (size.minDimension / 2 - width * .1f), width * .42f, StrokeCap.Round)
        }
        Text("${(fraction * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
    }
}

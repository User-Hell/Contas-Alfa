package br.com.contasalfa.feature

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import br.com.contasalfa.data.CardSnapshot
import br.com.contasalfa.finance.FinancialScenario
import br.com.contasalfa.finance.ScenarioCardPayment
import br.com.contasalfa.finance.ScenarioChange
import br.com.contasalfa.finance.ScenarioPurchase
import br.com.contasalfa.finance.comparePurchaseDates
import br.com.contasalfa.finance.creditExposure
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.parseMoney
import java.math.BigDecimal
import java.time.LocalDate

@Composable
internal fun ScenarioPurchaseEditor(
    baseline: FinancialScenario,
    old: ScenarioChange?,
    cards: CardSnapshot,
    busy: Boolean,
    onClose: () -> Unit,
    onSave: (ScenarioChange) -> Unit,
) {
    val original = old?.purchase
    val availableCards = remember(original, cards) {
        val frozen = original?.cards.orEmpty()
        (frozen + cards.cards.map { card ->
            ScenarioCardPayment(card.id, card.name, card.closeDay, card.dueDay, 1, BigDecimal.ZERO,
                null, cards.creditExposure(card).availableCents)
        }).distinctBy { it.cardId }
    }
    var description by rememberSaveable { mutableStateOf(old?.description.orEmpty()) }
    var date by rememberSaveable {
        mutableStateOf((original?.date ?: baseline.reference.margins.keys.minOrNull()?.let(baseline.reference::firstDay))?.toString().orEmpty())
    }
    var price by rememberSaveable { mutableStateOf(original?.priceCents?.editorMoney().orEmpty()) }
    var cash by rememberSaveable { mutableStateOf(original?.takeIf { it.cards.isNotEmpty() && it.cashCents > 0L }?.cashCents?.editorMoney().orEmpty()) }
    // Each component has four saveable fields: card identity, installments, interest and principal.
    var fields by rememberSaveable {
        mutableStateOf(ArrayList(original?.cards.orEmpty().flatMap { card ->
            listOf(card.cardId, card.count.toString(), card.interest.toPlainString(), card.principalCents?.editorMoney().orEmpty())
        }))
    }
    fun editField(index: Int, value: String) { fields = ArrayList(fields).apply { set(index, value) } }

    val candidate = remember(date, price, cash, fields, availableCards, baseline.reference) {
        runCatching {
            val purchaseDate = LocalDate.parse(date)
            require(baseline.reference.competence(purchaseDate) in baseline.reference.margins)
            val cost = requireNotNull(parseMoney(price))
            val components = fields.chunked(4).mapIndexed { index, row ->
                val card = availableCards.first { it.cardId == row[0] }
                card.copy(count = requireNotNull(row[1].toIntOrNull()),
                    interest = row[2].replace(',', '.').ifBlank { "0" }.toBigDecimal(),
                    principalCents = if (index == fields.size / 4 - 1) null else requireNotNull(parseMoney(row[3])))
            }
            val entry = if (components.isEmpty()) cost
                else if (cash.isBlank()) 0L else requireNotNull(parseMoney(cash))
            val purchase = ScenarioPurchase(purchaseDate, cost, entry, components)
            purchase to purchase.quote()
        }.getOrNull()
    }
    val alternatives = remember(candidate, baseline) {
        candidate?.first?.let { purchase ->
            try { baseline.comparePurchaseDates(purchase, (0L..2L).map(purchase.date::plusMonths)) }
            catch (_: ArithmeticException) { emptyList() }
        }.orEmpty()
    }

    SectionCard {
        FormLabel(if (old == null) "Simular aquisição" else "Editar aquisição", br.com.contasalfa.app.ArcanumLineIcons.Cart)
        original?.let {
            androidx.compose.foundation.layout.Column(Modifier.testTag("previous-purchase")) {
                AmountLine("Custo salvo com juros", formatMoney(it.quote().totalCents), it.date.format(transactionDateFormat))
                if (it.cards.isNotEmpty() && it.cashCents == 0L) {
                    ReadingNote("Compra sem entrada. Deixe o campo à vista vazio para manter tudo no cartão.")
                }
            }
        }
        PurchaseHypothesisField("Descrição", description, !busy) { description = it }
        PurchaseHypothesisField("Data da aquisição (AAAA-MM-DD)", date, !busy) { date = it }
        PurchaseHypothesisField("Custo da compra", price, !busy) { price = it }
        if (fields.isNotEmpty()) PurchaseHypothesisField("À vista", cash, !busy) { cash = it }
        else if (availableCards.isNotEmpty()) ReadingNote("Pagamento à vista. Adicione um cartão para dividir a compra.")
        fields.chunked(4).forEachIndexed { index, row ->
            val offset = index * 4
            androidx.compose.material3.HorizontalDivider()
            FormLabel("Cartão ${index + 1}", br.com.contasalfa.app.ArcanumLineIcons.Card)
            availableCards.forEach { card ->
                FilterChip(row[0] == card.cardId, { editField(offset, card.cardId) }, { Text(card.name) }, enabled = !busy)
            }
            if (offset + 4 < fields.size) {
                PurchaseHypothesisField("Principal", row[3], !busy) { editField(offset + 3, it) }
            } else {
                val remaining = candidate?.first?.let { it.priceCents - it.cashCents -
                    it.cards.dropLast(1).sumOf { card -> card.principalCents ?: 0L } }
                AmountLine("Saldo para este cartão", remaining?.let(::formatMoney) ?: "A calcular", "Antes dos juros")
            }
            PurchaseHypothesisField("Parcelas", row[1], !busy) { editField(offset + 1, it) }
            AlfaSegments(listOf("1×", "3×", "6×", "12×"),
                listOf("1", "3", "6", "12").indexOf(row[1]), enabled = !busy) {
                editField(offset + 1, listOf("1", "3", "6", "12")[it])
            }
            PurchaseHypothesisField("Juros totais (%)", row[2], !busy) { editField(offset + 2, it) }
            ContextAction(enabled = !busy, onClick = {
                fields = ArrayList(fields).apply { subList(offset, offset + 4).clear() }
                if (fields.isEmpty()) cash = ""
            }) { Text("Remover cartão") }
        }
        if (availableCards.isNotEmpty()) ContextAction(enabled = !busy, onClick = {
            fields = ArrayList(fields).apply { addAll(listOf(availableCards.first().cardId, "1", "", "")) }
        }) { Text("Adicionar cartão") }
        if (candidate != null) {
            val (purchase, quote) = candidate
            val schedule = purchase.schedule()
            MovementPanel("Custo com juros", br.com.contasalfa.app.ArcanumLineIcons.Cart,
                listOf("Compra" to formatMoney(purchase.priceCents),
                    "Juros" to formatMoney(quote.totalCents - purchase.priceCents),
                    "À vista" to formatMoney(purchase.cashCents), "Pagamentos" to schedule.size.toString()),
                "Total" to formatMoney(quote.totalCents), modifier = Modifier.testTag("purchase-requote"))
            schedule.forEach { payment ->
                OverviewLine(payment.cardName ?: "À vista", payment.due.format(transactionDateFormat), formatMoney(payment.cents))
            }
            val warnings = purchase.creditWarnings(quote)
            if (warnings.isNotEmpty()) Text("Acima do limite capturado em: ${warnings.joinToString()}.", color = MaterialTheme.colorScheme.error)
            if (purchase.cards.isNotEmpty()) ReadingNote("Limite capturado por compra. As projeções não estimam mudanças futuras no crédito.")
            if (alternatives.isNotEmpty()) {
                Text("Menor margem durante o pagamento", style = MaterialTheme.typography.titleSmall)
                alternatives.forEach { impact ->
                    OverviewLine(impact.date.format(transactionDateFormat),
                        if (impact.preexistingDeficit) "Déficit na base" else "",
                        impact.lowestMargin?.let(::formatMoney) ?: "Base incompleta")
                }
            }
        } else ReadingNote("Informe uma data da referência e valores que completem o custo.")
        androidx.compose.foundation.layout.Column(
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
        ) {
            SheetButton(enabled = !busy && candidate != null, onClick = {
                val purchase = checkNotNull(candidate).first
                onSave(ScenarioChange(baseline.reference.competence(purchase.date), description.trim().ifBlank { "Aquisição" },
                    0, enabled = old?.enabled ?: true, purchase = purchase))
            }) { Text("Salvar aquisição simulada") }
            ContextAction(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = onClose) { Text("Cancelar") }
        }
    }
}

@Composable
private fun PurchaseHypothesisField(label: String, value: String, enabled: Boolean, onChange: (String) -> Unit) {
    val currency = label in listOf("Custo da compra", "À vista", "Principal")
    val keyboard = when {
        currency || label == "Juros totais (%)" -> androidx.compose.ui.text.input.KeyboardType.Decimal
        label == "Parcelas" -> androidx.compose.ui.text.input.KeyboardType.Number
        else -> androidx.compose.ui.text.input.KeyboardType.Text
    }
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), enabled = enabled, singleLine = true,
        prefix = if (currency) ({ Text("R$") }) else null,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = keyboard), label = { Text(label) })
}

private fun Long.editorMoney() = BigDecimal.valueOf(this, 2).toPlainString().replace('.', ',')

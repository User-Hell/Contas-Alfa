package br.com.contasalfa.feature

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import br.com.contasalfa.data.BankCard
import br.com.contasalfa.data.CardPurchase
import br.com.contasalfa.data.CardSnapshot
import br.com.contasalfa.finance.*
import java.time.LocalDate
import java.time.YearMonth

@Composable
internal fun CardAdvanceEditor(
    data: CardSnapshot, card: BankCard, purchase: CardPurchase, today: LocalDate, busy: Boolean,
    error: String?, close: () -> Unit, onAdvance: (CardAdvance) -> Unit, onUndo: (Int) -> Unit,
) {
    val advances = remember(purchase) { purchase.advances() }
    val earliest = maxOf(purchase.start, cardFirstInvoice(today, card.closeDay))
    val candidates = data.parts(purchase).filter { part ->
        part.index > 1 && part.month > earliest && advances.none { it.index == part.index }
    }
    var index by rememberSaveable { mutableIntStateOf(0) }
    var target by rememberSaveable { mutableStateOf(earliest.toString()) }
    var discount by rememberSaveable { mutableStateOf("") }
    var undoIndex by rememberSaveable { mutableIntStateOf(0) }
    val destination = runCatching { YearMonth.parse(target) }.getOrNull()
    val cents = if (discount.isBlank()) 0L else parseSettlementMoney(discount)
    val move = if (index > 0 && destination != null && cents != null) CardAdvance(index, destination, cents) else null
    val preview = move?.let { runCatching { data.previewCardAdvance(card, purchase, it, today) } }
    val undo = advances.firstOrNull { it.index == undoIndex }
    val undoAllowed = undo?.let {
        runCatching { data.requireInvoicesEditable(card, listOf(it.destination, purchase.start.plusMonths(it.index.toLong() - 1))) }
    }
    ArcanumSheet(onDismissRequest = close, title = { Text("Antecipação de parcelas") }, text = {
        ReadingNote("A parcela muda de fatura. O pagamento continua no gerenciador da fatura.")
        advances.forEach { saved ->
            ContextAction(enabled = !busy, onClick = { undoIndex = saved.index; index = 0 }) {
                Text("Estornar parcela ${saved.index} · ${monthLabel(saved.destination)}")
            }
        }
        if (undo != null) {
            val original = installmentAmounts(purchase.totalCents, purchase.count)[undo.index - 1]
            MovementPanel(purchase.name, br.com.contasalfa.app.ArcanumLineIcons.Swap,
                listOf("Sai de" to monthLabel(undo.destination),
                    "Retorno à fatura" to monthLabel(purchase.start.plusMonths(undo.index.toLong() - 1)),
                    "Desconto desfeito" to formatMoney(undo.discountCents)),
                "Parcela original" to formatMoney(original))
            ContextAction(enabled = !busy, onClick = { undoIndex = 0 }) { Text("Voltar às parcelas") }
            undoAllowed?.exceptionOrNull()?.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        } else {
            if (candidates.isEmpty()) ArcanumEmptyMessage("Sem parcelas futuras neste recorte.")
            candidates.forEach { part ->
                val active = index == part.index
                ContextAction(enabled = !busy, modifier = Modifier.fillMaxWidth().semantics { selected = active },
                    onClick = { index = part.index; target = earliest.toString() }) {
                    AmountLine("Parcela ${part.index}", formatMoney(part.cents),
                        if (active) "Selecionada · ${monthLabel(part.month)}" else monthLabel(part.month),
                        strong = active)

                }
            }
            if (index > 0) {
                AlfaField(target, { target = it }, label = { Text("Fatura de destino · AAAA-MM") }, enabled = !busy, singleLine = true)
                SheetMoneyField(discount, { discount = it }, "Desconto", !busy)
                val original = preview?.getOrNull()
                if (original != null && move != null) {
                    MovementPanel(purchase.name, br.com.contasalfa.app.ArcanumLineIcons.Calendar,
                        listOf("Origem" to monthLabel(original.month),
                            "Destino" to monthLabel(move.destination),
                            "Vencimento" to cardDue(move.destination, card.closeDay, card.dueDay).format(transactionDateFormat),
                            "Desconto aplicado" to formatMoney(move.discountCents)),
                        "Nova cobrança" to formatMoney(original.cents - move.discountCents))
                } else Text(preview?.exceptionOrNull()?.message?.takeUnless { it == "Failed requirement." }
                    ?: "Confira a fatura de destino e o desconto.", color = MaterialTheme.colorScheme.error)
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }, confirmButton = {
        if (undo != null) SheetButton(enabled = !busy && undoAllowed?.isSuccess == true,
            onClick = { onUndo(undo.index) }) { Text("Confirmar estorno") }
        else SheetButton(enabled = !busy && preview?.isSuccess == true,
            onClick = { move?.let(onAdvance) }) { Text("Confirmar antecipação") }
    })
}

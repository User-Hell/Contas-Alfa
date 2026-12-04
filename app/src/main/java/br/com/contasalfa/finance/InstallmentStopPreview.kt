package br.com.contasalfa.finance

import br.com.contasalfa.data.CardPurchase
import br.com.contasalfa.data.CardSnapshot
import java.time.YearMonth

internal data class InstallmentStopPreview(val removedCount: Int, val removedCents: Long, val protectedCount: Int)

internal fun previewInstallmentStop(data: CardSnapshot, purchase: CardPurchase, cutoff: YearMonth): InstallmentStopPreview {
    val affected = data.parts(purchase).filter { it.month >= cutoff }
    val retained = data.parts(purchase.copy(stopMonth = cutoff.toString())).mapTo(hashSetOf()) { it.index }
    val removed = affected.filter { it.index !in retained }
    return InstallmentStopPreview(removed.size, removed.sumOf { it.cents }, affected.size - removed.size)
}

package br.com.contasalfa.finance

import br.com.contasalfa.data.TransactionEntity
import java.text.Normalizer
import java.util.Locale

private val marks = Regex("\\p{M}+")

internal fun transactionSearchKey(value: String): String =
    marks.replace(Normalizer.normalize(value.trim(), Normalizer.Form.NFD), "").lowercase(Locale.ROOT)

internal fun TransactionEntity.matchesSearch(key: String, exactAmount: Long?): Boolean =
    key.isEmpty() || amountCents == exactAmount ||
        transactionSearchKey(description).contains(key) ||
        transactionSearchKey(category).contains(key) ||
        transactionSearchKey(formatMoney(amountCents)).contains(key)

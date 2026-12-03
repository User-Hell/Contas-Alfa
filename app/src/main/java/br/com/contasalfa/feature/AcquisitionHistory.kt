package br.com.contasalfa.feature

import androidx.activity.compose.BackHandler
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.contasalfa.data.ShoppingRepository
import br.com.contasalfa.finance.formatMoney
import org.json.JSONObject
import java.time.LocalDate

@Composable
internal fun AcquisitionHistory(repository: ShoppingRepository, close: () -> Unit) {
    val records by remember(repository) { repository.observeAcquisitions() }.collectAsStateWithLifecycle(null)
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    var reversedOnly by rememberSaveable { mutableStateOf(false) }
    val entries = remember(records, reversedOnly) {
        records.orEmpty().map { record -> Triple(record.id, JSONObject(record.request), JSONObject(record.snapshot)) }
            .filter { !reversedOnly || it.third.has("reversedOn") }
            .sortedWith(compareByDescending<Triple<String, JSONObject, JSONObject>> { it.second.getString("date") }
                .thenBy { it.first })
    }
    BackHandler(onBack = close)
    FinanceScreen(title = "Histórico de aquisições") {
        TextButton(onClick = close) { Text("‹ Voltar") }
        FilterChip(reversedOnly, { reversedOnly = !reversedOnly }, { Text("Somente estornadas") })
        if (records == null) CircularProgressIndicator()
        else if (entries.isEmpty()) Text("Nenhuma aquisição neste recorte.")
        entries.forEach { (id, request, snapshot) ->
            key(id) {
                FinanceCard {
                    val date = LocalDate.parse(request.getString("date"))
                    val products = snapshot.getJSONArray("products")
                    val names = (0 until products.length()).joinToString(", ") {
                        products.getJSONObject(it).getString("name")
                    }
                    val status = if (snapshot.has("reversedOn")) "Estornada" else if (request.getBoolean("recordFinances"))
                        "Registrada nas finanças" else "Somente histórico"
                    OverviewLine(names, "$date · $status", formatMoney(snapshot.getLong("totalCents")))
                    TextButton(onClick = { expanded = id.takeUnless { it == expanded } }) {
                        Text(if (expanded == id) "Recolher" else "Detalhar aquisição")
                    }
                    if (expanded == id) {
                        for (i in 0 until products.length()) {
                            val product = products.getJSONObject(i)
                            OverviewLine(product.getString("name"), "", formatMoney(product.getLong("costCents")))
                        }
                        HorizontalDivider()
                        OverviewLine("Frete", "", formatMoney(request.getLong("freightCents")))
                        OverviewLine("Desconto", "", formatMoney(request.getLong("discountCents")))
                        OverviewLine("À vista", "", formatMoney(request.getLong("cashCents")))
                        val cards = snapshot.getJSONArray("cards")
                        for (i in 0 until cards.length()) {
                            val card = cards.getJSONObject(i)
                            OverviewLine("Componente no crédito ${i + 1}", "", formatMoney(card.getLong("totalCents")))
                            val installments = card.getJSONArray("installments")
                            for (part in 0 until installments.length()) {
                                val row = installments.getJSONObject(part)
                                OverviewLine("Parcela ${part + 1}", row.getString("month"), formatMoney(row.getLong("cents")))
                            }
                        }
                        if (snapshot.has("reversedOn")) Text("Estorno em ${snapshot.getString("reversedOn")}")
                    }
                }
            }
        }
    }
}

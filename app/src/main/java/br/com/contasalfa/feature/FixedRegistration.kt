package br.com.contasalfa.feature

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import br.com.contasalfa.app.ArcanumLineIcons
import br.com.contasalfa.data.FixedDraft
import java.time.YearMonth
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import br.com.contasalfa.finance.formatMoney
import java.time.format.DateTimeFormatter

internal class FixedRegistrationAccess(
    val month: YearMonth,
    val save: (FixedDraft, Boolean, (String) -> Unit) -> Unit,
    val undo: (String, () -> Unit) -> Unit,
)

@Composable
internal fun FixedRegistration(
    access: FixedRegistrationAccess?,
    income: Boolean = false,
    subscription: Boolean = false,
    busy: Boolean,
    error: String?,
    close: () -> Unit,
    legacySave: (FixedDraft) -> Unit,
) {
    var entered by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var advanced by rememberSaveable { mutableStateOf(false) }
    if (access == null || advanced) {
        FixedDialog(close, income, subscription, entered, legacySave)
        return
    }
    var created by rememberSaveable { mutableStateOf<String?>(null) }
    val icons = ArcanumLineIcons
    val dayIndex = if (subscription) 3 else 2
    val frequencyIndex = if (subscription) 2 else 3
    val type = when { income -> "Entrada prevista"; subscription -> "Assinatura"; else -> "Conta a pagar" }
    val icon = when { income -> icons.Plus; subscription -> icons.Card; else -> icons.Calendar }
    val dateFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    fun date(day: Int) = access.month.atDay(day.coerceAtMost(access.month.lengthOfMonth()))
    fun cadence(values: List<String>) = when (values[frequencyIndex]) {
        "annual" -> "Anual"
        "fortnightly" -> "A cada 14 dias"
        else -> "Mensal"
    }
    @Composable fun summary(values: List<String>, saved: Boolean) {
        val day = values[dayIndex].toInt()
        val rows = buildList {
            add("Frequência" to cadence(values))
            if (income && values[frequencyIndex] == "fortnightly") {
                add("Início" to date(day).format(dateFormat))
                add("Seguinte" to date(day).plusDays(14).format(dateFormat))
            } else add((if (income) "Recebimento" else "Vencimento") to "Dia $day")
            if (subscription) add("Pagamento" to values[4])
            else if (!income) add("Lembrete" to if (values[3] == "yes") "2 dias antes" else "Desativado")
        }
        MovementPanel(values[0].trim(), if (saved) icons.Check else icon, rows,
            (if (income) "Por recebimento" else "Por cobrança") to formatMoney(values[1].toLong()))
        ReadingNote(if (income) "A previsão não registra dinheiro recebido." else "A cobrança só entra como paga quando você registrar o pagamento.")
    }
    val day = RegistrationStep(if (income) "Dia" else "Vencimento",
        if (income) "Recebe em que dia?" else "Vence em que dia?", RegistrationInput.Day,
        hint = if (income) "Dia previsto para receber" else "Dia de vencimento da cobrança", range = 1..31)
    val steps = mutableListOf(
        RegistrationStep("Nome", when { income -> "Qual receita?"; subscription -> "Qual assinatura?"; else -> "Qual conta?" },
            placeholder = when {
                income -> "Ex.: salário"
                subscription -> "Ex.: serviço de música"
                else -> "Ex.: conta de luz"
            }),
        RegistrationStep("Valor", if (income) "Quanto você recebe?" else "Qual é o valor?", RegistrationInput.Money),
    )
    if (subscription) steps += RegistrationStep("Cobrança", "Como ela é cobrada?", RegistrationInput.Choice,
        options = listOf(RegistrationChoice("monthly", "Mensal", icons.Calendar), RegistrationChoice("annual", "Anual", icons.Calendar)))
    steps += day
    steps += when {
        income -> RegistrationStep("Frequência", "Com que frequência?", RegistrationInput.Choice,
            options = listOf(RegistrationChoice("monthly", "Mensal", icons.Calendar, detail = "Uma vez por mês"),
                RegistrationChoice("fortnightly", "Quinzenal", icons.Swap, detail = "A cada 14 dias"),
                RegistrationChoice("annual", "Anual", icons.Calendar, detail = "Uma vez por ano")))
        subscription -> RegistrationStep("Pagamento", "Como você paga?", RegistrationInput.Choice,
            options = listOf(RegistrationChoice("Pix", "Pix", icons.Swap, detail = "Transferência"),
                RegistrationChoice("Crédito", "Cartão", icons.Card, detail = "Crédito")))
        else -> RegistrationStep("Lembrete", "Quer um lembrete?", RegistrationInput.Choice,
            options = listOf(RegistrationChoice("yes", "Sim, 2 dias antes", icons.Calendar, detail = "Antes do vencimento"),
                RegistrationChoice("no", "Não", icons.Minus, detail = "Sem aviso desta conta")))
    }
    RegistrationWizard(
        title = when { income -> "Receita recorrente"; subscription -> "Nova assinatura"; else -> "Nova conta fixa" },
        steps = steps,
        busy = busy,
        error = error,
        close = close,
        tint = { if (income) RegistrationGreen else RegistrationBlue },
        preview = { index, values ->
            val price = values[1].toLongOrNull()?.let(::formatMoney) ?: "A definir"
            val rows = buildList {
                if (index == 0) add("Competência" to monthLabel(access.month))
                if (index == 1) add("Tipo" to type)
                if (index == dayIndex && subscription) add("Ciclo" to cadence(values))
                if (index == dayIndex && values[index].isNotBlank())
                    add("Neste mês" to date(values[index].toInt()).format(dateFormat))
                if (index > dayIndex) add("Dia escolhido" to values[dayIndex])
            }
            if (index != dayIndex || values[index].isNotBlank()) {
                MovementPanel(if (index == 0) type else values[0], icon, rows,
                    when {
                        index == 0 -> "Registro" to "Previsão"
                        index == 2 && subscription -> "Por cobrança" to price
                        income -> "Por recebimento" to price
                        else -> "Por vencimento" to price
                    }, Modifier.padding(top = 12.dp))
            }
        },
        reviewPanel = { summary(it, false) },
        receiptPanel = { summary(it, true) },
        save = { values, done ->
            val due = values[dayIndex].toInt()
            val frequency = values[frequencyIndex]
            val fortnightly = income && frequency == "fortnightly"
            val first = date(due)
            val draft = FixedDraft(
                name = values[0].trim(), cents = values[1].toLong(), income = income,
                dueDay = due.takeUnless { fortnightly }, card = "", method = values.getOrNull(4).takeIf { subscription },
                firstInstallment = null, totalInstallments = null,
                reminderDays = 2.takeIf { !income && !subscription && values[3] == "yes" },
                intervalMonths = if (frequency == "annual") 12 else 1, subscription = subscription,
                intervalDays = 14.takeIf { fortnightly }, firstDue = first.takeIf { fortnightly },
            )
            access.save(draft, !income && !subscription && values[3] == "no") { id -> created = id; done() }
        },
        undo = { done -> created?.let { id -> access.undo(id) { created = null; done() } } },
        onAlternativeDraft = { entered = ArrayList(it) },
        alternative = "Opções avançadas" to { advanced = true },
    )
}

package br.com.contasalfa.feature

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import br.com.contasalfa.app.ArcanumLineIcons
import br.com.contasalfa.data.FixedDraft
import java.time.YearMonth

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
    val day = RegistrationStep(if (income) "Dia" else "Vencimento",
        if (income) "Recebe em que dia?" else "Vence em que dia?", RegistrationInput.Day, range = 1..31)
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
            options = listOf(RegistrationChoice("monthly", "Mensal"), RegistrationChoice("fortnightly", "Quinzenal"), RegistrationChoice("annual", "Anual")))
        subscription -> RegistrationStep("Pagamento", "Como você paga?", RegistrationInput.Choice,
            options = listOf(RegistrationChoice("Pix", "Pix", icons.Swap), RegistrationChoice("Crédito", "Cartão", icons.Card)))
        else -> RegistrationStep("Lembrete", "Quer um lembrete?", RegistrationInput.Choice,
            options = listOf(RegistrationChoice("yes", "Sim, 2 dias antes"), RegistrationChoice("no", "Não")))
    }
    RegistrationWizard(
        title = when { income -> "Receita recorrente"; subscription -> "Nova assinatura"; else -> "Nova conta fixa" },
        steps = steps,
        busy = busy,
        error = error,
        close = close,
        tint = { if (income) RegistrationGreen else RegistrationBlue },
        save = { values, done ->
            val due = values[if (subscription) 3 else 2].toInt()
            val frequency = values[if (subscription) 2 else 3]
            val fortnightly = income && frequency == "fortnightly"
            val first = access.month.atDay(due.coerceAtMost(access.month.lengthOfMonth()))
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

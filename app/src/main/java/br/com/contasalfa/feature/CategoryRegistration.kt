package br.com.contasalfa.feature

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.contasalfa.app.ArcanumLineIcons
import br.com.contasalfa.app.FinanceViewModel
import br.com.contasalfa.data.LimitIcon
import br.com.contasalfa.data.isUncategorized

@Composable
internal fun CategoryRegistration(model: FinanceViewModel, close: () -> Unit) {
    val state by model.settingsState.collectAsStateWithLifecycle()
    var receipt by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val colors = listOf("Azul" to 0xAABEFF, "Verde" to 0x79C9AD, "Rosa" to 0xE7B0D5, "Amarelo" to 0xE9C77D, "Roxo" to 0xC5AEF7)
    RegistrationWizard(
        title = "Nova categoria",
        steps = listOf(
            RegistrationStep("Nome", "Como se chama a categoria?", placeholder = "Ex.: transporte",
                invalidMessage = "Escolha um nome diferente de Sem categoria.", validate = { !isUncategorized(it.trim()) }),
            RegistrationStep("Ícone", "Escolha um ícone", RegistrationInput.Choice, iconGrid = true,
                options = LimitIcon.entries.map { RegistrationChoice(it.name, it.label, ArcanumLineIcons.category(it)) }),
            RegistrationStep("Cor", "Escolha uma cor", RegistrationInput.Choice, swatches = true,
                options = colors.map { (label, rgb) -> RegistrationChoice(rgb.toString(), label, tint = Color(rgb or 0xff000000.toInt())) }),
        ),
        busy = state.saving, error = state.error,
        close = close,
        save = { answers, done ->
            model.registerCategory(answers[0].trim(), LimitIcon.valueOf(answers[1]), answers[2].toInt()) {
                receipt = ArrayList(answers)
                done()
            }
        },
        undo = { done ->
            if (receipt.size == 3) model.undoCategoryRegistration(receipt[0].trim(), LimitIcon.valueOf(receipt[1]), receipt[2].toInt()) {
                receipt = arrayListOf()
                done()
            }
        },
    )
}

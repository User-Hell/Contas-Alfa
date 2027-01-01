package br.com.contasalfa.feature

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.com.contasalfa.app.readableOn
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
    @Composable fun badge(values: List<String>, caption: String) {
        val icon = LimitIcon.entries.firstOrNull { it.name == values[1] }
        val color = colors.firstOrNull { it.second.toString() == values[2] }
        val fill = color?.let { Color(it.second or 0xff000000.toInt()) } ?: MaterialTheme.colorScheme.primaryContainer
        Surface(Modifier.fillMaxWidth().padding(vertical = 12.dp), shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(shape = RoundedCornerShape(14.dp), color = fill) {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        Icon(if (icon == null) ArcanumLineIcons.List else ArcanumLineIcons.category(icon), null,
                            Modifier.size(25.dp), tint = readableOn(fill))
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(caption, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(values[0].trim(), style = MaterialTheme.typography.titleMedium)
                    if (icon != null) Text(listOfNotNull(icon.label, color?.first).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    RegistrationWizard(
        title = "Nova categoria",
        steps = listOf(
            RegistrationStep("Nome", "Como se chama a categoria?", placeholder = "Ex.: transporte",
                showInvalidWhileTyping = true, invalidMessage = "Escolha um nome diferente de Sem categoria.", validate = { !isUncategorized(it.trim()) }),
            RegistrationStep("Ícone", "Escolha um ícone", RegistrationInput.Choice, iconGrid = true,
                options = LimitIcon.entries.map { RegistrationChoice(it.name, it.label, ArcanumLineIcons.category(it)) }),
            RegistrationStep("Cor", "Escolha uma cor", RegistrationInput.Choice, swatches = true,
                options = colors.map { (label, rgb) -> RegistrationChoice(rgb.toString(), label, tint = Color(rgb or 0xff000000.toInt())) }),
        ),
        busy = state.saving, error = state.error,
        close = close,
        preview = { index, values ->
            if (index == 1) badge(values, "Categoria em edição")
            if (index == 2) badge(values, "Prévia da categoria")
        },
        reviewPanel = { badge(it, "Identidade da categoria") },
        receiptPanel = { badge(it, "Categoria cadastrada") },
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

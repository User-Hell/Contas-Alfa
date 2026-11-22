package br.com.contasalfa.feature

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.foundation.BorderStroke
import br.com.contasalfa.app.AlfaTokens
import br.com.contasalfa.app.LocalAlfaDark
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AlfaSegments(labels: List<String>, selected: Int, enabled: Boolean = true, onSelect: (Int) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        labels.forEachIndexed { index, label ->
            SegmentedButton(
                selected = selected == index, onClick = { onSelect(index) }, enabled = enabled,
                shape = SegmentedButtonDefaults.itemShape(index, labels.size),
                icon = {}, label = { Text(label, maxLines = 1) },
            )
        }
    }
}

internal val brazil = Locale.forLanguageTag("pt-BR")
internal val transactionDateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/uuuu", brazil)

internal fun monthLabel(month: YearMonth): String =
    month.format(DateTimeFormatter.ofPattern("MMMM 'de' uuuu", brazil))
        .replaceFirstChar { it.titlecase(brazil) }

@Composable
internal fun FinanceScreen(
    title: String,
    modifier: Modifier = Modifier,
    bottomSpace: Dp = 24.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(PaddingValues(start = AlfaTokens.ScreenPadding, end = AlfaTokens.ScreenPadding, top = AlfaTokens.ScreenPadding, bottom = bottomSpace)),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(title, style = AlfaTokens.Title)
        content()
    }
}

@Composable
internal fun FinanceCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = LocalAlfaDark.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = AlfaTokens.Card,
        shadowElevation = if (dark) 0.dp else 8.dp,
        border = if (dark) BorderStroke(Dp.Hairline, MaterialTheme.colorScheme.outlineVariant) else null,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

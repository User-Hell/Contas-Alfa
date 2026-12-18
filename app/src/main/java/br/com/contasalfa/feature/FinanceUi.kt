package br.com.contasalfa.feature

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.ui.graphics.Color
import br.com.contasalfa.app.LocalBottomBarClearance
import br.com.contasalfa.app.AlfaTokens
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun AlfaSegments(labels: List<String>, selected: Int, enabled: Boolean = true, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = AlfaTokens.Pill, color = colors.surfaceContainerHigh) {
        Row(Modifier.fillMaxWidth().selectableGroup().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            labels.forEachIndexed { index, label ->
                val active = selected == index
                Surface(
                    modifier = Modifier.weight(1f).clip(AlfaTokens.Pill)
                        .selectable(active, enabled = enabled, role = Role.RadioButton) { onSelect(index) },
                    shape = AlfaTokens.Pill,
                    color = if (active && enabled) colors.primary else Color.Transparent,
                    contentColor = when {
                        !enabled -> colors.onSurface.copy(alpha = .40f)
                        active -> colors.onPrimary
                        else -> colors.onSurfaceVariant
                    },
                ) {
                    Box(Modifier.heightIn(min = 40.dp).padding(horizontal = 3.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center) {
                        Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

internal val brazil = Locale.forLanguageTag("pt-BR")
internal val transactionDateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/uuuu", brazil)

internal fun monthLabel(month: YearMonth): String =
    month.format(DateTimeFormatter.ofPattern("MMMM 'de' uuuu", brazil))
        .replaceFirstChar { it.titlecase(brazil) }

internal enum class ReferencePalette(
    val canvas: Color, val panel: Color, val raised: Color, val foreground: Color, val muted: Color,
) {
    SHOPPING(Color(0xFF141814), Color(0xFF202620), Color(0xFF303831), Color(0xFFF4F4E6), Color(0xFFADB9AA)),
    SWISS(Color(0xFF09090B), Color(0xFF121215), Color(0xFF18181C), Color(0xFFFAFAFA), Color(0xFFA1A1AA)),
    VIOLET(Color(0xFF121015), Color(0xFF1B1820), Color(0xFF24202B), Color(0xFFF5F3F7), Color(0xFFA199AD)),
    CALENDAR(Color(0xFF0B0B0F), Color(0xFF13131A), Color(0xFF1A1A24), Color(0xFFF8FAFC), Color(0xFF94A3B8)),
}

@Composable
internal fun ReferenceTheme(palette: ReferencePalette?, content: @Composable () -> Unit) {
    val current = MaterialTheme.colorScheme
    if (palette == null || (palette != ReferencePalette.SHOPPING && !br.com.contasalfa.app.LocalReferenceTheme.current)) {
        content()
        return
    }
    MaterialTheme(
        colorScheme = current.copy(
            background = palette.canvas, onBackground = palette.foreground,
            surface = palette.panel, onSurface = palette.foreground, onSurfaceVariant = palette.muted,
            surfaceVariant = palette.raised, surfaceContainer = palette.panel,
            surfaceContainerLow = palette.panel, surfaceContainerLowest = palette.canvas,
            surfaceContainerHigh = palette.raised, surfaceContainerHighest = palette.raised,
            outlineVariant = palette.foreground.copy(alpha = .08f),
            primary = when (palette) {
                ReferencePalette.SHOPPING -> Color(0xFFC4D39C)
                ReferencePalette.VIOLET -> Color(0xFFE9D5FF)
                else -> current.primary
            },
            onPrimary = if (palette == ReferencePalette.SHOPPING) Color(0xFF242C1E) else if (palette == ReferencePalette.VIOLET) Color(0xFF181224) else current.onPrimary,
            primaryContainer = if (palette == ReferencePalette.VIOLET) Color(0xFF392C4A) else current.primaryContainer,
            onPrimaryContainer = if (palette == ReferencePalette.VIOLET) Color(0xFFE9D5FF) else current.onPrimaryContainer,
        ),
        content = {
            CompositionLocalProvider(
                LocalContentColor provides palette.foreground,
                br.com.contasalfa.app.LocalAlfaDark provides true,
                content = content,
            )
        },
    )
}

@Composable
internal fun FinanceScreen(
    title: String?,
    modifier: Modifier = Modifier,
    bottomSpace: Dp = 24.dp,
    referencePalette: ReferencePalette? = null,
    scrollKey: Any? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scroll = key(scrollKey) { rememberScrollState() }
    ReferenceTheme(referencePalette) {
        val canvas = Modifier.background(MaterialTheme.colorScheme.background)
        Column(
            modifier = modifier.fillMaxSize().then(canvas).verticalScroll(scroll)
                .padding(PaddingValues(start = AlfaTokens.ScreenPadding, end = AlfaTokens.ScreenPadding,
                    top = AlfaTokens.ScreenPadding, bottom = bottomSpace + LocalBottomBarClearance.current)),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (title != null) Text(title, style = AlfaTokens.Title, color = MaterialTheme.colorScheme.onBackground)
            val column = this
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
                content(column)
            }
        }
    }
}

@Composable
internal fun FinanceCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = AlfaTokens.Card,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@Composable
internal fun AlfaField(
    value: String,
    onValueChange: (String) -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    singleLine: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    supportingText: (@Composable () -> Unit)? = null,
    prefix: (@Composable () -> Unit)? = null,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
) {
    val fieldColor = MaterialTheme.colorScheme.surfaceContainerHigh
    TextField(
        value = value, onValueChange = onValueChange, modifier = modifier,
        label = label, enabled = enabled, singleLine = singleLine, prefix = prefix, textStyle = textStyle,
        keyboardOptions = keyboardOptions, supportingText = supportingText,
        shape = RoundedCornerShape(16.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = fieldColor, unfocusedContainerColor = fieldColor,
            disabledContainerColor = fieldColor,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            focusedLabelColor = MaterialTheme.colorScheme.primary,
        ),
    )
}

@Composable
internal fun SheetMoneyField(value: String, onChange: (String) -> Unit, label: String, enabled: Boolean = true) {
    AlfaField(
        value, { raw ->
            val normalized = raw.replace('.', ',')
            if (normalized.matches(Regex("""\d{0,9}(,\d{0,2})?"""))) onChange(normalized)
        }, { Text(label) },
        modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        prefix = { Text("R$ ") }, textStyle = MaterialTheme.typography.headlineMedium,
    )
}

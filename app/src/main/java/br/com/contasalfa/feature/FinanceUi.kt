package br.com.contasalfa.feature

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import br.com.contasalfa.app.ArcanumLineIcons
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.layout.layout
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.imePadding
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
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, colors.outlineVariant), color = colors.surfaceContainerHigh) {
        val perRow=when {
            !compactTextSpace() && labels.size <= 4 && labels.none { it.length > 16 } -> labels.size.coerceAtLeast(1)
            labels.any { it.length>14 } -> 1
            else -> 2
        }
        Column(Modifier.fillMaxWidth().selectableGroup().padding(3.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
            labels.indices.chunked(perRow).forEach { group ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    group.forEach { index ->
                        val label=labels[index]
                        val active = selected == index
                        Surface(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(11.dp))
                                .selectable(active, enabled = enabled, role = Role.RadioButton) { onSelect(index) },
                            shape = RoundedCornerShape(11.dp),
                            color = if (active) colors.primary.copy(alpha = if (enabled) 1f else .18f) else Color.Transparent,
                            contentColor = when {
                                !enabled -> colors.onSurface.copy(alpha = .40f)
                                active -> colors.onPrimary
                                else -> colors.onSurfaceVariant
                            },
                        ) {
                            Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 3.dp, vertical = 5.dp),
                                contentAlignment = Alignment.Center) {
                                Text(label, style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (active) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Medium,
                                    textAlign = TextAlign.Center)
                            }
                        }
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
    SHOPPING(Color(0xFF0E0F11), Color(0xFF151619), Color(0xFF1D1E23), Color(0xFFF3F4F6), Color(0xFF9A9EA8)),
    SWISS(Color(0xFF09090B), Color(0xFF121215), Color(0xFF18181C), Color(0xFFFAFAFA), Color(0xFFA1A1AA)),
    RESERVE(Color(0xFF181D1B), Color(0xFF232B27), Color(0xFF303A33), Color(0xFFF4F4F5), Color(0xFF9898A2)),
    GOALS(Color(0xFF0E0E10), Color(0xFF161619), Color(0xFF1E1E23), Color(0xFFF6F6F8), Color(0xFFB7B7C3)),
    VIOLET(Color(0xFF121015), Color(0xFF1B1820), Color(0xFF24202B), Color(0xFFF5F3F7), Color(0xFFA199AD)),
    CALENDAR(Color(0xFF0B0B0F), Color(0xFF13131A), Color(0xFF1A1A24), Color(0xFFF8FAFC), Color(0xFF94A3B8)),
}

internal val LocalShoppingPalette = androidx.compose.runtime.staticCompositionLocalOf { false }

@Composable
internal fun ReferenceTheme(palette: ReferencePalette?, content: @Composable () -> Unit) {
    val current = MaterialTheme.colorScheme
    val useReference = when (palette) {
        null -> false
        ReferencePalette.SHOPPING -> carbonShopping()
        ReferencePalette.GOALS, ReferencePalette.RESERVE -> true
        else -> br.com.contasalfa.app.LocalReferenceTheme.current
    }
    // Keep the same composition around ShoppingScreen so changing colors
    // cannot discard the selected products, current route or checkout draft.
    if (palette == null || (!useReference && palette != ReferencePalette.SHOPPING)) {
        content()
        return
    }
    val moduleAccent = when (palette) {
        ReferencePalette.GOALS -> Color(0xFFAABEFF)
        ReferencePalette.RESERVE -> Color(0xFF6EE7B7)
        ReferencePalette.SHOPPING -> Color(0xFFECEEF2)
        ReferencePalette.VIOLET -> Color(0xFFE9D5FF)
        else -> current.primary
    }
    MaterialTheme(
        colorScheme = if (!useReference) current else current.copy(
            background = palette.canvas, onBackground = palette.foreground,
            surface = palette.panel, onSurface = androidx.compose.ui.graphics.lerp(palette.foreground,palette.panel,.06f), onSurfaceVariant = androidx.compose.ui.graphics.lerp(palette.foreground,palette.panel,.28f),
            surfaceVariant = palette.raised, surfaceContainer = palette.panel,
            surfaceContainerLow = palette.panel, surfaceContainerLowest = palette.canvas,
            surfaceContainerHigh = palette.raised, surfaceContainerHighest = palette.raised,
            outlineVariant = palette.foreground.copy(alpha = .08f),
            errorContainer = if (palette == ReferencePalette.RESERVE) Color(0xFF442E39) else current.errorContainer,
            onErrorContainer = if (palette == ReferencePalette.RESERVE) Color(0xFFF0A3BC) else current.onErrorContainer,
            error = if (palette == ReferencePalette.RESERVE) Color(0xFFF0A3BC) else if (palette == ReferencePalette.SHOPPING) Color(0xFFF28B9C) else current.error,
            primary = moduleAccent,
            secondaryContainer = palette.raised, onSecondaryContainer = palette.foreground,
            secondary = moduleAccent, onSecondary = palette.canvas,
            outline = palette.foreground.copy(alpha = .19f),
            onPrimary = if (palette == ReferencePalette.GOALS || palette == ReferencePalette.RESERVE) Color(0xFF101830) else if (palette == ReferencePalette.SHOPPING) Color(0xFF0E0F11) else if (palette == ReferencePalette.VIOLET) Color(0xFF181224) else current.onPrimary,
            primaryContainer = if (palette == ReferencePalette.GOALS) Color(0xFF2B3243) else if (palette == ReferencePalette.RESERVE) Color(0xFF263B34) else if (palette == ReferencePalette.VIOLET) Color(0xFF392C4A) else current.primaryContainer,
            onPrimaryContainer = if (palette == ReferencePalette.GOALS) Color(0xFFD9E2FF) else if (palette == ReferencePalette.RESERVE) Color(0xFFB9F9DF) else if (palette == ReferencePalette.VIOLET) Color(0xFFE9D5FF) else current.onPrimaryContainer,
        ),
        content = {
            CompositionLocalProvider(
                LocalShoppingPalette provides (palette == ReferencePalette.SHOPPING || LocalShoppingPalette.current),
                LocalContentColor provides (if (useReference) palette.foreground else current.onBackground),
                br.com.contasalfa.app.LocalAlfaDark provides (useReference || br.com.contasalfa.app.LocalAlfaDark.current),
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
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scroll = key(scrollKey) { rememberScrollState() }
    ReferenceTheme(referencePalette) {
        val canvas = Modifier.background(MaterialTheme.colorScheme.background)
        Column(Modifier.fillMaxSize().then(canvas).then(if (footer == null) Modifier else Modifier.imePadding())) {
        Column(
            modifier = modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)
                .padding(PaddingValues(start = AlfaTokens.ScreenPadding, end = AlfaTokens.ScreenPadding,
                    top = if (title == null) 0.dp else 12.dp, bottom = bottomSpace + LocalBottomBarClearance.current)),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (title != null) Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
            val column = this
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) {
                content(column)
            }
        }
        if (footer != null) Box(Modifier.fillMaxWidth().padding(horizontal = AlfaTokens.ScreenPadding, vertical = 12.dp)) {
            footer()
        }
        }
    }
}

@Composable
internal fun FinanceCard(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = AlfaTokens.Card,
        shadowElevation = if (br.com.contasalfa.app.LocalAlfaDark.current) 0.dp else 2.dp,
        border = if (br.com.contasalfa.app.LocalAlfaDark.current) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(if (compact) 12.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else LocalModuleSpacing.current),
            content = {
                val scope=this
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) {
                    androidx.compose.material3.ProvideTextStyle(MaterialTheme.typography.bodyMedium) { content(scope) }
                }
            },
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

@Composable
internal fun ReferenceHeader(
    back: (() -> Unit)?,
    tools: (() -> Unit)?,
    toggle: (() -> Unit)? = null,
    center: @Composable () -> Unit,
) {
    val menu = tools ?: LocalToolsMenu.current
    val swatch = br.com.contasalfa.app.LocalReferenceSwatch.current
    val dark = br.com.contasalfa.app.LocalShellDark.current
    val day = !dark && swatch != null
    val colors = MaterialTheme.colorScheme
    val tone = colors.background
    val ink = MaterialTheme.colorScheme.onSurface
    val controlTint = MaterialTheme.colorScheme.onSurfaceVariant
    val edge = if (day) swatch!!.rail else colors.outlineVariant
    @Composable fun control(action: () -> Unit, label: String, arrow: Boolean) {
        Surface(shape = RoundedCornerShape(16.dp), color = if (day) tone else colors.surfaceContainerHigh,
            border = BorderStroke(1.dp, edge)) {
            IconButton(onClick = action, modifier = Modifier.size(48.dp)) {
                Icon(if (arrow) ArcanumLineIcons.Back else ArcanumLineIcons.Menu, label,
                    Modifier.size(20.dp), tint = controlTint)
            }
        }
    }
    Row(Modifier.fillMaxWidth().layout { measurable, constraints ->
        val inset = AlfaTokens.ScreenPadding.roundToPx()
        val width = constraints.maxWidth + 2 * inset
        val child = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
        layout(constraints.maxWidth, child.height) { child.placeRelative(-inset, 0) }
    }.background(tone).padding(horizontal = AlfaTokens.ScreenPadding, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (back != null) control(back, "Voltar", true)
        else if (menu != null) control(menu, "Abrir menu Ferramentas", false)
        else if (toggle != null) Box(Modifier.size(48.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            CompositionLocalProvider(LocalContentColor provides ink) { center() }
        }
        if (toggle != null) {
            Surface(shape = RoundedCornerShape(16.dp), color = if (day) tone else colors.surfaceContainerHigh,
                border = BorderStroke(1.dp, edge)) {
                IconButton(onClick = toggle) {
                    androidx.compose.foundation.Canvas(Modifier.size(19.dp).then(
                        Modifier.semantics { contentDescription = if (dark) "Ativar tema claro" else "Ativar tema escuro" }
                    )) {
                        val tint = if (day) controlTint else swatch?.signal ?: ink
                        drawCircle(tint, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
                        if (!dark) drawArc(tint, 90f, 180f, true) else drawCircle(tint, size.width * .27f)
                    }
                }
            }
        } else if (menu != null && back != null) control(menu, "Abrir menu Ferramentas", false)
        else if (back != null || menu != null) Box(Modifier.size(48.dp))
    }
}

/** Secondary commands keep an independent hit area, including inside sheets. */
@Composable
internal fun ContextAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(12.dp),
    colors: androidx.compose.material3.ButtonColors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
        containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha=.065f),
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
    ),
    contentPadding: PaddingValues = PaddingValues(horizontal=12.dp,vertical=8.dp),
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) {
    androidx.compose.material3.FilledTonalButton(
        onClick=onClick, modifier=modifier.heightIn(min=48.dp), enabled=enabled, shape=shape,
        colors=colors, contentPadding=contentPadding, content=content
    )
}


@Composable
internal fun compactTextSpace(): Boolean =
    androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp /
        androidx.compose.ui.platform.LocalDensity.current.fontScale < 340f

@Composable
internal fun monthControlLabel(month: YearMonth): String =
    if (compactTextSpace()) monthLabel(month).take(3) + " " + month.year
    else monthLabel(month).replace(" de ", " ")

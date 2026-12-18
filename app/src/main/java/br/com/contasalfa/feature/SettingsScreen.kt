package br.com.contasalfa.feature

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import br.com.contasalfa.app.ArcanumLineIcons
import br.com.contasalfa.app.ArcanumGlassIcon
import br.com.contasalfa.app.LocalArcanumIconStyle
import br.com.contasalfa.app.ArcanumIconStyle
import br.com.contasalfa.data.HomeLayout
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import br.com.contasalfa.app.ColorRole
import br.com.contasalfa.app.SemanticColors
import br.com.contasalfa.app.decodeRoles
import br.com.contasalfa.app.encodeRoles
import br.com.contasalfa.app.roleColor
import androidx.compose.material3.Slider
import androidx.compose.ui.graphics.toArgb
import br.com.contasalfa.app.DefaultAccent
import br.com.contasalfa.app.ContasAlfaTheme
import br.com.contasalfa.app.readableOn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import br.com.contasalfa.mascot.MascotMediaSettings

@Composable
internal fun SettingsScreen(
    mascotEnabled: Boolean,
    onMascotEnabled: (Boolean) -> Unit,
    lightTheme: Boolean,
    onThemeChange: (Boolean) -> Unit,
    error: String?,
    accent: Int = DefaultAccent,
    onAccentChange: (Int) -> Unit = {},
    financialMonthStart: Int = 1,
    onFinancialMonthStart: (Int) -> Unit = {},
    navigationSettings: @Composable () -> Unit = {},
    expressionEditor: ((br.com.contasalfa.mascot.MascotExpression) -> Unit)? = null,
    followsSystem: Boolean = false,
    themeSeeds: Pair<Int, Int> = accent to accent,
    kyuReduceMotion: Boolean = false,
    setKyuReduceMotion: (Boolean) -> Unit = {},
    semanticColors: SemanticColors = SemanticColors(),
    applyAppearance: (Boolean, Boolean, Int, Int, SemanticColors) -> Unit = { _, light, day, night, _ ->
        onThemeChange(light)
        onAccentChange(if (light) day else night)
    },
    agendaList: Boolean = false,
    onAgendaList: (Boolean) -> Unit = {},
    dataSettings: @Composable () -> Unit = {},
    onOpenData: (() -> Unit)? = null,
    onOpenStorage: (() -> Unit)? = null,
    onOpenExports: (() -> Unit)? = null,
    onAddCategory: (() -> Unit)? = null,
    onOpenNavigation: (() -> Unit)? = null,
    onIconStyleChange: (ArcanumIconStyle) -> Unit = {},
    homeLayout: HomeLayout? = null,
    onHomeLayout: (HomeLayout) -> Unit = {},
    onOpenCharts: (() -> Unit)? = null,
) {
    var appearanceMenu by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val dark = br.com.contasalfa.app.LocalAlfaDark.current
    val iconStyle = LocalArcanumIconStyle.current
    val theme = if (followsSystem) "Sistema" else if (lightTheme) "Claro" else "Escuro"
    val violet = Color(0xFFA78BFA)
    val blue = Color(0xFF60A5FA)
    val pink = Color(0xFFF472B6)
    val cyan = Color(0xFF22D3EE)
    val green = Color(0xFF34D399)
    val amber = Color(0xFFFBBF24)
    val groups = listOf(
        "Personalização" to listOfNotNull(
            SettingItem("Editar aparência", theme, ArcanumLineIcons.Settings, violet) { appearanceMenu = true },
        ),
        "Preferências financeiras" to listOfNotNull(
            SettingItem("Mês financeiro", "Início no dia $financialMonthStart", ArcanumLineIcons.Repeat, green, badge = "Dia ${financialMonthStart.toString().padStart(2, '0')}") { sheet = "month" },
            onAddCategory?.let { SettingItem("Categorias", "Despesas e receitas", ArcanumLineIcons.List, amber, open = it) },
        ),
        "Dados" to listOfNotNull(
            onOpenData?.let { SettingItem("Backup e restauração", "Arquivo ZIP", ArcanumLineIcons.Shield, violet, open = it) },
            onOpenStorage?.let { SettingItem("Dados e aplicativo", "Armazenamento e diagnóstico", ArcanumLineIcons.Card, blue, open = it) },
            onOpenExports?.let { SettingItem("Exportar relatórios", "CSV e PDF no Extrato", ArcanumLineIcons.Chart, green, open = it) },
        ),
    )
    val colors = MaterialTheme.colorScheme
    val background = if (dark) Color(0xFF121015) else colors.background
    val surface = if (dark) Color(0xFF1B1820) else colors.surface
    val muted = if (dark) Color(0xFF9C95A6) else colors.onSurfaceVariant
    val foreground = if (dark) Color(0xFFF5F3F7) else colors.onSurface
    val border = if (dark) Color.White.copy(alpha = .06f) else colors.outlineVariant
    val search = query.trim()
    FinanceScreen(title = null, modifier = Modifier.background(background)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text("Ajustes", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = foreground)
            Surface(shape = CircleShape, color = violet.copy(alpha = .16f), border = BorderStroke(1.dp, violet.copy(alpha = .25f))) {
                Text("Offline", Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    fontSize = 11.sp, color = if (dark) violet else Color(0xFF5B21B6))
            }
        }
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
            shape = RoundedCornerShape(14.dp),
            placeholder = { Text("Buscar em ajustes…") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                focusedContainerColor = surface,
                unfocusedContainerColor = if (dark) Color(0xFF1F1B24) else surface,
                unfocusedBorderColor = border,
            ))
        if (search.isEmpty()) SettingsIdentity(financialMonthStart, theme)
        var hasMatches = false
        groups.forEach { (name, items) ->
            val visible = items.filter {
                search.isEmpty() || "$name ${it.title} ${it.detail}".contains(search, ignoreCase = true)
            }
            if (visible.isNotEmpty()) {
                hasMatches = true
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(name.uppercase(), Modifier.padding(start = 6.dp), color = muted, fontSize = 13.sp,
                        letterSpacing = .78.sp, fontWeight = FontWeight.SemiBold)
                    Surface(shape = RoundedCornerShape(18.dp), color = surface, border = BorderStroke(1.dp, border)) {
                        Column(Modifier.fillMaxWidth()) {
                            visible.forEachIndexed { index, item ->
                                if (index > 0) HorizontalDivider(Modifier.padding(start = 66.dp, end = 16.dp), color = border)
                                SettingsItemRow(item, foreground, muted, dark)
                            }
                        }
                    }
                }
            }
        }
        if (search.isEmpty()) {
            if (onOpenNavigation == null) navigationSettings()
            if (onOpenData == null) dataSettings()
            Text("Arcanum • Armazenamento local", Modifier.align(Alignment.CenterHorizontally),
                color = muted, fontSize = 12.sp)
        } else if (!hasMatches) Text("Nenhum ajuste encontrado", color = muted)
        error?.let { Text(it, color = colors.error) }
    }
    if (appearanceMenu) ArcanumSheet(
        onDismissRequest = { appearanceMenu = false },
        title = { Text("Editar aparência") },
        text = {
            listOfNotNull(
                SettingItem("Tema e cores", theme, ArcanumLineIcons.Settings, violet) {
                    appearanceMenu = false
                    editing = true
                },
                homeLayout?.let { layout ->
                    SettingItem("Layout da Home", layout.label, ArcanumLineIcons.List, violet) {
                        appearanceMenu = false
                        sheet = "home-layout"
                    }
                },
            SettingItem("Agenda da Home", if (agendaList) "Compromissos" else "Mensal",
                ArcanumLineIcons.Calendar, blue) { appearanceMenu = false; sheet = "home" },
            SettingItem("Kyu", if (mascotEnabled) "Ativo" else "Oculto", ArcanumLineIcons.Mark, pink, indicator = mascotEnabled) { appearanceMenu = false; sheet = "kyu" },
            onOpenNavigation?.let { SettingItem("Personalizar navegação", "Barra inferior", ArcanumLineIcons.Sliders, cyan, open = { appearanceMenu = false; it() }) },
            onOpenCharts?.let { open ->
                SettingItem("Gráficos e indicadores", "Pré-visualização", ArcanumLineIcons.Sliders, cyan) {
                    appearanceMenu = false
                    open()
                }
            },
            SettingItem("Estilo dos ícones", iconStyle.label,
                ArcanumLineIcons.Settings, violet) { appearanceMenu = false; sheet = "icons" },
            ).forEach { SettingsItemRow(it, foreground, muted, dark) }
        },
        confirmButton = { SheetButton(onClick = { appearanceMenu = false }) { Text("Fechar") } },
    )
    if (editing) AppearanceEditor(followsSystem, lightTheme, themeSeeds, semanticColors, { editing = false }) { system, light, day, night, semantic ->
        applyAppearance(system, light, day, night, semantic)
        editing = false
    }
    if (sheet != null) {
        val title = when (sheet) {
            "home-layout" -> "Layout da Home"
            "home" -> "Agenda da Home"
            "kyu" -> "Kyu"
            "icons" -> "Estilo dos ícones"
            else -> "Mês financeiro"
        }
        ArcanumSheet(onDismissRequest = { sheet = null }, title = { Text(title) }, text = {
            when (sheet) {
                "home-layout" -> Column {
                    HomeLayout.entries.forEach { option ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .selectable(homeLayout == option, role = Role.RadioButton) { onHomeLayout(option) },
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(option.label, Modifier.weight(1f))
                            if (homeLayout == option) Icon(Icons.Default.Check, "Selecionado")
                        }
                    }
                }
                "home" -> AlfaSegments(listOf("Mensal", "Compromissos"), if (agendaList) 1 else 0) {
                    onAgendaList(it == 1)
                }
                "icons" -> {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ArcanumIconStyle.entries.forEach { option ->
                            Row(
                                Modifier.fillMaxWidth().selectable(iconStyle == option, role = Role.RadioButton) { onIconStyleChange(option) }
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CompositionLocalProvider(LocalArcanumIconStyle provides option) {
                                    ArcanumGlassIcon(ArcanumLineIcons.Settings, 42.dp)
                                }
                                Text(option.label, Modifier.weight(1f))
                                if (iconStyle == option) Icon(Icons.Default.Check, contentDescription = "Selecionado")
                            }
                        }
                    }
                }
                "kyu" -> {
                    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.large) {
                        Column(Modifier.padding(12.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text("Mascote", style = MaterialTheme.typography.titleMedium)
                                    Text("Mostrar o Kyu na Home", style = MaterialTheme.typography.bodySmall)
                                }
                                Switch(checked = mascotEnabled, onCheckedChange = onMascotEnabled,
                                    modifier = Modifier.semantics { contentDescription = "Mostrar mascote" })
                            }
                            HorizontalDivider()
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Reduzir movimento do Kyu", Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium)
                                Switch(kyuReduceMotion, setKyuReduceMotion)
                            }
                        }
                    }
                    Text("Expressões", style = MaterialTheme.typography.titleMedium)
                    MascotMediaSettings(expressionEditor?.let { open ->
                        { expression -> sheet = null; open(expression) }
                    })
                }
                else -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center) {
                    TextButton(onClick = { onFinancialMonthStart(financialMonthStart - 1) },
                        enabled = financialMonthStart > 1) { Text("−") }
                    Text("Início no dia $financialMonthStart")
                    TextButton(onClick = { onFinancialMonthStart(financialMonthStart + 1) },
                        enabled = financialMonthStart < 31) { Text("+") }
                }
            }
        })
    }
}

private data class SettingItem(
    val title: String,
    val detail: String,
    val icon: ImageVector,
    val accent: Color,
    val indicator: Boolean? = null,
    val badge: String? = null,
    val open: () -> Unit,
)

@Composable
private fun SettingsItemRow(item: SettingItem, foreground: Color, muted: Color, dark: Boolean) {
    val tint = if (dark) item.accent else androidx.compose.ui.graphics.lerp(item.accent, Color.Black, .56f)
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = item.open)
        .heightIn(min = 62.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).background(item.accent.copy(alpha = .15f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center) {
            Icon(item.icon, null, Modifier.size(20.dp), tint = tint)
        }
        Column(Modifier.weight(1f)) {
            Text(item.title, color = foreground, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(item.detail, color = muted, fontSize = 12.5.sp)
        }
        item.indicator?.let { active -> Switch(checked = active, onCheckedChange = null) }
        item.badge?.let { badge ->
            Surface(shape = CircleShape, color = item.accent.copy(alpha = .12f)) {
                Text(badge, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), color = tint, fontSize = 11.sp)
            }
        }
        Icon(Icons.Default.KeyboardArrowRight, null, Modifier.size(20.dp), tint = muted)
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun SettingsIdentity(startDay: Int, theme: String) {
    val shape = RoundedCornerShape(22.dp)
    Surface(shape = shape, border = BorderStroke(1.dp, Color(0x2EC4B5FD))) {
        Column(Modifier.fillMaxWidth().background(
            Brush.linearGradient(listOf(Color(0xFF4C2A6B), Color(0xFF361D4E), Color(0xFF27153A)))
        ).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).background(Color.White.copy(alpha = .12f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center) {
                    Icon(ArcanumLineIcons.Settings, null, Modifier.size(26.dp), tint = Color(0xFFF3E8FF))
                }
                Column {
                    Text("Arcanum", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Organização financeira", color = Color(0xFFDDD6FE), fontSize = 13.sp)
                }
            }
            HorizontalDivider(color = Color.White.copy(alpha = .1f))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Dados locais", "Ciclo: Dia $startDay", "Tema: $theme").forEachIndexed { index, label ->
                    Row(Modifier.background(Color(0x59121015), CircleShape).padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (index == 0) Box(Modifier.size(6.dp).background(Color(0xFF34D399), CircleShape))
                        Text(label, color = Color(0xFFEDE9FE), fontSize = 11.5.sp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingsDestination(title: String, supporting: String, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(supporting, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.KeyboardArrowRight, contentDescription = null,
                modifier = Modifier.size(26.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun AppearanceEditor(system: Boolean, light: Boolean, seeds: Pair<Int, Int>, semantic: SemanticColors, close: () -> Unit,
    apply: (Boolean, Boolean, Int, Int, SemanticColors) -> Unit) {
    val deviceLight = !androidx.compose.foundation.isSystemInDarkTheme()
    var mode by rememberSaveable { mutableIntStateOf(if (system) 2 else if (light) 0 else 1) }
    var day by rememberSaveable { mutableIntStateOf(seeds.first) }
    var night by rememberSaveable { mutableIntStateOf(seeds.second) }
    var custom by rememberSaveable { mutableStateOf(false) }
    var dayRoles by rememberSaveable { mutableStateOf(semantic.light.encodeRoles()) }
    var nightRoles by rememberSaveable { mutableStateOf(semantic.dark.encodeRoles()) }
    var role by rememberSaveable { mutableStateOf(ColorRole.ACCENT) }
    var systemPreviewLight by rememberSaveable { mutableStateOf(deviceLight) }
    val previewLight = if (mode == 2) systemPreviewLight else mode == 0
    val seed = if (previewLight) day else night
    val overrides = decodeRoles(if (previewLight) dayRoles else nightRoles).orEmpty()
    fun override(value: Int?) {
        val next = if (value == null) overrides - role else overrides + (role to value)
        if (previewLight) dayRoles = next.encodeRoles() else nightRoles = next.encodeRoles()
    }
    fun choose(value: Int) { if (previewLight) day = value else night = value }
    val palettes = listOf("Linha" to DefaultAccent, "Original" to br.com.contasalfa.app.OriginalAccent, "Oceano" to 0xFF126E92.toInt(),
        "Ametista" to 0xFF9253AC.toInt(), "Floresta" to 0xFF228064.toInt(),
        "Grafite" to 0xFF626673.toInt(), "Âmbar" to 0xFFB17620.toInt())
    ArcanumSheet(onDismissRequest = close, title = { Text("Aparência") }, text = {
        AlfaSegments(listOf("Claro", "Escuro", "Sistema"), mode) { mode = it }
        if (mode == 2) {
            Text("Editar variante", style = MaterialTheme.typography.labelLarge)
            AlfaSegments(listOf("Paleta clara", "Paleta escura"), if (systemPreviewLight) 0 else 1) {
                systemPreviewLight = it == 0
            }
        }
        Text(if (previewLight) "Paleta do tema claro" else "Paleta do tema escuro")
        palettes.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (name, color) ->
                    ContasAlfaTheme(!previewLight, color) {
                        val colors = MaterialTheme.colorScheme
                        Surface(onClick = { choose(color) }, modifier = Modifier.weight(1f),
                            shape = MaterialTheme.shapes.medium, color = colors.background,
                            border = androidx.compose.foundation.BorderStroke(if (seed == color) 2.dp else 1.dp,
                                if (seed == color) colors.primary else colors.outlineVariant)) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Surface(color = colors.surfaceContainerHighest, shape = MaterialTheme.shapes.small) {
                                    Row(Modifier.fillMaxWidth().padding(8.dp)) {
                                        Surface(color = colors.primary, shape = CircleShape, modifier = Modifier.size(18.dp)) {}
                                    }
                                }
                                Text(name)
                            }
                        }
                    }
                }
            }
        }
        TextButton(onClick = { custom = !custom }) { Text(if (custom) "Recolher cores" else "Personalizar cores") }
        if (custom) {
            FilterChipRow(ColorRole.entries.map { it.label }, setOf(role.ordinal), onSelect = {
                role = ColorRole.entries[it]
            })
            val chosen = overrides[role]
            val swatches = listOf(0xFF6558BD, 0xFF126E92, 0xFF228064, 0xFFC54770, 0xFFB17620, 0xFF494954)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                swatches.forEach { value ->
                    val argb = value.toInt()
                    val hex = (argb and 0xFFFFFF).toString(16).uppercase().padStart(6, '0')
                    Box(Modifier.size(48.dp).selectable(chosen == argb, role = Role.RadioButton) { override(argb) }
                        .semantics { contentDescription = "Cor #$hex" }, contentAlignment = Alignment.Center) {
                        Surface(Modifier.size(32.dp), shape = CircleShape, color = Color(argb)) {
                            if (argb == chosen) Icon(Icons.Default.Check, null, tint = readableOn(Color(argb)))
                        }
                    }
                }
            }
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(chosen ?: seed, hsv)
            Text("Matiz de ${role.label.lowercase()}")
            Slider(value = hsv[0], onValueChange = {
                override(Color.hsv(it, hsv[1].coerceAtLeast(.40f), hsv[2].coerceAtLeast(.45f)).toArgb())
            }, valueRange = 0f..359f)
            TextButton(onClick = { override(null) }, enabled = chosen != null) { Text("Redefinir ${role.label.lowercase()}") }
            ContasAlfaTheme(!previewLight, seed, overrides) {
                val colors = MaterialTheme.colorScheme
                Surface(color = colors.background, shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.fillMaxWidth().padding(8.dp)) {
                        Surface(color = colors.surfaceContainer, shape = MaterialTheme.shapes.medium) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Entradas", color = roleColor(ColorRole.INCOME, colors.tertiary))
                                Text("Saídas", color = colors.error)
                                Text("Limite próximo", color = roleColor(ColorRole.WARNING, colors.error))
                                Text("Meta", color = roleColor(ColorRole.GOAL, colors.tertiary))
                                Text("Arco", color = roleColor(ColorRole.ARC, colors.primary))
                                Text("Ação principal", color = colors.primary)
                            }
                        }
                    }
                }
            }
        }
        TextButton(onClick = {
            mode = 1
            systemPreviewLight = deviceLight
            day = DefaultAccent
            night = DefaultAccent
            dayRoles = ""
            nightRoles = ""
        }) { Text("Restaurar aparência original") }
    }, confirmButton = {
        SheetButton(onClick = { apply(mode == 2, if (mode == 2) deviceLight else previewLight, day, night, SemanticColors(decodeRoles(dayRoles).orEmpty(), decodeRoles(nightRoles).orEmpty())) }) { Text("Aplicar aparência") }
    }, dismissButton = { TextButton(onClick = close) { Text("Cancelar") } })
}

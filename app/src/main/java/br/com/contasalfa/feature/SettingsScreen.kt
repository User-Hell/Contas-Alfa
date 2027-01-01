package br.com.contasalfa.feature

import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.liveRegion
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
    onOpenFixed: (() -> Unit)? = null,
    onOpenStorage: (() -> Unit)? = null,
    onOpenExports: (() -> Unit)? = null,
    onAddCategory: (() -> Unit)? = null,
    onOpenNavigation: (() -> Unit)? = null,
    notificationConfig: br.com.contasalfa.tools.ToolSettings? = null,
    onNotificationChange: (br.com.contasalfa.tools.ToolSetting, Boolean) -> Unit = { _, _ -> },
    onLeadDays: (Int) -> Unit = {},
    onReminderTime: (Int) -> Unit = {},
    onOpenDiagnostics: (() -> Unit)? = null,
    onIconStyleChange: (ArcanumIconStyle) -> Unit = {},
    homeLayout: HomeLayout? = null,
    onHomeLayout: (HomeLayout) -> Unit = {},
    onOpenCharts: (() -> Unit)? = null,
    previewHome: (() -> Unit)? = null,
    currentKyu: @Composable () -> Triple<br.com.contasalfa.mascot.MascotPresentation, br.com.contasalfa.mascot.AvatarStyle, String>? = { null },
    back: (() -> Unit)? = null,
    tools: (() -> Unit)? = null,
) {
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
    if (editing) {
        androidx.activity.compose.BackHandler { editing = false }
        AppearanceEditor(followsSystem, lightTheme, themeSeeds, semanticColors, tools, { editing = false }) { system, light, day, night, semantic ->
            applyAppearance(system, light, day, night, semantic)
            editing = false
        }
        return
    }
    if (sheet == "notices" && notificationConfig != null) {
        NotificationPreferences(notificationConfig, onNotificationChange, onLeadDays, onReminderTime, { sheet = null }, tools)
        return
    }
    if (sheet == "preferences") {
        androidx.activity.compose.BackHandler { sheet = null }
        FinanceScreen(title = null) {
            ReferenceHeader({ sheet = null }, tools) { Text("Preferências gerais", style = MaterialTheme.typography.titleMedium) }
            var showPeriod by rememberSaveable { mutableStateOf(false) }
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    SettingsDestination("Períodos e datas", "Dia $financialMonthStart do mês financeiro") {
                        showPeriod = !showPeriod
                    }
                    if (showPeriod) {
                        val period = br.com.contasalfa.finance.FinancialMonth(br.com.contasalfa.DemoEnvironment.month(), financialMonthStart)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onFinancialMonthStart(financialMonthStart - 1) },
                                modifier = Modifier.size(48.dp).semantics { contentDescription = "Dia anterior" },
                                enabled = financialMonthStart > 1, contentPadding = PaddingValues(0.dp)) { Text("−") }
                            Text("Início no dia $financialMonthStart", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            OutlinedButton(onClick = { onFinancialMonthStart(financialMonthStart + 1) },
                                modifier = Modifier.size(48.dp).semantics { contentDescription = "Próximo dia" },
                                enabled = financialMonthStart < 31, contentPadding = PaddingValues(0.dp)) { Text("+") }
                        }
                        AmountLine(monthLabel(period.competence), period.start.format(transactionDateFormat),
                            "Até ${period.endExclusive.minusDays(1).format(transactionDateFormat)}")
                        if (financialMonthStart > 28) ReadingNote("Nos meses mais curtos, o início se ajusta ao último dia disponível.")
                    }
                    onOpenFixed?.let { HorizontalDivider(); SettingsDestination("Compromissos financeiros", "Fixos e recorrências", it) }
                    onAddCategory?.let { HorizontalDivider(); SettingsDestination("Categorias", "Despesas e receitas", it) }
                    onOpenDiagnostics?.let { HorizontalDivider(); SettingsDestination("Análises e diagnóstico", "Indicadores e sensibilidade", it) }
                    onOpenNavigation?.let { HorizontalDivider(); SettingsDestination("Interface e acessibilidade", "Navegação e nomes dos destinos", it) }
                    onOpenStorage?.let { HorizontalDivider(); SettingsDestination("Dados e utilitários", "Armazenamento e diagnóstico", it) }
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        return
    }
    if (sheet == "kyu") {
        androidx.activity.compose.BackHandler { sheet = null }
        FinanceScreen(title = null) {
            ReferenceHeader({ sheet = null }, tools) { Text("Central do Kyu", style = MaterialTheme.typography.titleMedium) }
            val current = currentKyu()
            current?.let { (presentation, avatar, phrase) ->
                FinanceCard {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        br.com.contasalfa.mascot.MascotAvatar(presentation, Modifier.size(96.dp), framed = false, style = avatar)
                        Text(phrase, fontSize = 13.sp, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        expressionEditor?.let { open ->
                            androidx.compose.material3.Button(onClick = { sheet = null; open(presentation.expression) }) {
                                Text("Editar expressão e frases")
                            }
                        }
                    }
                }
            }
            Text("Cinco expressões", style = MaterialTheme.typography.titleSmall)
            FinanceCard {
                MascotMediaSettings(expressionEditor?.let { open ->
                    { expression -> sheet = null; open(expression) }
                }, active = current?.first?.expression)
            }
            FinanceCard {
                KyuPreference("Mostrar mascote", "Mostrar o Kyu na Home", mascotEnabled, onMascotEnabled)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                KyuPreference("Reduzir movimento do Kyu", null, kyuReduceMotion, setKyuReduceMotion)
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        return
    }
    if (sheet == "home-layout") {
        androidx.activity.compose.BackHandler { sheet = null }
        FinanceScreen(title = null) {
            ReferenceHeader({ sheet = null }, tools) {
                Text("Tela Inicial", style = MaterialTheme.typography.titleMedium)
            }
            Text("Escolha o destaque da tela inicial", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            HomeLayout.entries.forEach { option ->
                val active = homeLayout == option
                Surface(Modifier.fillMaxWidth().selectable(active, role = Role.RadioButton) { onHomeLayout(option) },
                    shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LayoutThumbnail(option, active)
                            Spacer(Modifier.width(10.dp))
                            Text(when (option) {
                                HomeLayout.ESSENTIAL -> "Original · Essencial"
                                HomeLayout.BENTO -> "A · Bento"
                                HomeLayout.AGENDA -> "B · Agenda"
                                HomeLayout.ANALYTICAL -> "D · Analítico"
                            }, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                            if (active) Text("Ativo", Modifier.background(br.com.contasalfa.app.incomeAccent().copy(alpha = .12f),
                                RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
                                color = br.com.contasalfa.app.incomeAccent(), style = MaterialTheme.typography.labelSmall)
                        }
                        Text(when (option) {
                            HomeLayout.ESSENTIAL -> "Saldo em destaque, Kyu, previsão do mês, atalhos e compromissos."
                            HomeLayout.BENTO -> "Fatura, vencimentos e indicadores em blocos compactos para acompanhar o mês."
                            HomeLayout.AGENDA -> "Calendário mensal com compromissos e vencimentos por dia."
                            HomeLayout.ANALYTICAL -> "Fluxo, limites e comparações financeiras para acompanhar tendências do mês."
                        }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            SheetButton(onClick = { sheet = null; previewHome?.invoke() }) {
                Text(if (previewHome == null) "Voltar aos ajustes" else "Visualizar na Home")
            }
        }
        return
    }
    val groups = listOf(
        "Personalização" to listOfNotNull(
            SettingItem("Aparência", "$theme · Tema e paletas completas", ArcanumLineIcons.Settings, violet) { editing = true },
            homeLayout?.let { layout ->
                SettingItem("Tela inicial", layout.label, ArcanumLineIcons.List, violet) { sheet = "home-layout" }
            },
            onOpenCharts?.let { open ->
                SettingItem("Gráficos e indicadores", "Famílias e animações", ArcanumLineIcons.Sliders, cyan, open = open)
            },
            SettingItem("Kyu", if (mascotEnabled) "5 expressões e frases" else "Oculto", ArcanumLineIcons.Mark, pink) { sheet = "kyu" },
            onOpenNavigation?.let { open ->
                SettingItem("Navegação", "Barra flutuante ou integrada", ArcanumLineIcons.Sliders, cyan, open = open)
            },
        ),
        "Preferências financeiras" to listOfNotNull(
            SettingItem("Mês financeiro", "Início no dia $financialMonthStart", ArcanumLineIcons.Repeat, green, badge = "Dia ${financialMonthStart.toString().padStart(2, '0')}") { sheet = "month" },
            SettingItem("Preferências gerais", "Períodos e datas", ArcanumLineIcons.Sliders, green) { sheet = "preferences" },
            onOpenDiagnostics?.let { SettingItem("Análises e diagnóstico", "Indicadores e sensibilidade", ArcanumLineIcons.Chart, cyan, open = it) },
            onAddCategory?.let { SettingItem("Categorias", "Despesas e receitas", ArcanumLineIcons.List, amber, open = it) },
        ),
        "Experiência" to listOfNotNull(
            notificationConfig?.let { SettingItem("Notificações", "Lembretes e alertas locais", ArcanumLineIcons.Calendar, blue) { sheet = "notices" } },
            SettingItem("Agenda da Home", if (agendaList) "Compromissos" else "Mensal", ArcanumLineIcons.Calendar, blue) { sheet = "home" },
            SettingItem("Estilo dos ícones", iconStyle.label, ArcanumLineIcons.Settings, violet) { sheet = "icons" },
        ),
        "Dados" to listOfNotNull(
            onOpenData?.let { SettingItem("Backup e restauração", "Arquivo ZIP", ArcanumLineIcons.Shield, violet, open = it) },
            onOpenStorage?.let { SettingItem("Dados e aplicativo", "Armazenamento e diagnóstico", ArcanumLineIcons.Card, blue, open = it) },
            onOpenExports?.let { SettingItem("Exportar relatórios", "CSV e PDF no Extrato", ArcanumLineIcons.Chart, green, open = it) },
        ),

    )
    val colors = MaterialTheme.colorScheme
    val background = colors.background
    val surface = colors.surface
    val muted = colors.onSurfaceVariant
    val foreground = colors.onSurface
    val border = colors.outlineVariant
    fun searchable(text: String) = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD)
        .filterNot { it.category == CharCategory.NON_SPACING_MARK }
    val search = searchable(query.trim())
    FinanceScreen(title = null, modifier = Modifier.background(background)) {
        val panels = rememberScreenModules(*groups.map { it.first }.toTypedArray())
        panels.Header("Central de Ajustes", section = "Preferências") {
            ReferenceHeader(back, tools) { Text("Central de Ajustes", style = MaterialTheme.typography.titleMedium) }
        }
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
            shape = RoundedCornerShape(14.dp),
            placeholder = { Text("Buscar em ajustes…") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = if (query.isEmpty()) null else ({
                androidx.compose.material3.IconButton(onClick = { query = "" }) {
                    Icon(Icons.Default.Close, contentDescription = "Limpar busca")
                }
            }),
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                focusedContainerColor = surface,
                unfocusedContainerColor = surface,
                unfocusedBorderColor = border,
            ))
        if (search.isEmpty()) SettingsIdentity()
        var hasMatches = false
        val order = if (search.isEmpty()) panels.visible else groups.indices.toList()
        order.forEach { group ->
            val (name, items) = groups[group]
            val visible = items.filter {
                search.isEmpty() || searchable("$name ${it.title} ${it.detail}").contains(search, ignoreCase = true)
            }
            if (visible.isNotEmpty()) {
                hasMatches = true
                panels.Block(group) {
                    SectionLabel(name,visible.size)
                    Surface(shape = RoundedCornerShape(18.dp), color = surface, border = BorderStroke(1.dp, border)) {
                        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp, horizontal = 14.dp)) {
                            visible.forEachIndexed { index, item ->
                                if (index > 0) HorizontalDivider(color = border)
                                SettingsItemRow(item, foreground, muted, dark, index == 0, index == visible.lastIndex)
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
        } else if (!hasMatches) FinanceCard {
            Text("Nenhum ajuste encontrado", style = MaterialTheme.typography.titleSmall)
            Text("Experimente um termo mais curto ou procure pelo nome da seção.",
                style = MaterialTheme.typography.bodySmall, color = muted)
            ContextAction({ query = "" }) { Text("Ver todos os ajustes") }
        }
        error?.let { Text(it, color = colors.error) }
    }
    if (sheet != null) {
        val title = when (sheet) {
            "home" -> "Agenda da Home"
            "icons" -> "Estilo dos ícones"
            else -> "Mês financeiro"
        }
        ArcanumSheet(onDismissRequest = { sheet = null }, title = { Text(title) }, text = {
            when (sheet) {
                "home" -> {
                    listOf("Mensal" to "Ver os dias na grade do mês", "Compromissos" to "Consultar os eventos em lista")
                        .forEachIndexed { index, (label, detail) ->
                            val active = agendaList == (index == 1)
                            Surface(color = if (active) colors.primary else colors.surface,
                                contentColor = if (active) colors.onPrimary else colors.onSurface,
                                border = if (active) null else BorderStroke(1.dp, colors.outlineVariant),
                                shape = RoundedCornerShape(16.dp)) {
                                Row(Modifier.fillMaxWidth().selectable(active, role = Role.RadioButton) {
                                    onAgendaList(index == 1)
                                }.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Icon(if (index == 0) ArcanumLineIcons.Calendar else ArcanumLineIcons.List, null)
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(label, style = MaterialTheme.typography.titleSmall)
                                        Text(detail, style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (active) Icon(Icons.Default.Check, "Selecionado")
                                }
                            }
                        }
                }
                "icons" -> {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ArcanumIconStyle.entries.forEach { option ->
                            val chosen = iconStyle == option
                            Surface(
                                color = if (chosen) colors.primary else colors.surface,
                                contentColor = if (chosen) colors.onPrimary else colors.onSurface,
                                shape = RoundedCornerShape(14.dp),
                                border = if (chosen) null else BorderStroke(1.dp, colors.outlineVariant),
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().selectable(chosen, role = Role.RadioButton) { onIconStyleChange(option) }
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    CompositionLocalProvider(LocalArcanumIconStyle provides option) {
                                        ArcanumGlassIcon(ArcanumLineIcons.Settings, 42.dp)
                                    }
                                    Text(option.label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                    if (chosen) Icon(Icons.Default.Check, contentDescription = "Selecionado")
                                }
                            }
                        }
                    }
                }
                else -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Primeiro dia do mês financeiro", style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterHorizontally))
                    Surface(color = colors.surfaceContainerHigh, shape = RoundedCornerShape(18.dp)) {
                        Row(Modifier.fillMaxWidth().padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            ContextAction(onClick = { onFinancialMonthStart(financialMonthStart - 1) },
                                modifier = Modifier.width(48.dp).semantics { contentDescription = "Dia anterior" },
                                enabled = financialMonthStart > 1, contentPadding = PaddingValues(0.dp)) { Text("−") }
                            Text("Dia $financialMonthStart", Modifier.weight(1f).semantics {
                                liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite
                            }, style = MaterialTheme.typography.titleMedium,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            ContextAction(onClick = { onFinancialMonthStart(financialMonthStart + 1) },
                                modifier = Modifier.width(48.dp).semantics { contentDescription = "Próximo dia" },
                                enabled = financialMonthStart < 31, contentPadding = PaddingValues(0.dp)) { Text("+") }
                        }
                    }
                    val period = br.com.contasalfa.finance.FinancialMonth(br.com.contasalfa.DemoEnvironment.month(), financialMonthStart)
                    FormLabel(monthLabel(period.competence), ArcanumLineIcons.Calendar)
                    OverviewLine("Início", "", period.start.format(transactionDateFormat))
                    OverviewLine("Último dia", "", period.endExclusive.minusDays(1).format(transactionDateFormat))
                    if (financialMonthStart > 28) ReadingNote("Nos meses mais curtos, o início se ajusta ao último dia disponível.")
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
private fun SettingsItemRow(item: SettingItem, foreground: Color, muted: Color, dark: Boolean, first: Boolean, last: Boolean) {
    val tint = if (dark) item.accent else androidx.compose.ui.graphics.lerp(item.accent, Color.Black, .56f)
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = item.open)
        .heightIn(min = 48.dp).padding(top = if (first) 2.dp else 11.dp, bottom = if (last) 2.dp else 11.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(shape=MaterialTheme.shapes.extraSmall,color=tint.copy(alpha=.12f)) {
            Box(Modifier.size(36.dp),contentAlignment=Alignment.Center) { Icon(item.icon,null,Modifier.size(19.dp),tint=tint) }
        }
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
            Text(item.title, color = foreground, style=MaterialTheme.typography.titleSmall)
            Text(item.detail, color = muted, fontSize = 12.sp, lineHeight = 16.sp)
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

@Composable
private fun SettingsIdentity() {
    val colors = MaterialTheme.colorScheme
    FinanceCard {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).background(colors.primary, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center) {
                Text("A", color = colors.onPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            Column {
                Text("Arcanum", style = MaterialTheme.typography.titleMedium)
                Text("100% offline · Sem envio de dados", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun SettingsDestination(title: String, supporting: String, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 13.5.sp, lineHeight = 18.sp)
                Text(supporting, fontSize = 12.sp, lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.KeyboardArrowRight, contentDescription = null,
                modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AppearanceEditor(system: Boolean, light: Boolean, seeds: Pair<Int, Int>, semantic: SemanticColors, tools: (() -> Unit)?, close: () -> Unit,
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
    val palettes = br.com.contasalfa.app.referenceSwatches.map { it.name to it.seed } + listOf("Oceano" to 0xFF126E92.toInt(),
        "Ametista" to 0xFF9253AC.toInt(), "Floresta" to 0xFF228064.toInt(),
        "Grafite" to 0xFF626673.toInt(), "Âmbar" to 0xFFB17620.toInt())
    FinanceScreen(title = null) {
        ReferenceHeader(close, tools) { Text("Aparência e Paletas", style = MaterialTheme.typography.titleMedium) }
        val modeOrder = listOf(1, 0, 2)
        AlfaSegments(listOf("Escuro", "Claro", "Sistema"), modeOrder.indexOf(mode)) { mode = modeOrder[it] }
        if (mode == 2) {
            Text("Editar variante", style = MaterialTheme.typography.labelLarge)
            AlfaSegments(listOf("Paleta clara", "Paleta escura"), if (systemPreviewLight) 0 else 1) {
                systemPreviewLight = it == 0
            }
        }
        PanelTitle("Paletas do Arcanum", ArcanumLineIcons.Sliders)
        val currentPalette = palettes.firstOrNull { it.second == seed }?.first ?: "Personalizada"
        StatusMark("${if (previewLight) "Clara" else "Escura"} · $currentPalette")
        val shell = MaterialTheme.colorScheme
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            palettes.chunked(2).forEachIndexed { index, row ->
                if (index * 2 == br.com.contasalfa.app.referenceSwatches.size) {
                    Text("Outras paletas", style = MaterialTheme.typography.titleSmall)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (name, color) ->
                        val sample = remember(color, previewLight) { br.com.contasalfa.app.appColorScheme(color, !previewLight) }
                        Surface(onClick = { choose(color) }, modifier = Modifier.weight(1f).semantics { selected = seed == color },
                            shape = RoundedCornerShape(14.dp), color = shell.surface,
                            border = BorderStroke(1.dp, if (seed == color) shell.primary else shell.outlineVariant)) {
                            Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), horizontalAlignment = Alignment.Start,
                                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    listOf(sample.background, sample.surface, sample.primary).forEach { swatch ->
                                        Surface(color = swatch, shape = RoundedCornerShape(6.dp), border = BorderStroke(1.dp, shell.outlineVariant), modifier = Modifier.size(18.dp)) {}
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(name, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                                    if (seed == color) Icon(ArcanumLineIcons.Check, null, Modifier.size(16.dp), tint = shell.primary)
                                }
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        androidx.compose.material3.FilledTonalButton(modifier = Modifier.fillMaxWidth(), onClick = { custom = !custom }) { Text(if (custom) "Recolher cores" else "Personalizar cores") }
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
            ContextAction(onClick = { override(null) }, enabled = chosen != null) { Text("Redefinir ${role.label.lowercase()}") }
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
        ContextAction(onClick = {
            mode = 1
            systemPreviewLight = deviceLight
            day = DefaultAccent
            night = DefaultAccent
            dayRoles = ""
            nightRoles = ""
        }) { Text("Restaurar aparência original") }
        SheetButton(onClick = { apply(mode == 2, if (mode == 2) deviceLight else previewLight, day, night, SemanticColors(decodeRoles(dayRoles).orEmpty(), decodeRoles(nightRoles).orEmpty())) }) { Text("Aplicar aparência") }
        ContextAction(onClick = close) { Text("Cancelar") }
    }
}

@Composable
private fun KyuPreference(label: String, hint: String?, active: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(active, role = Role.Switch, onValueChange = change)
        .heightIn(min = 56.dp).padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            hint?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Switch(active, onCheckedChange = null)
    }
}

@Composable
private fun LayoutThumbnail(layout: HomeLayout, selected: Boolean) {
    val colors = MaterialTheme.colorScheme
    val ink = if (selected) colors.primary else colors.onSurfaceVariant
    androidx.compose.foundation.Canvas(Modifier.size(42.dp).background(ink.copy(alpha = .08f),
        RoundedCornerShape(11.dp)).padding(7.dp)) {
        val u = size.width / 28
        fun tile(x: Int, y: Int, w: Int, h: Int, opacity: Float = 1f) {
            drawRoundRect(ink.copy(alpha = opacity), androidx.compose.ui.geometry.Offset(x*u, y*u),
                androidx.compose.ui.geometry.Size(w*u, h*u), androidx.compose.ui.geometry.CornerRadius(1.5f*u))
        }
        when (layout) {
            HomeLayout.ESSENTIAL -> {
                tile(0, 2, 28, 13)
                tile(0, 18, 21, 3, .55f)
                tile(0, 24, 15, 3, .4f)
            }
            HomeLayout.BENTO -> {
                tile(0, 0, 12, 16)
                tile(15, 0, 13, 8, .65f)
                tile(15, 11, 13, 17, .45f)
                tile(0, 19, 12, 9, .65f)
            }
            HomeLayout.AGENDA -> {
                tile(0, 1, 28, 4)
                repeat(12) { tile(it%4*7, 8+it/4*7, 5, 5, if (it == 6) 1f else .45f) }
            }
            HomeLayout.ANALYTICAL -> listOf(9, 18, 13, 25).forEachIndexed { i, h ->
                tile(i*7, 27-h, 5, h, if (i == 3) 1f else .55f)
            }
        }
    }
}

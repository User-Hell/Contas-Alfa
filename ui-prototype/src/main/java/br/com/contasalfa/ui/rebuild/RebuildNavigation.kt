package br.com.contasalfa.ui.rebuild

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private val primaryRoutes = listOf("Home", "Extrato", "Planejar", "Compras")
private val financeRoutes = listOf("Cartões", "Fixos", "Limites", "Metas", "Reserva")
private val insightRoutes = listOf("Análises", "Calendário", "Projeções", "Simulador", "Diagnóstico")
private val navChoices = primaryRoutes + financeRoutes + insightRoutes
private val glyphs = mapOf("Home" to "⌂", "Extrato" to "≡", "Planejar" to "◎", "Compras" to "▣",
    "Cartões" to "▰", "Fixos" to "◷", "Limites" to "◔", "Metas" to "✦", "Reserva" to "◇",
    "Análises" to "◒", "Calendário" to "▦", "Projeções" to "↗", "Simulador" to "⇆", "Diagnóstico" to "✚", "Ajustes" to "⚙")

@Composable internal fun RebuildApp() {
    var stack by rememberSaveable { mutableStateOf(arrayListOf("Home")) }
    val current = stack.last()
    fun open(route: String) {
        if (route in primaryRoutes) stack = if (route == "Home") arrayListOf("Home") else arrayListOf("Home", route)
        else if (route != current) stack = ArrayList(stack + route)
    }
    fun back() { if (stack.size > 1) stack = ArrayList(stack.dropLast(1)) }
    var org by rememberSaveable { mutableStateOf(true) }
    var intelligence by rememberSaveable { mutableStateOf(true) }
    var tabs by rememberSaveable { mutableStateOf(ArrayList(primaryRoutes)) }
    var preset by rememberSaveable { mutableIntStateOf(0) }
    var customSections by rememberSaveable {
        mutableStateOf(ArrayList(presets.indices.map { defaultHomeSections(it).joinToString("|") }))
    }
    val sections = customSections[preset].split('|').filter(String::isNotBlank)
    fun updateSections(values: List<String>) {
        customSections = ArrayList(customSections).apply { set(preset, values.joinToString("|")) }
    }
    var theme by rememberSaveable { mutableIntStateOf(1) }
    var palette by rememberSaveable { mutableIntStateOf(0) }
    var floating by rememberSaveable { mutableStateOf(false) }
    var names by rememberSaveable { mutableStateOf(true) }
    var activeExpression by rememberSaveable { mutableIntStateOf(0) }
    var phrases by rememberSaveable { mutableStateOf(arrayListOf("Você está dentro do ritmo do mês.",
        "Hora de olhar o planejamento.", "Vamos rever os gastos.", "Atenção aos compromissos.", "Vamos retomar com calma.")) }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val drawerScroll = rememberScrollState()
    LaunchedEffect(drawer.currentValue) {
        if (drawer.currentValue == DrawerValue.Closed) drawerScroll.scrollTo(0)
    }
    BackHandler(drawer.isOpen || stack.size > 1) {
        if (drawer.isOpen) scope.launch { drawer.close() } else back()
    }
    val dark = theme == 1 || theme == 2 && isSystemInDarkTheme()
    val accent = paletteDark[palette]
    val background = paletteBackgrounds[palette]
    val scheme = if (dark) darkColorScheme(primary = accent, onPrimary = Night, background = background,
        surface = background, onSurface = Ink, onSurfaceVariant = Muted,
        surfaceContainer = if (palette == 0) Panel else lerp(background, accent, .12f),
        surfaceContainerHigh = if (palette == 0) Input else lerp(background, accent, .20f),
        outline = Muted, outlineVariant = Input, error = Expense, onError = Night)
    else lightColorScheme(primary = accent.blendForLight(), onPrimary = Color.White,
        background = Color(0xFFF6F7FB), surface = Color(0xFFF6F7FB), surfaceContainer = Color.White,
        surfaceContainerHigh = Color(0xFFE7EAF3), onSurface = Color(0xFF191C22), onSurfaceVariant = Color(0xFF4D5566))
    MaterialTheme(colorScheme = scheme) {
        ModalNavigationDrawer(drawerState = drawer, drawerContent = {
            ModalDrawerSheet(drawerContainerColor = scheme.surface, modifier = Modifier.widthIn(max = 340.dp)) {
                Column(Modifier.fillMaxWidth().verticalScroll(drawerScroll).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Arcanum", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                        TextButton(onClick = { scope.launch { drawer.close() } }) { Text("Fechar") }
                    }
                    Plate { Text("Disponível no mês", color = scheme.onSurfaceVariant); Text(money(samples[1].planned), style = MaterialTheme.typography.headlineSmall) }
                    val go: (String) -> Unit = { route -> open(route); scope.launch { drawer.close() } }
                    primaryRoutes.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { route ->
                                Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                                    .background(if (route == current) accent.copy(alpha = .20f) else scheme.surfaceContainer)
                                    .clickable { go(route) }.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(glyphs.getValue(route), color = scheme.primary)
                                    Text(route)
                                }
                            }
                        }
                    }
                    DrawerGroup("Organização financeira", org, { org = !org }, financeRoutes, current, go)
                    DrawerGroup("Inteligência financeira", intelligence, { intelligence = !intelligence }, insightRoutes, current, go)
                    Plate { RouteRow("Ajustes", "⚙") { go("Ajustes") } }
                }
            }
        }) {
            Surface(Modifier.fillMaxSize(), color = scheme.background) {
                Column(Modifier.fillMaxSize().navigationBarsPadding()) {
                    Box(Modifier.weight(1f)) {
                        when (current) {
                            "Home" -> DemoHome(preset, { scope.launch { drawer.open() } }, { theme = if (dark) 0 else 1 }, ::open, phrases[activeExpression], sections, kyuPortraits[activeExpression])
                            "Extrato" -> LedgerComposition()
                            "Cartões" -> WalletComposition(::back)
                            "Planejar" -> PlanComposition(::back, { open("Limites") }, { open(if (it) "Reserva" else "Metas") }, ::open)
                            "Limites" -> LimitsComposition(::back)
                            "Metas" -> GoalsComposition(::back)
                            "Reserva" -> ReserveComposition(::back)
                            "Compras" -> DemoShopping(::back, ::open)
                            "Calendário" -> DemoCalendar(::back, ::open)
                            "Fixos", "Assinaturas" -> DemoRecurring(current == "Assinaturas", ::back, ::open)
                            "Análises", "Diagnóstico" -> DemoAnalysis(current == "Diagnóstico", ::back, ::open)
                            "Projeções", "Simulador" -> DemoProjection(current == "Simulador", ::back, ::open)
                            "Backup", "Dados e aplicativo" -> DemoBackup(current != "Backup", ::back, ::open)
                            "Receita", "Gasto" -> key(current) { LedgerComposition(current) }
                            else -> DemoSettings(current, ::back, ::open,
                                tabs, { tabs = ArrayList(it) }, floating, { floating = it }, names, { names = it },
                                preset, { preset = it }, theme, { theme = it }, palette, { palette = it }, phrases, { i, line -> phrases = ArrayList(phrases).apply { set(i, line) } }, activeExpression,
                                { activeExpression = it }, sections, ::updateSections)
                        }
                    }
                    val shape = RoundedCornerShape(22.dp)
                    Column(Modifier.padding(horizontal = if (floating) 12.dp else 0.dp, vertical = if (floating) 7.dp else 0.dp)
                        .then(if (floating) Modifier.clip(shape).background(scheme.surfaceContainer).border(1.dp, scheme.outlineVariant, shape)
                        else Modifier.background(scheme.surface))) {
                        if (!floating) HorizontalDivider(color = scheme.outlineVariant)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            tabs.forEach { route ->
                                val active = route == current || route == "Planejar" && current in listOf("Limites", "Metas", "Reserva")
                                Column(Modifier.weight(1f).heightIn(min = 53.dp).semantics { selected = active; contentDescription = route }
                                    .clickable(role = Role.Tab) { open(route) }.padding(vertical = 5.dp, horizontal = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                    val tint = if (active) scheme.primary else scheme.onSurfaceVariant
                                    Text(glyphs[route] ?: "•", color = tint)
                                    if (names) Text(route, color = tint, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun Color.blendForLight() = lerp(this, Color(0xFF18243C), .55f)
@Composable private fun DrawerGroup(title: String, expanded: Boolean, toggle: () -> Unit,
    destinations: List<String>, current: String, go: (String) -> Unit) {
    Plate {
        RouteRow(title, if (expanded) "⌃" else "⌄", toggle)
        if (expanded) destinations.forEach { route ->
            val active = route == current
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .background(if (active) MaterialTheme.colorScheme.primary.copy(alpha = .16f) else Color.Transparent)
                .clickable { go(route) }.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center) { Text(glyphs[route] ?: "•", color = MaterialTheme.colorScheme.primary) }
                Text(if (route == "Fixos") "Fixos e recorrências" else route)
            }
        }
    }
}
@Composable internal fun RouteRow(title: String, supporting: String = "›", onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 45.dp).clickable(onClick = onClick).padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(supporting, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable internal fun DemoSettings(
    route: String, back: () -> Unit, open: (String) -> Unit,
    tabs: List<String>, setTabs: (List<String>) -> Unit, floating: Boolean, setFloating: (Boolean) -> Unit,
    names: Boolean, setNames: (Boolean) -> Unit, preset: Int, setPreset: (Int) -> Unit,
    theme: Int, setTheme: (Int) -> Unit, palette: Int, setPalette: (Int) -> Unit,
    phrases: List<String>, setPhrase: (Int, String) -> Unit, activeExpression: Int,
    setActiveExpression: (Int) -> Unit, sections: List<String>, setSections: (List<String>) -> Unit
) {
    var expression by rememberSaveable { mutableIntStateOf(activeExpression) }
    val phrase = phrases[expression]
    var draftPhrase by rememberSaveable(expression, phrase) { mutableStateOf(phrase) }
    var reminders by rememberSaveable { mutableStateOf(true) }
    var appearance by rememberSaveable { mutableIntStateOf(0) }
    val scheme = MaterialTheme.colorScheme
    RebuildScroll {
        RebuildTitle(route, back)
        when (route) {
            "Ajustes" -> {
                Plate { Text("Arcanum", style = MaterialTheme.typography.headlineSmall); Text("Protótipo visual") }
                listOf(
                    "Personalização" to listOf("Aparência", "Tela inicial", "Kyu", "Navegação"),
                    "Preferências financeiras" to listOf("Períodos e datas", "Comportamento financeiro", "Categorias", "Análises e diagnóstico"),
                    "Experiência" to listOf("Interface e acessibilidade", "Sons e vibrações", "Notificações"),
                    "Dados" to listOf("Backup", "Dados e aplicativo")
                ).forEach { (title, items) -> Plate {
                    Text(title, color = scheme.onSurfaceVariant)
                    items.forEach { item -> RouteRow(item) { open(item) } }
                } }
            }
            "Aparência" -> {
                RebuildPills(listOf("Claro", "Escuro", "Sistema"), theme, setTheme)
                Text("Paletas", style = MaterialTheme.typography.titleMedium)
                paletteNames.indices.chunked(3).forEach { group ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        group.forEach { index ->
                            val shape = RoundedCornerShape(14.dp)
                            Column(Modifier.weight(1f).clip(shape).background(paletteBackgrounds[index])
                                .then(if (palette == index) Modifier.border(1.dp, paletteDark[index], shape) else Modifier)
                                .clickable { setPalette(index) }.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.fillMaxWidth().height(22.dp).clip(shape).background(paletteDark[index]))
                                Text(paletteNames[index], color = Ink, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
                Plate { Text("Prévia"); Meter(.6f, scheme.primary); LineItem("Receita", "+R$ 1.000", Income); LineItem("Gasto", "−R$ 350", Expense) }
                TextButton({ setPalette(0); setTheme(1) }) { Text("Redefinir") }
            }
            "Tela inicial" -> {
                presets.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { name ->
                            val i = presets.indexOf(name)
                            Box(Modifier.weight(1f).clickable { setPreset(i) }) { Plate(if (i == preset) scheme.primary.copy(alpha = .18f) else scheme.surfaceContainer) {
                                if (i == 0 || i == 3) Donut(listOf(6f, 4f), listOf(Accent, Input), "", Modifier.size(40.dp))
                                else { Meter(.5f, Accent); Meter(.73f, Income) }
                                Text(name)
                            } }
                        }
                    }
                }
                RouteRow("Organizar Home") { open("Organizar Home") }
                RouteRow("Ver preset") { open("Home") }
            }
            "Organizar Home" -> {
                Text("Preset: ${presets[preset]}", color = Muted)
                Plate {
                    Text("Componentes ativos", style = MaterialTheme.typography.titleMedium)
                    sections.forEachIndexed { i, name ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            TextButton(enabled = i > 0, onClick = {
                                val ordered = sections.toMutableList()
                                ordered.removeAt(i)
                                ordered.add(i - 1, name)
                                setSections(ordered)
                            }) { Text("↑") }
                            TextButton(onClick = { setSections(sections - name) }) { Text("−") }
                        }
                    }
                }
                Plate {
                    Text("Disponíveis", style = MaterialTheme.typography.titleMedium)
                    (homeSections - sections.toSet()).forEach { name -> RouteRow(name, "+") { setSections(sections + name) } }
                }
                TextButton(onClick = { setSections(defaultHomeSections(preset)) }) { Text("Restaurar organização do preset") }
            }
            "Navegação" -> {
                RebuildPills(listOf("Integrada", "Flutuante"), if (floating) 1 else 0) { setFloating(it == 1) }
                Plate { Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Mostrar nomes", Modifier.weight(1f)); Switch(names, setNames)
                } }
                Plate {
                    Text("Ativos (${tabs.size}/5)", style = MaterialTheme.typography.titleMedium)
                    tabs.forEachIndexed { index, name ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(name, Modifier.weight(1f))
                            TextButton(enabled = index > 0, onClick = {
                                val reordered = tabs.toMutableList()
                                reordered.removeAt(index)
                                reordered.add(index - 1, name)
                                setTabs(reordered)
                            }) { Text("↑", Modifier.semantics { contentDescription = "Mover $name para cima" }) }
                            TextButton(enabled = name != "Home" && tabs.size > 3, onClick = { setTabs(tabs - name) }) { Text("−") }
                        }
                    }
                }
                Plate {
                    Text("Disponíveis", style = MaterialTheme.typography.titleMedium)
                    (navChoices - tabs.toSet()).forEach { name ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(name, Modifier.weight(1f))
                            TextButton(enabled = tabs.size < 5, onClick = { setTabs(tabs + name) }) { Text("+") }
                        }
                    }
                }
                TextButton(onClick = { setTabs(primaryRoutes); setNames(true); setFloating(false) }) { Text("Restaurar navegação") }
            }
            "Kyu" -> {
                Plate {
                    Text(phrase)
                    Image(androidx.compose.ui.res.painterResource(kyuPortraits[expression]), "Kyu",
                        Modifier.align(Alignment.CenterHorizontally).size(156.dp).clip(RoundedCornerShape(18.dp)))
                }
                RebuildPills(listOf("Confiante", "Sério", "Decepcionado", "Seis olhos", "Machucado"), expression) { expression = it }
                Plate {
                    Text("Comportamento e falas")
                    OutlinedTextField(draftPhrase, { draftPhrase = it }, Modifier.fillMaxWidth(), label = { Text("Frase no topo") })
                    Button(onClick = {
                        setPhrase(expression, draftPhrase.trim())
                        setActiveExpression(expression)
                    }, enabled = draftPhrase.isNotBlank()) { Text("Aplicar à Home") }
                }
            }
            else -> Plate {
                Text(route, style = MaterialTheme.typography.titleMedium)
                if (route == "Notificações" || route == "Sons e vibrações") {
                    Row(verticalAlignment = Alignment.CenterVertically) { Text("Ativado", Modifier.weight(1f)); Switch(reminders, { reminders = it }) }
                } else {
                    val values = when (route) {
                        "Períodos e datas" -> listOf("Dia 1", "Dia 5", "Dia 10")
                        "Interface e acessibilidade" -> listOf("Compacta", "Normal", "Ampla")
                        "Análises e diagnóstico" -> listOf("3 meses", "6 meses", "12 meses")
                        "Categorias" -> listOf("Receitas", "Despesas")
                        else -> listOf("Padrão", "Conservador")
                    }
                    RebuildPills(values, appearance) { appearance = it }
                    Text("Preferência demonstrativa")
                }
            }
        }
    }
}

package br.com.contasalfa.data

import br.com.contasalfa.feature.revealControl

import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.Assert.assertEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performScrollTo
import br.com.contasalfa.MainActivity
import br.com.contasalfa.ContasAlfaApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

class AppNavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun openLayoutMenu(label: String) {
        val button = compose.onNodeWithText(label).performScrollTo()
        // The floating navigation bar overlays the bottom of the scroll viewport.
        if (button.fetchSemanticsNode().boundsInRoot.center.y > compose.activity.window.decorView.height * .75f) {
            compose.onNodeWithTag("home-scroll").performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 145f) }
        }
        button.assertIsDisplayed().performClick()
    }

    @Test
    fun everyHomeProfileKeepsTheSelectedCompetenceAndUpdatesItsAmounts() {
        val app = compose.activity.application as ContasAlfaApplication
        val prefs = app.preferencesRepository
        val original = runBlocking { prefs.homeLayout.first() to prefs.privateHome.first() }
        val today = java.time.LocalDate.now()
        val month = br.com.contasalfa.finance.financialCompetence(today, runBlocking { prefs.financialMonthStart.first() })
        val saved = mutableListOf<Long>()
        fun addIncome(cents: Long) {
            saved += runBlocking {
                app.financeRepository.saveTransaction(
                    TransactionEntity(cents, "Receita de regressão dos perfis", TransactionType.INCOME,
                        today.toEpochDay(), ""),
                    null, 1,
                )
            }
        }
        fun verifyIncome() {
            val income = runBlocking { app.financeRepository.observeLedger(month, prefs.financialMonthStart.first()).first().summary.incomeCents }
            val label = "de ${br.com.contasalfa.finance.formatMoney(income)}"
            compose.waitUntil(10_000) {
                compose.onAllNodesWithText(label, substring = true).fetchSemanticsNodes().isNotEmpty()
            }
        }
        try {
            runBlocking { prefs.setPrivateHome(false) }
            addIncome(192_731)
            var current = original.first
            for (layout in listOf(HomeLayout.ESSENTIAL, HomeLayout.BENTO, HomeLayout.AGENDA,
                HomeLayout.ANALYTICAL, HomeLayout.ESSENTIAL)) {
                val currentLabel = "Layout: ${current.label}"
                compose.waitUntil(10_000) { compose.onAllNodesWithText(currentLabel).fetchSemanticsNodes().size == 1 }
                openLayoutMenu(currentLabel)
                compose.waitUntil(10000) { compose.onAllNodesWithText(layout.label).fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithText(layout.label).performClick()
                compose.waitUntil(10_000) {
                    compose.onAllNodesWithText("Layout: ${layout.label}").fetchSemanticsNodes().size == 1
                }
                verifyIncome()
                addIncome(1_317)
                verifyIncome()
                current = layout
            }
        } finally {
            runBlocking {
                saved.forEach { app.financeRepository.deleteTransaction(it) }
                prefs.setHomeLayout(original.first)
                prefs.setPrivateHome(original.second)
            }
        }
    }

    private fun captureRegistration(name: String) {
        compose.waitForIdle()
        val automation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
        automation.waitForIdle(350, 5_000)
        val shot = checkNotNull(automation.takeScreenshot())
        java.io.File(compose.activity.cacheDir, "rev2-$name.png").outputStream().use {
            check(shot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    @Test
    fun opensReportsAndKeepsFiveDestinationsInTheBar() {
        compose.onNodeWithTag("tab-home").assertIsSelected()
        compose.onNodeWithTag("tab-home").assertIsDisplayed()
        compose.onNodeWithTag("tab-transactions").performClick().assertIsSelected()

        compose.onNodeWithContentDescription("Opções do extrato").performClick()
        compose.onNodeWithText("Análises do mês").assertIsDisplayed().performClick()
        compose.waitUntil(10_000) { compose.onNodeWithTag("analysis-screen").isDisplayed() }
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Situação financeira").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithText("Situação financeira").assertIsDisplayed()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Ver extrato do mês").fetchSemanticsNodes().size == 1 }
        val ledgerShortcut = compose.onNodeWithText("Ver extrato do mês")
        ledgerShortcut.performScrollTo()
        compose.waitUntil(10_000) { ledgerShortcut.isDisplayed() }
        ledgerShortcut.performClick()
        // The ledger composes the search field only after its data flow emits.
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("report-ledger-detail").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithText("Resultado das movimentações").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("report-ledger-detail").assertIsDisplayed()
        compose.onNodeWithContentDescription("Buscar lançamentos").performClick()
        compose.onNodeWithTag("ledger-search").assertIsDisplayed()
        compose.onNodeWithTag("tab-transactions").assertIsSelected()
        compose.waitForIdle()
        val backDispatcher = compose.activity.onBackPressedDispatcher
        compose.runOnIdle { backDispatcher.onBackPressed() }
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Ver extrato do mês").fetchSemanticsNodes().size == 1 &&
                compose.onAllNodesWithTag("report-ledger-detail").fetchSemanticsNodes().isEmpty()
        }
        ledgerShortcut.performScrollTo()
        compose.waitUntil(10_000) { ledgerShortcut.isDisplayed() }
        compose.onNodeWithText("Situação financeira").performScrollTo().assertIsDisplayed()
        compose.waitForIdle()
        compose.onNodeWithTag("tab-monthly-overview").assertIsSelected()
        compose.onNodeWithTag("tab-transactions").performClick().assertIsSelected()
        compose.onNodeWithContentDescription("Opções do extrato").performClick()
        compose.onNodeWithText("Histórico e fatura").assertIsDisplayed().performClick()
        compose.waitUntil(10_000) { compose.onNodeWithTag("history-screen").isDisplayed() }
        compose.onNodeWithText("Histórico", substring = false).assertIsDisplayed()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Ver lançamentos do mês").fetchSemanticsNodes().size == 1
        }
        compose.onNodeWithText("Ver lançamentos do mês").revealControl()
        compose.onNodeWithTag("tab-lists").assertDoesNotExist()
        compose.runOnIdle { backDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithTag("tab-lists").performClick().assertIsSelected()
        compose.waitUntil(10_000) { compose.onNodeWithTag("shopping-loaded").isDisplayed() }
        compose.onNodeWithTag("shopping-loaded").assertIsDisplayed()
        compose.onNodeWithText("Desejos").assertDoesNotExist()
        compose.onNodeWithTag("tab-planning").performClick().assertIsSelected()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Ajustar plano").fetchSemanticsNodes().size == 1 }
        val snapshot = compose.onRoot().captureToImage().asAndroidBitmap()
        java.io.File(compose.activity.cacheDir, "rev2-planejar.png").outputStream().use {
            check(snapshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
        }
        compose.onNodeWithText("Ajustar plano").performScrollTo().performClick()
        compose.onNodeWithText("Ajustar percentuais").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onNodeWithText("Quanto você prevê receber?").isDisplayed() }
        captureRegistration("c95-plano")
        compose.onNodeWithText("Ver registros e opções avançadas").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("plan-open-records").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithTag("plan-open-records").performScrollTo().assertIsDisplayed().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Sem contas fixas").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Sem contas fixas").performScrollTo().assertIsDisplayed()
        compose.waitForIdle()
    }

    @Test
    fun returnsFromPlanLimitsWithoutDiscardingUnsavedSavings() {
        compose.onNodeWithTag("tab-planning").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Ajustar plano").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithText("Ajustar plano").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Ajustar categorias").fetchSemanticsNodes().size == 1 }
        compose.onNode(hasSetTextAction()).performScrollTo().performTextReplacement("123,45")
        compose.onNodeWithText("Ajustar categorias").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Sem limites definidos").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithText("Sem limites definidos").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("tab-planning").assertDoesNotExist()
        val current = java.time.YearMonth.now()
        val next = current.plusMonths(1)
        val nextLabel = br.com.contasalfa.feature.monthLabel(next)
            .replace(" de ", " ")
        compose.onNodeWithContentDescription("Próximo mês").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText(nextLabel, substring = false).fetchSemanticsNodes().size == 1 }
        compose.onNodeWithContentDescription("Voltar").revealControl().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Ajustar categorias").fetchSemanticsNodes().size == 1 }
        val field = compose.onNode(hasSetTextAction()).performScrollTo().fetchSemanticsNode()
        assertEquals("123,45", field.config[SemanticsProperties.EditableText].text)
    }

    @Test
    fun homePresetsRemainDistinctAndSelectionSurvivesActivityRecreation() {
        val scenario = compose.activityRule.scenario
        val preferences = (compose.activity.application as ContasAlfaApplication).preferencesRepository
        val original = runBlocking { preferences.homeLayout.first() }
        val originalAgenda = runBlocking { preferences.agendaList.first() }
        val originalPrivacy = runBlocking { preferences.privateHome.first() }
        val presets = listOf(
            HomeLayout.ESSENTIAL to "Visão do mês",
            HomeLayout.BENTO to "Limites do mês",
            HomeLayout.AGENDA to "Agenda do mês",
            HomeLayout.ANALYTICAL to "Agenda compacta",
        )
        var current = original
        try {
            runBlocking { preferences.setPrivateHome(false) }
            presets.forEach { (layout, heading) ->
                val currentLabel = "Layout: ${current.label}"
                compose.waitUntil(10_000) {
                    compose.onAllNodesWithText(currentLabel).fetchSemanticsNodes().size == 1
                }
                openLayoutMenu(currentLabel)
                compose.waitUntil(10000) { compose.onAllNodesWithText(layout.label).fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithText(layout.label, substring = false).performClick()
                compose.waitUntil(10_000) {
                    compose.onAllNodesWithText(heading, substring = false).fetchSemanticsNodes().size == 1
                }
                if (layout == HomeLayout.ESSENTIAL) {
                    compose.onNodeWithContentDescription("Abrir menu Ferramentas").performScrollTo().assertIsDisplayed()
                    val top = compose.onRoot().captureToImage().asAndroidBitmap()
                    java.io.File(compose.activity.cacheDir, "rev2-home-top.png").outputStream().use {
                        check(top.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
                    }
                }
                compose.onNodeWithText(heading, substring = false).performScrollTo().assertIsDisplayed()
                val snapshot = compose.onRoot().captureToImage().asAndroidBitmap()
                java.io.File(compose.activity.cacheDir, "rev2-home-${layout.name.lowercase()}.png").outputStream().use {
                    check(snapshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
                }
                if (layout == HomeLayout.AGENDA) {
                    compose.onNodeWithText("Compromissos", substring = false).performScrollTo().performClick()
                    compose.waitUntil(10_000) { runBlocking { preferences.agendaList.first() } }
                    scenario.recreate()
                    compose.waitUntil(10_000) { compose.onAllNodesWithText("Agenda do mês").fetchSemanticsNodes().isNotEmpty() }
                    compose.onNodeWithText("Mensal").performScrollTo().performClick()
                    compose.waitUntil(10_000) { !runBlocking { preferences.agendaList.first() } }
                }
                current = layout
            }
            scenario.recreate()
            compose.waitUntil(10_000) {
                compose.onAllNodesWithText("Layout: Analítico").fetchSemanticsNodes().size == 1
            }
            compose.onNodeWithText("Agenda compacta").performScrollTo().assertIsDisplayed()
        } finally {
            runBlocking {
                preferences.setAgendaList(originalAgenda)
                preferences.setHomeLayout(original)
                preferences.setPrivateHome(originalPrivacy)
            }
        }
    }

    @Test
    fun modularHomeAppliesOnlyOnConfirmationAndRestoresThePreset() {
        val prefs = (compose.activity.application as ContasAlfaApplication).preferencesRepository
        val original = runBlocking { prefs.backupPreferences() }
        fun editor() {
            openLayoutMenu("Layout: Bento")
            compose.onNodeWithText("Organizar componentes").performClick()
            compose.waitForIdle()
            captureArcanumRoute(100, "home-layout")
        }
        try {
            runBlocking {
                prefs.setPrivateHome(false)
                prefs.setHomeModules(HomeLayout.BENTO, HomeLayout.BENTO.originalModules)
                prefs.setHomeLayout(HomeLayout.BENTO)
            }
            compose.waitUntil(10_000) { compose.onAllNodesWithText("Layout: Bento").fetchSemanticsNodes().isNotEmpty() }
            editor()
            compose.onNodeWithContentDescription("Ocultar Limites do mês").performScrollTo().performClick()
            compose.onNodeWithText("Cancelar").revealControl().performClick()
            compose.onNodeWithText("Limites do mês").performScrollTo().assertIsDisplayed()
            editor()
            compose.onNodeWithContentDescription("Subir Limites do mês").performScrollTo().performClick()
            compose.onNodeWithText("Aplicar").revealControl().performClick()
            compose.waitUntil(10_000) {
                runBlocking { prefs.homeModules.first().getValue(HomeLayout.BENTO).first() == HomeModule.LIMITS }
            }
            compose.activityRule.scenario.recreate()
            compose.waitUntil(10_000) { compose.onAllNodesWithText("Layout: Bento").fetchSemanticsNodes().isNotEmpty() }
            editor()
            compose.onNodeWithText("Restaurar esta tela").performScrollTo().performClick()
            compose.onNodeWithText("Aplicar").revealControl().performClick()
            compose.waitUntil(10_000) {
                runBlocking { prefs.homeModules.first().getValue(HomeLayout.BENTO) == HomeLayout.BENTO.originalModules }
            }
        } finally {
            runBlocking { prefs.restorePreferences(original, replace = true) }
        }
    }

    @Test
    fun switchingTabsDiscardsTheStackOfSettingsDetails() {
        compose.onNodeWithTag("tab-lists").performClick().assertIsSelected()
        compose.onNodeWithContentDescription("Abrir menu Ferramentas").performClick()
        compose.onNodeWithText("Ajustes").performScrollTo().performClick()
        compose.onNodeWithText("Backup e restauração").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("tab-home").assertDoesNotExist()
        val dispatcher = compose.activity.onBackPressedDispatcher
        repeat(2) {
            compose.runOnIdle { dispatcher.onBackPressed() }
            compose.waitForIdle()
        }
        compose.onNodeWithTag("tab-home").performClick().assertIsSelected()
        compose.onNodeWithTag("tab-lists").performClick().assertIsSelected()
        compose.onNodeWithTag("shopping-loaded").assertIsDisplayed()
    }

    @Test
    fun toolsOpenAboveTheCurrentTabAndReturnToIt() {
        compose.onNodeWithTag("tab-lists").performClick().assertIsSelected()
        compose.onNodeWithContentDescription("Abrir menu Ferramentas").assertIsDisplayed().performClick()
        captureRegistration("c95-gaveta")
        captureArcanumRoute(101, "tools-menu")
        compose.onNodeWithText("Vencimentos e lembretes").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText("Antecedência padrão · 3 dias").assertIsDisplayed()
        compose.onNodeWithTag("tab-lists").assertDoesNotExist()
        compose.onNodeWithContentDescription("Voltar").performClick()
        compose.onNodeWithTag("tab-lists").assertIsSelected()
        compose.onNodeWithTag("shopping-loaded").assertIsDisplayed()
    }

    @Test
    fun shoppingUsesThePaletteSelectedInSettings() {
        org.junit.Assume.assumeTrue(compose.activity.packageName == "br.com.contasalfa.cadastros.test")
        val prefs = (compose.activity.application as ContasAlfaApplication).preferencesRepository
        val saved = runBlocking { prefs.backupPreferences() }
        fun choose(label: String, seed: Int, background: Int, index: Int) {
            compose.onNodeWithTag("tab-lists").performClick()
            compose.waitUntil(15000) { compose.onAllNodesWithTag("shopping-loaded").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription("Abrir menu Ferramentas").performClick()
            compose.onNodeWithText("Ajustes").performScrollTo().performClick()
            compose.onNodeWithText("Aparência").performScrollTo().performClick()
            compose.onNodeWithText("Claro").performScrollTo().performClick()
            compose.onNodeWithText(label).revealControl().performClick()
            captureArcanumRoute(index, "seletor-$seed")
            compose.onNodeWithText("Aplicar aparência").revealControl().performClick()
            compose.waitUntil(15000) { runBlocking { prefs.themeSeeds.first().first == seed } }
            compose.onNodeWithText("Central de Ajustes").performScrollTo().assertIsDisplayed()
            compose.onNodeWithContentDescription("Voltar").performClick()
            compose.waitForIdle()
            compose.onNodeWithTag("tab-lists").performClick()
            compose.waitUntil(15000) { compose.onAllNodesWithTag("shopping-loaded").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("shopping-loaded").assertIsDisplayed()
            val bitmap = compose.onNodeWithTag("shopping-list").captureToImage().asAndroidBitmap()
            val count = (0 until bitmap.height step 8).sumOf { y ->
                (0 until bitmap.width step 8).count { x -> bitmap.getPixel(x, y) == background }
            }
            check(count > 100) { "Fundo de Compras divergente para $label ($count amostras)" }
            captureArcanumRoute(index + 1, "compras-$seed")
        }
        try {
            choose("Carbon Gallery", br.com.contasalfa.app.CarbonAccent, 0xFF0E0F11.toInt(), 120)
            choose("Linha", br.com.contasalfa.app.DefaultAccent, 0xFFD9E1DE.toInt(), 122)
        } finally {
            runBlocking { prefs.restorePreferences(saved, true) }
        }
    }

}

class PopulatedRouteInventoryTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    // Runs last, on the disposable test package provisioned by visual-port-review.
    private suspend fun populate(app: ContasAlfaApplication) {
        check(!br.com.contasalfa.DemoEnvironment.active)
        val today = java.time.LocalDate.now()
        val current = java.time.YearMonth.from(today)
        val db = app.database
        val plans = db.planningDao()
        val finance = db.financeDao()
        val start = current.minusMonths(5).toString()
        app.scenarioStore.save(br.com.contasalfa.finance.FinancialScenario("visual-scenario", "Cenário 01",
            br.com.contasalfa.finance.ScenarioReference(today.toEpochDay(),
                (0L..11L).associate { current.plusMonths(it) to 70510L }, startDay = 1),
            changes = listOf(
                br.com.contasalfa.finance.ScenarioChange(current, "Compra para o estúdio", -42000L),
                br.com.contasalfa.finance.ScenarioChange(current.plusMonths(1), "Freela recorrente", 22000L, null),
                br.com.contasalfa.finance.ScenarioChange(current, "Manutenção", -8000L, enabled = false))))
        val items = listOf(
            FixedItem("visual-rent", "Aluguel Apartamento", 75000, false, start, dueDay = 5, category = "Casa & Saúde"),
            FixedItem("visual-wifi", "Internet Fibra", 10990, false, start, dueDay = 18, category = "Casa & Saúde"),
            FixedItem("visual-power", "Energia", 18990, false, start, dueDay = 12, category = "Casa & Saúde"),
            FixedItem("visual-music", "Streaming de Música", 3990, false, start, dueDay = 20, subscription = true, intervalMonths = 1),
            FixedItem("visual-news", "Revista & Armazenamento", 5490, false, start, dueDay = 27, subscription = true, intervalMonths = 1),
        )
        plans.importFixed(items + listOf(
            FixedItem("visual-salary", "Salário CLT", 440000, true, start, dueDay = 1),
            FixedItem("visual-freelance", "Freela design", 60000, true, start, dueDay = 25),
        ))
        listOf("Alimentação" to LimitIcon.GROCERIES, "Transporte" to LimitIcon.TRANSPORT,
            "Lazer" to LimitIcon.LEISURE, "Casa & Saúde" to LimitIcon.HEALTH).forEachIndexed { index, (name, icon) ->
            plans.saveLimit(CategoryLimit(current.toString(), name, listOf(50000L, 30000L, 30000L, 20000L)[index], icon.name))
        }
        for (offset in 5 downTo 0) {
            val month = current.minusMonths(offset.toLong())
            fun day(n: Int) = month.atDay(n).coerceAtMost(today).toEpochDay()
            val increment = offset * 1000L
            finance.insertTransactions(listOf(

                TransactionEntity(24000, "Freela", TransactionType.INCOME, day(7), "Renda"),
                TransactionEntity(48080 - increment, "Supermercado", TransactionType.EXPENSE, day(16), "Alimentação"),
                TransactionEntity(18500 + increment, "Cinema", TransactionType.EXPENSE, day(14), "Lazer"),
                TransactionEntity(21500 - increment, "Combustível", TransactionType.EXPENSE, day(11), "Transporte"),
                TransactionEntity(19100 + increment, "Farmácia", TransactionType.EXPENSE, day(9), "Casa & Saúde"),
            ))
            plans.savePayment(MonthlyPayment(month.toString(), "visual-salary", true, day(1)))
            items.take(if (offset == 0) 1 else items.size).forEach { item ->
                plans.savePayment(MonthlyPayment(month.toString(), item.id, true, day(item.dueDay ?: 1)))
            }
            val price = listOf(42000L, 42000L, 30000L, 42000L, 28000L, 30000L)[offset]
            if (offset == 0) {
                listOf("Suporte" to 18000L, "Cabo" to 6000L).forEachIndexed { i, (name, amount) ->
                    val id = 9020L + i
                    db.shoppingDao().insert(ShoppingItem(name, ListKind.SHOPPING, amount,
                        if (i == 0) "Escritório" else "Setup & Games", ListPriority.MEDIUM,
                        if (i == 0) "Loja online" else "Loja física", "", "", id = id))
                    app.shoppingRepository.confirmCheckout(CheckoutConfirmation("visual-extra-$i", mapOf(id to amount),
                        0, 0, amount, emptyList(), emptyMap(), java.time.LocalDate.ofEpochDay(day(6 + i)), false))
                }
            }
            val product = 9000L + offset
            db.shoppingDao().insert(ShoppingItem(listOf("Fone", "Caixa de som", "Mesa", "Teclado", "Luminária", "Monitor")[offset],
                ListKind.SHOPPING, price, listOf("Áudio", "Áudio", "Casa", "Escritório", "Casa", "Setup & Games")[offset],
                ListPriority.MEDIUM, if (offset % 2 == 0) "Loja física" else "Loja online", "", "", id = product))
            app.shoppingRepository.confirmCheckout(CheckoutConfirmation("visual-order-$offset", mapOf(product to price),
                0, 0, price, emptyList(), emptyMap(), java.time.LocalDate.ofEpochDay(day(8)), false))
        }
    }

    private fun verifyReminderPicker(activity: MainActivity) {
        val app = activity.application as ContasAlfaApplication
        val tools = app.financeTools
        val initial = tools.settings.value
        val prefs = app.getSharedPreferences("finance_tools", android.content.Context.MODE_PRIVATE)
        val key = br.com.contasalfa.tools.REMINDER_MINUTE_KEY
        val saved = prefs.all[key] as? Int
        val label = initial.reminderMinute?.let {
            "%02d:%02d".format(java.util.Locale.ROOT, it / 60, it % 60)
        } ?: "Definir horário"
        try {
            compose.onNodeWithText(label).revealControl().performClick()
            compose.waitForIdle()
            androidx.test.espresso.Espresso.onView(
                androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom(android.widget.TimePicker::class.java)
            ).inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog()).perform(object : androidx.test.espresso.ViewAction {
                override fun getConstraints() = androidx.test.espresso.matcher.ViewMatchers.isDisplayed()
                override fun getDescription() = "Escolher 16:37 no relógio do Android"
                override fun perform(controller: androidx.test.espresso.UiController, view: android.view.View) {
                    val picker = view as android.widget.TimePicker
                    picker.hour = 16
                    picker.minute = 37
                    controller.loopMainThreadUntilIdle()
                }
            })
            androidx.test.espresso.Espresso.onView(
                androidx.test.espresso.matcher.ViewMatchers.withId(android.R.id.button1)
            ).inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog()).perform(androidx.test.espresso.action.ViewActions.click())
            compose.onNodeWithText("16:37").performScrollTo().assertIsDisplayed()
            assertEquals(initial.copy(reminderMinute = 997), tools.settings.value)
            if (!br.com.contasalfa.DemoEnvironment.active) assertEquals(997, prefs.getInt(key, -1))
        } finally {
            compose.runOnIdle {
                if (!br.com.contasalfa.DemoEnvironment.active) {
                    if (saved == null) prefs.edit().remove(key).apply()
                    else prefs.edit().putInt(key, saved).apply()
                }
                tools.settings.value = initial
            }
        }
    }

    @Test
    fun visualRouteInventoryOnIsolatedBuild() {
        val activity = compose.activity
        org.junit.Assume.assumeTrue(activity.packageName == "br.com.contasalfa.cadastros.test")
        org.junit.Assume.assumeTrue(androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("visualFixture") == "disposable")
        val routeSeed = androidx.compose.runtime.mutableIntStateOf(br.com.contasalfa.app.DefaultAccent)
        lateinit var controller: androidx.navigation.NavHostController
        compose.runOnIdle {
            activity.setContent {
                val nav = androidx.navigation.compose.rememberNavController()
                androidx.compose.runtime.SideEffect { controller = nav }
                br.com.contasalfa.app.ContasAlfaTheme(dark = false, seed = routeSeed.intValue) {
                    br.com.contasalfa.app.ContasAlfaApp(nav = nav)
                }
            }
        }
        compose.waitForIdle()
        val routes = compose.runOnIdle { controller.graph.mapNotNull { it.route } }
        val month = java.time.YearMonth.now().toString()
        val destinations = routes.mapNotNull {
            when {
                it == "kyu-expression/{name}" -> "kyu-expression/CONFIDENT"
                it.startsWith("planning-limits/") -> "planning-limits/$month"
                it.startsWith("planning-records/") -> "planning-records/$month"
                '{' in it -> null
                else -> it
            }
        }.distinct()
        check(destinations.size >= 10)
        val emptyScreens = setOf("planning-limits", "acquisition-history", "fixed-center",
            "fixed-subscriptions", "spending-analysis", "monthly-diagnostics", "calendar", "tool-projection")
        destinations.filter { it.substringBefore('/') in emptyScreens }.forEachIndexed { index, path ->
            compose.runOnIdle {
                routeSeed.intValue = if (path == "acquisition-history") br.com.contasalfa.app.CarbonAccent else br.com.contasalfa.app.DefaultAccent
                controller.navigate(path) { popUpTo(controller.graph.startDestinationId) }
            }
            compose.waitForIdle()
            captureArcanumRoute(200 + index, "empty-$path")
        }
        compose.runOnIdle { controller.popBackStack(controller.graph.startDestinationId, false) }
        compose.waitForIdle()
        runBlocking { populate(activity.application as ContasAlfaApplication) }
        destinations.forEachIndexed { index, path ->
            compose.runOnIdle {
                routeSeed.intValue = if (path == "acquisition-history") br.com.contasalfa.app.CarbonAccent else br.com.contasalfa.app.DefaultAccent
                controller.navigate(path) {
                    popUpTo(controller.graph.startDestinationId)
                    launchSingleTop = true
                }
            }
            compose.waitForIdle()
            if (path == "general-simulator") {
                compose.waitUntil(15000) { compose.onAllNodesWithText("Abrir").fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithText("Abrir").performScrollTo().performClick()
                compose.onNodeWithText("Simulador financeiro").performScrollTo()
                compose.waitForIdle()
            }
            captureArcanumRoute(index, path)
            if (path == "calendar") {
                compose.onNodeWithText("Hábitos").performScrollTo().performClick()
                compose.waitForIdle()
                captureArcanumRoute(124, "calendar-habits")
            }
        }
        listOf("Aparência" to "appearance", "Kyu" to "kyu", "Estilo dos ícones" to "icons",
            "Tela inicial" to "layout-options", "Mês financeiro" to "financial-month",
            "Notificações" to "notices", "Preferências gerais" to "preferences").forEachIndexed { i, (label, key) ->
            compose.runOnIdle {
                controller.navigate("settings") { popUpTo(controller.graph.startDestinationId) }
            }
            compose.waitForIdle()
            compose.onNodeWithText(label).revealControl().performClick()
            compose.waitForIdle()
            captureArcanumRoute(110 + i, key)
            if (key == "notices") verifyReminderPicker(activity)
            compose.runOnIdle { controller.popBackStack() }
            compose.waitForIdle()
        }
    }
}

internal fun captureArcanumRoute(index: Int, path: String) {
    val runner = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
    if (runner.targetContext.packageName != "br.com.contasalfa.cadastros.test") return
    runner.waitForIdleSync()
    // Semantics may be ready while SurfaceFlinger still presents the previous destination.
    android.os.SystemClock.sleep(350)
    runner.uiAutomation.waitForIdle(400, 4000)
    val shot = checkNotNull(runner.uiAutomation.takeScreenshot())
    val bytes = java.io.ByteArrayOutputStream()
    check(shot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, bytes))
    shot.recycle()
    val data = android.util.Base64.encodeToString(bytes.toByteArray(), android.util.Base64.NO_WRAP)
    data.chunked(2600).forEachIndexed { part, content ->
        runner.sendStatus(2, android.os.Bundle().apply {
            putString("ARC_ROUTE", "$index $path $part $content")
        })
    }
}

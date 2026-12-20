package br.com.contasalfa.data

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Color
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.backup.BackupRepository
import br.com.contasalfa.backup.MANIFEST_ENTRY
import br.com.contasalfa.backup.backupManifest
import br.com.contasalfa.finance.FinancialScenario
import br.com.contasalfa.finance.ScenarioChange
import br.com.contasalfa.finance.ScenarioPurchase
import br.com.contasalfa.finance.ScenarioCardPayment
import br.com.contasalfa.finance.ScenarioReference
import br.com.contasalfa.finance.PurchasePayment
import br.com.contasalfa.finance.PurchaseTerms
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class BackupRegressionTest {
    @Test fun recurringOccurrencesKeepTheirKeysAndNotesThroughReplaceAndRepeatedMerge() = runBlocking {
        usingBackup { backups, db, preferences, _ ->
            val planning = PlanningRepository(db, preferences)
            val first = LocalDate.of(2027, 1, 3)
            val month = YearMonth.from(first)
            val id = planning.addFixed(month, FixedDraft("Semanal", 1_800, false, null, "", null, null, null,
                intervalDays = 7, firstDue = first, variableAmount = true, note = "regra",
                symbol = LimitIcon.HEALTH, colorRgb = 0x29936e))
            val occurrence = planning.commitments(month).first().first { it.seriesId == id }
            planning.recordPayment(occurrence.competence, occurrence.id, 2_100, true, first, "pagamento")
            val archive = backups.readBackup(export(backups).inputStream())
            backups.restore(archive, replace = true)
            repeat(2) { backups.restore(archive, replace = false) }
            val restored = planning.commitments(month).first().filter { it.seriesId == id }
            assertEquals(occurrence.id, restored.first().id)
            assertEquals(2_100L, restored.first().paidCents)
            assertEquals("regra", restored.first().note)
            assertEquals(LimitIcon.HEALTH, restored.first().symbol)
            assertEquals(0x29936e, restored.first().colorRgb)
            assertEquals("pagamento", restored.first().payments.single().note)
            assertEquals(1, restored.count { it.settled })
        }
    }

    @Test fun cleansOnlyExpiredImportPreviewFiles() = runBlocking {
        usingBackup { backups, _, _, files ->
            val now = java.time.Instant.now()
            val stale = File(files, "arcanum-backup-123.zip").apply { writeText("cache") }
            val recent = File(files, "arcanum-backup-456.zip").apply { writeText("recente") }
            val backup = File(files, "Arcanum-auto-backup.zip").apply { writeText("cópia") }
            val journal = File(files, "restore-recovery.zip").apply { writeText("diário") }
            listOf(stale, backup, journal).forEach { assertTrue(it.setLastModified(now.minusSeconds(90_000).toEpochMilli())) }
            assertEquals(1, backups.clearStaleBackupCache(now))
            assertFalse(stale.exists())
            assertTrue(recent.exists())
            assertTrue(backup.exists())
            assertTrue(journal.exists())
        }
    }

    @Test fun recordsClosedDiagnosticsWithoutOpeningAnalysis() = runBlocking {
        usingBackup { _, db, preferences, _ ->
            val today = LocalDate.now()
            val current = br.com.contasalfa.finance.financialCompetence(today, 26)
            preferences.setFinancialMonthStart(26)
            db.withTransaction {
                for (month in listOf(current.minusMonths(2), current.minusMonths(1))) {
                    val date = br.com.contasalfa.finance.FinancialMonth(month, 26).start
                    db.openHelper.writableDatabase.execSQL(
                        "INSERT INTO transactions (amountCents,description,type,dateEpochDay,category) VALUES (2000,'Despesa','EXPENSE',?,'Casa')",
                        arrayOf(date.toEpochDay()),
                    )
                }
            }
            val finance = FinanceRepository(db)
            br.com.contasalfa.tools.recordClosedInsights(finance, preferences, today)
            val initial = preferences.insightHistory.first()
            val deficit = initial.single { it.evidence.signal == br.com.contasalfa.finance.InsightSignal.REPEATED_DEFICIT }
            assertEquals(26, deficit.startDay)
            assertEquals(listOf(current.minusMonths(2), current.minusMonths(1)), deficit.evidence.months.map { it.month })
            br.com.contasalfa.tools.recordClosedInsights(finance, preferences, today)
            assertEquals(initial, preferences.insightHistory.first())
        }
    }

    @Test fun insightHistoryPersistsFirstEvidenceAndMergesByStableIdentity() = runBlocking {
        usingBackup { backups, _, preferences, _ ->
            val month = YearMonth.of(2026, 6)
            val first = RecordedInsight(25, LocalDate.of(2026, 8, 1),
                br.com.contasalfa.finance.InsightTrendEvidence(br.com.contasalfa.finance.InsightSignal.REPEATED_DEFICIT,
                    listOf(br.com.contasalfa.finance.RealizedMonth(month, 100, 300, -200),
                        br.com.contasalfa.finance.RealizedMonth(month.plusMonths(1), 100, 400, -300))))
            preferences.recordInsightHistory(listOf(first))
            preferences.recordInsightHistory(listOf(first.copy(discovered = first.discovered.plusDays(1))))
            assertEquals(listOf(first), preferences.insightHistory.first())
            val archive = backups.readBackup(export(backups).inputStream())
            preferences.restorePreferences(emptyMap(), replace = true)
            val local = first.copy(startDay = 1)
            preferences.recordInsightHistory(listOf(local))
            repeat(2) { backups.restore(archive, replace = false) }
            assertEquals(setOf(first, local), preferences.insightHistory.first().toSet())
            backups.restore(archive, replace = true)
            assertEquals(listOf(first), preferences.insightHistory.first())
        }
    }

    @Test fun invoiceLockSurvivesBackupAndLegacyPaymentsStayIntact() = runBlocking {
        usingBackup { backups, db, _, _ ->
            val cards = CardRepository(db)
            cards.saveCard("Cartão", 0, 20, 25, 10_000)
            val card = cards.state.first().cards.single()
            val month = YearMonth.of(2025, 6)
            cards.purchase(card.id, 6_000, 1, month.atDay(1), "Compra", "")
            cards.recordPayment(card, month, 2_000, false, month.atDay(5))
            suspend fun bill() = cards.state.first().invoice(card, month)
            cards.setLocked(bill(), true)
            val archive = backups.readBackup(export(backups).inputStream())
            cards.setLocked(bill(), false)
            backups.restore(archive, replace = true)
            assertTrue(bill().locked)
            assertEquals(4_000L, bill().remainingCents)
            val manifest = db.withTransaction { db.openHelper.readableDatabase.backupManifest(emptyMap()) }
                .put("schema", 29)
            manifest.getJSONObject("tables").getJSONArray("card_invoices").getJSONObject(0).remove("locked")
            val bytes = ByteArrayOutputStream()
            ZipOutputStream(bytes).use {
                it.putNextEntry(ZipEntry(MANIFEST_ENTRY))
                it.write(manifest.toString().toByteArray())
                it.closeEntry()
            }
            backups.restore(backups.readBackup(bytes.toByteArray().inputStream()), replace = true)
            assertFalse(bill().locked)
            assertEquals(2_000L, bill().paidCents)
            assertEquals(4_000L, bill().remainingCents)
        }
    }

    @Test fun cardIdealUsageSurvivesBackupAndOldArchivesLeaveItUnset() = runBlocking {
        usingBackup { backups, db, _, _ ->
            val cards = CardRepository(db)
            cards.saveCard("Cartão", 0, 20, 25, 10_000, idealUsagePercent = 40)
            val card = cards.state.first().cards.single()
            cards.purchase(card.id, 6_000, 1, YearMonth.of(2026, 6).atDay(1), "Compra acima do ideal", "")
            val archive = backups.readBackup(export(backups).inputStream())
            cards.saveCard(card.name, card.color, card.closeDay, card.dueDay, card.limitCents, id = card.id)
            backups.restore(archive, replace = true)
            val restored = cards.state.first()
            assertEquals(40, restored.cards.single().idealUsagePercent)
            assertEquals(6_000L, restored.invoice(restored.cards.single(), YearMonth.of(2026, 6)).total)

            val manifest = db.withTransaction { db.openHelper.readableDatabase.backupManifest(emptyMap()) }
                .put("schema", 28)
            val row = manifest.getJSONObject("tables").getJSONArray("bank_cards").getJSONObject(0)
            row.remove("idealUsagePercent")
            val bytes = ByteArrayOutputStream()
            ZipOutputStream(bytes).use {
                it.putNextEntry(ZipEntry(MANIFEST_ENTRY))
                it.write(manifest.toString().toByteArray())
                it.closeEntry()
            }
            backups.restore(backups.readBackup(bytes.toByteArray().inputStream()), replace = true)
            assertNull(cards.state.first().cards.single().idealUsagePercent)
        }
    }

    @Test fun registrationRulesRoundTripWithoutChangingRoomRecords() = runBlocking {
        usingBackup { backups, _, preferences, _ ->
            val rules = RegistrationRules(
                plans = mapOf("2026-12" to br.com.contasalfa.finance.PlanDistributionOverride(100_000, 30, 16, 32, 10)),
                invoiceMinimums = mapOf("invoice-key" to 7_200L),
                weeklyLimits = mapOf(limitCategoryKey("Mercado") to WeeklyLimit("Mercado", 10_000)),
            )
            preferences.changeRegistrationRules { rules }
            val archive = backups.readBackup(export(backups).inputStream())
            preferences.changeRegistrationRules { RegistrationRules() }
            backups.restore(archive, replace = true)
            assertEquals(rules, preferences.registrationRules.first())
        }
    }

    @Test fun directRegistrationWithSixtyInstallmentsSurvivesBackup() = runBlocking {
        usingBackup { backups, db, _, _ ->
            val cards = CardRepository(db)
            val first = YearMonth.of(2026, 6)
            cards.saveCard("Cartão", 0, 20, 25, 10_000)
            val card = cards.state.first().cards.single()
            cards.purchase(card.id, 6_000, 60, first.atDay(1), "Compra de teste", "", "direct-60", registration = true)
            val archive = backups.readBackup(export(backups).inputStream())
            cards.undoPurchaseRegistration("direct-60")
            backups.restore(archive, replace = true)
            val restored = cards.state.first()
            assertEquals(60, restored.purchases.single().count)
            assertEquals(100L, restored.invoice(card, first.plusMonths(59)).total)
        }
    }

    @Test fun realCardAdvanceSurvivesBackupWithoutGeneratingPayment() = runBlocking {
        usingBackup { backups, db, _, _ ->
            val cards = CardRepository(db)
            val month = YearMonth.of(2026, 6)
            cards.saveCard("Cartão", 0, 20, 25, 10_000)
            val card = cards.state.first().cards.single()
            cards.purchase(card.id, 3_000, 3, month.atDay(1), "Compra", "", purchaseId = "advance")
            cards.advance("advance", br.com.contasalfa.finance.CardAdvance(3, month, 100), month.atDay(10))
            val archive = backups.readBackup(export(backups).inputStream())
            cards.reverseAdvance("advance", 3)
            backups.restore(archive, replace = true)
            val restored = cards.state.first()
            assertEquals(1_900L, restored.invoice(card, month).total)
            assertEquals(0L, restored.invoice(card, month.plusMonths(2)).total)
            assertTrue(FinanceRepository(db).observeTransactions(month).first().isEmpty())
        }
    }

    @Test fun essentialCostsRoundTripPreservesItemsAndMonthlyTotal() = runBlocking {
        usingBackup { backups, db, _, _ ->
            val dao = db.reserveLedgerDao()
            dao.save(ReserveAccount(EMERGENCY_RESERVE_ID, "Reserva", 50_000, 0, "HIGH", "ACTIVE", null))
            val entries = listOf(br.com.contasalfa.finance.EssentialCost("Aluguel", 100_000),
                br.com.contasalfa.finance.EssentialCost("Energia", 12_500))
            val repository = ReserveLedgerRepository(db, FinanceRepository(db))
            repository.saveEssentialCosts(entries)
            val archive = backups.readBackup(export(backups).inputStream())
            repository.saveEssentialCosts(emptyList())
            backups.restore(archive, replace = true)
            val restored = requireNotNull(dao.account(EMERGENCY_RESERVE_ID))
            assertEquals(112_500L, restored.essentialMonthlyCents)
            assertEquals(entries, decodeEssentialCosts(requireNotNull(restored.essentialCosts)))
        }
    }

    @Test fun reserveLinkedCostSurvivesReplacementAndRepeatedMergeWithoutRepricingTheSource() = runBlocking {
        usingBackup { backups, db, _, _ ->
            val dao = db.reserveLedgerDao()
            db.planningDao().addFixed(FixedItem("annual", "Seguro", 12_000, false, "2026-01", intervalMonths = 12,
                subscription = true))
            dao.save(ReserveAccount(EMERGENCY_RESERVE_ID, "Reserva", 50_000, 0, "HIGH", "ACTIVE", null))
            val entries = listOf(br.com.contasalfa.finance.EssentialCost("Seguro", 1_000, "annual"),
                br.com.contasalfa.finance.EssentialCost("Fonte indisponível", 500, "old"))
            val repository = ReserveLedgerRepository(db, FinanceRepository(db))
            repository.saveEssentialCosts(entries)
            val archive = backups.readBackup(export(backups).inputStream())
            repository.saveEssentialCosts(emptyList())
            backups.restore(archive, replace = true)
            repeat(2) { backups.restore(archive, replace = false) }
            val saved = requireNotNull(dao.account(EMERGENCY_RESERVE_ID))
            assertEquals(entries, decodeEssentialCosts(checkNotNull(saved.essentialCosts)))
            assertEquals(1_500L, saved.essentialMonthlyCents)
            val fixed = db.planningDao().allFixed().single()
            assertEquals("annual", fixed.id)
            assertEquals(12_000L, fixed.cents)
            assertEquals(true, fixed.subscription)
        }
    }

    @Test fun installmentCostExpiresAtFinancialCompetenceAndPreservesConfirmedCoverage() = runBlocking {
        usingBackup { backups, db, _, _ ->
            val dao = db.reserveLedgerDao()
            val month = YearMonth.of(2027, 1)
            val first = month.atDay(26)
            db.planningDao().addFixed(FixedItem("installments", "Seguro", 1_200, false, month.toString(),
                endsBefore = month.plusMonths(2).toString(), dueDay = 27, firstInstallment = 1, totalInstallments = 2))
            dao.save(ReserveAccount(EMERGENCY_RESERVE_ID, "Reserva", 50_000, 0, "HIGH", "ACTIVE", null))
            dao.insert(listOf(ReserveMovement("deposit", EMERGENCY_RESERVE_ID, first.toEpochDay(), 3_600)))
            val finance = FinanceRepository(db)
            val repository = ReserveLedgerRepository(db, finance) { 26 }
            val source = finance.observeEssentialInstallments(month, 26).first().single()
            assertEquals("installment:fixed:installments", source.id)
            assertEquals(month.plusMonths(1).atDay(27), source.lastDue)
            val cost = br.com.contasalfa.finance.EssentialCost(source.name, source.monthlyCents, source.id, source.lastDue)
            repository.saveEssentialCosts(listOf(cost), first)
            repository.saveEssentialCosts(listOf(cost), first)
            val archive = backups.readBackup(export(backups).inputStream())
            backups.restore(archive, replace = true)
            repeat(2) { backups.restore(archive, replace = false) }
            val saved = checkNotNull(dao.account(EMERGENCY_RESERVE_ID))
            assertEquals(1_200L, saved.effectiveEssentialCost(br.com.contasalfa.finance.FinancialMonth(month.plusMonths(1), 26)))
            assertNull(saved.effectiveEssentialCost(br.com.contasalfa.finance.FinancialMonth(month.plusMonths(2), 26)))
            assertEquals(50_000L, saved.targetCents)
            val confirmation = repository.costHistory.first().single()
            assertEquals(first.toEpochDay(), confirmation.dateEpochDay)
            assertEquals(1_200L, confirmation.costCents)
            assertEquals(3_600L, confirmation.coverageBalanceCents)
        }
    }

    @Test fun legacyAndCardInstallmentsAreSeparateFromCategoryAverage() = runBlocking {
        usingBackup { _, db, _, _ ->
            val day = 26
            val current = br.com.contasalfa.finance.financialCompetence(LocalDate.now(), day)
            val prior = current.minusMonths(1)
            val purchaseDate = prior.atDay(day)
            val finance = FinanceRepository(db)
            finance.saveTransaction(TransactionEntity(600, "Compra à vista", TransactionType.EXPENSE,
                purchaseDate.toEpochDay(), "Mercado"), null, 1)
            finance.saveTransaction(TransactionEntity(3_000, "Compra no crédito legado", TransactionType.EXPENSE,
                purchaseDate.toEpochDay(), "Mercado"), purchaseDate, 3)
            val cards = CardRepository(db)
            cards.saveCard("Cartão", 0, 20, 25, 10_000)
            val card = cards.state.first().cards.single()
            cards.purchase(card.id, 3_600, 3, purchaseDate, "Compra no cartão", "Mercado", purchaseId = "essential-card")
            val sources = finance.observeEssentialInstallments(current, day).first()
            assertEquals(2, sources.size)
            assertEquals(1_000L, sources.single { it.id.startsWith("installment:legacy:") }.monthlyCents)
            assertEquals(1_200L, sources.single { it.id == "installment:card:essential-card" }.monthlyCents)
            val category = finance.observeEssentialCategories(current, day).first()
                .single { it.id == "category-average:3:mercado" }
            assertEquals(600L, category.monthlyCents)
        }
    }

    @Test fun protectionInAnalysisUsesTheConfirmationOfTheSelectedFinancialMonth() = runBlocking {
        usingBackup { _, db, _, _ ->
            val dao = db.reserveLedgerDao()
            val today = LocalDate.now()
            val startDay = 26
            val current = br.com.contasalfa.finance.financialCompetence(today, startDay)
            val previous = current.minusMonths(1)
            val priorDate = previous.atDay(startDay)
            dao.save(ReserveAccount(EMERGENCY_RESERVE_ID, "Reserva", 10_000, 0, "HIGH", "ACTIVE", null))
            val finance = FinanceRepository(db)
            val repository = ReserveLedgerRepository(db, finance) { startDay }
            dao.insert(listOf(ReserveMovement("earlier", EMERGENCY_RESERVE_ID, priorDate.toEpochDay(), 3_000)))
            repository.saveEssentialCosts(listOf(br.com.contasalfa.finance.EssentialCost("Moradia", 1_000)), priorDate)
            dao.insert(listOf(ReserveMovement("later", EMERGENCY_RESERVE_ID, today.toEpochDay(), 1_000)))
            repository.saveEssentialCosts(listOf(br.com.contasalfa.finance.EssentialCost("Moradia", 2_000)), today)
            val earlier = finance.observeLedger(previous, startDay, includeDiagnostics = true).first().diagnostics?.protection
            assertEquals(br.com.contasalfa.finance.InsightProtection(priorDate, 3_000, 1_000), earlier)
            val latest = finance.observeLedger(current, startDay, includeDiagnostics = true).first().diagnostics
            assertEquals(br.com.contasalfa.finance.InsightProtection(today, 4_000, 2_000), latest?.protection)
            assertEquals(earlier, latest?.previousProtection)
            assertEquals(-1, latest?.protectionChange)
            assertNull(finance.observeLedger(previous.minusMonths(1), startDay, includeDiagnostics = true).first().diagnostics?.protection)

            val oldCompetence = current.minusMonths(9)
            val oldIncomeDate = oldCompetence.plusMonths(1).atDay(4)
            finance.saveTransaction(TransactionEntity(1_250, "Receita antiga", TransactionType.INCOME,
                oldIncomeDate.toEpochDay(), ""), null, 1)
            assertTrue(finance.realizedTrend(current, startDay).first().none { it.month == oldCompetence })
            val historical = finance.fullRealizedTrend(current, startDay).first().single { it.month == oldCompetence }
            assertEquals(1_250L, historical.receivedIncomeCents)
        }
    }

    @Test fun calendarReferenceAndFiltersRestoreByExactCompetenceWithoutOverwritingLocalMerge() = runBlocking {
        usingBackup { backups, db, preferences, _ ->
            val day = 26
            val month = br.com.contasalfa.finance.financialCompetence(LocalDate.now(), day).plusMonths(1)
            val period = br.com.contasalfa.finance.FinancialMonth(month, day)
            preferences.updateCalendarContext {
                it.withOpening(period, -2_500).copy(cardId = "card-a", store = "Loja A",
                    agendaStatus = br.com.contasalfa.finance.CalendarAgendaStatus.OVERDUE)
            }
            val archive = backups.readBackup(export(backups).inputStream())
            preferences.updateCalendarContext { it.withOpening(period, 100) }
            backups.restore(archive, replace = false)
            assertEquals(100L, preferences.calendarContext.first().opening(period))
            backups.restore(archive, replace = true)
            val restored = preferences.calendarContext.first()
            assertEquals(-2_500L, restored.opening(period))
            assertNull(restored.opening(period.copy(startDay = 25)))
            assertEquals("Loja A", restored.store)
            assertEquals("card-a", restored.cardId)
            assertEquals(br.com.contasalfa.finance.CalendarAgendaStatus.OVERDUE, restored.agendaStatus)
            val calendar = FinanceRepository(db).observeCalendar(month, day, restored.opening(period)).first()
            assertEquals(br.com.contasalfa.finance.CalendarProjectionBase(period.start, -2_500, true), calendar.projectionBase)
        }
    }

    @Test fun scopedResetsPreserveTheCatalogUntilFullResetAndAllowRestore() = runBlocking {
        usingBackupWithScenarios { backups, db, preferences, _, scenarios ->
            seed(db)
            val month = YearMonth.of(2027, 1)
            val period = br.com.contasalfa.finance.FinancialMonth(month, 26)
            preferences.setPrivateHome(true)
            preferences.updateCalendarContext { it.withOpening(period, 1_200) }
            val scenario = FinancialScenario("reset", "Teste", ScenarioReference(20_000, mapOf(month to 3_000L)))
            scenarios.save(scenario)
            val archive = backups.readBackup(export(backups).inputStream())

            backups.resetData(br.com.contasalfa.backup.DataResetScope.PREFERENCES)
            assertFalse(preferences.privateHome.first())
            assertEquals(1_200L, preferences.calendarContext.first().opening(period))
            assertNotNull(db.financeDao().findTransaction(1L))
            assertEquals(listOf(scenario), scenarios.scenarios.first())

            backups.resetData(br.com.contasalfa.backup.DataResetScope.FINANCE)
            assertNull(db.financeDao().findTransaction(1L))
            assertNull(preferences.calendarContext.first().opening(period))
            assertTrue(scenarios.scenarios.first().isEmpty())
            assertNull(ShoppingRepository(db).items.first().single().expenseId)
            assertTrue(backups.storageIntegrity())

            backups.resetData(br.com.contasalfa.backup.DataResetScope.ALL_LOCAL)
            assertTrue(ShoppingRepository(db).items.first().isEmpty())
            backups.restore(archive, replace = true)
            assertEquals(1L, ShoppingRepository(db).items.first().single().expenseId)
            assertEquals(listOf(scenario), scenarios.scenarios.first())
            assertTrue(preferences.privateHome.first())
        }
    }

    @Test fun cacheCleanupKeepsRecentFiles() = runBlocking {
        usingBackup { backups, _, _, directory ->
            val now = java.time.Instant.now()
            val old = File(directory, "old-cache.tmp").apply {
                writeText("old")
                check(setLastModified(now.minusSeconds(90_000).toEpochMilli()))
            }
            val recent = File(directory, "recent-cache.tmp").apply { writeText("new") }
            assertEquals(1, backups.clearRecreatableCache(now))
            assertFalse(old.exists())
            assertTrue(recent.isFile)
        }
    }

    @Test fun desiredMonthRestoresAfterDeletionAndLegacyBackupLeavesItUnset() = runBlocking {
        usingBackup { backups, db, _, _ ->
            val dao = db.reserveLedgerDao()
            val goal = ReserveAccount("deadline", "Meta", 50_000, 0, "HIGH", "ACTIVE", null,
                desiredMonth = "2027-04")
            dao.save(goal)
            val archive = backups.readBackup(export(backups).inputStream())
            db.openHelper.writableDatabase.execSQL("DELETE FROM reserve_accounts WHERE id = 'deadline'")
            backups.restore(archive, replace = false)
            assertEquals("2027-04", dao.account(goal.id)?.desiredMonth)
            dao.save(goal.copy(desiredMonth = null))
            backups.restore(archive, replace = true)
            assertEquals("2027-04", dao.account(goal.id)?.desiredMonth)
            val manifest = db.withTransaction { db.openHelper.readableDatabase.backupManifest(emptyMap()) }
                .put("schema", 22)
            manifest.getJSONObject("tables").getJSONArray("reserve_accounts").getJSONObject(0).remove("desiredMonth")
            val bytes = ByteArrayOutputStream()
            ZipOutputStream(bytes).use {
                it.putNextEntry(ZipEntry(MANIFEST_ENTRY))
                it.write(manifest.toString().toByteArray())
                it.closeEntry()
            }
            backups.restore(backups.readBackup(bytes.toByteArray().inputStream()), replace = true)
            assertNotNull(dao.account(goal.id))
            assertNull(dao.account(goal.id)?.desiredMonth)
        }
    }

    @Test fun collectionMergeRemapsProductCollisionAndIsIdempotent() = runBlocking {
        usingBackup { backups, db, _, _ ->
            val original = ShoppingItem("Produto da coleção", ListKind.SHOPPING, 500L, "Compras",
                ListPriority.MEDIUM, "", "", "", id = 1)
            db.shoppingDao().insert(original)
            val dao = db.shoppingCollectionDao()
            val firstCollection = ShoppingCollection("first", "Casa", collectionIcons.first(), collectionTints.first())
            val secondCollection = ShoppingCollection("second", "Favoritos")
            dao.save(firstCollection)
            dao.save(secondCollection)
            dao.link(CollectionProduct("first", 1))
            dao.link(CollectionProduct("second", 1))
            db.reserveLedgerDao().save(ReserveAccount("goal", "Meta", 50_000, 0, "HIGH", "ACTIVE", null, desiredMonth = "2027-04"))
            ShoppingRepository(db).setProductGoal(1, "goal")
            val bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
            val output = ByteArrayOutputStream()
            try { assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 80, output)) } finally { bitmap.recycle() }
            val jpeg = android.util.Base64.encodeToString(output.toByteArray(), android.util.Base64.NO_WRAP)
            ShoppingRepository(db).setProductPhoto(1, jpeg)
            db.reserveLedgerDao().savePhoto(GoalPhoto("goal", jpeg))
            val archive = backups.readBackup(export(backups).inputStream())
            db.shoppingDao().delete(original)
            db.shoppingDao().insert(original.copy(name = "Produto local"))
            backups.restore(archive, replace = false)
            backups.restore(archive, replace = false)
            val products = ShoppingRepository(db).items.first()
            assertEquals(2, products.size)
            val remapped = products.single { it.name == original.name }
            assertNotEquals(1L, remapped.id)
            assertEquals(firstCollection, dao.observe().first().single { it.id == firstCollection.id })
            assertEquals(ShoppingProductGoal(remapped.id, "goal"), dao.observeGoal(remapped.id).first())
            assertNull(dao.observeGoal(1).first())
            assertEquals(ProductPhoto(remapped.id, jpeg), dao.observePhoto(remapped.id).first())
            assertNull(dao.observePhoto(1).first())
            assertEquals("2027-04", db.reserveLedgerDao().account("goal")?.desiredMonth)
            assertEquals(GoalPhoto("goal", jpeg), db.reserveLedgerDao().observePhoto("goal").first())
            assertEquals(setOf(CollectionProduct("first", remapped.id), CollectionProduct("second", remapped.id)),
                dao.observeProducts().first().toSet())
            dao.delete(firstCollection)
            assertEquals(listOf(CollectionProduct("second", remapped.id)), dao.observeProducts().first())
            assertEquals(2, ShoppingRepository(db).items.first().size)
            assertTrue(db.checkoutDao().records().isEmpty())
        }
    }

    @Test fun restoresMultipleMascotImagesAndTheirIndependentOptions() = runBlocking {
        usingBackup { backups, _, settings, files ->
            val expression = br.com.contasalfa.mascot.MascotExpression.CONFIDENT
            val options = br.com.contasalfa.mascot.KyuMediaOptions(br.com.contasalfa.mascot.PhraseMode.RANDOM, 2,
                mapOf(2 to br.com.contasalfa.mascot.AvatarCrop(40, -25)))
            val legacy = File(files, "gojo_confiante.image")
            val alternate = File(files, "gojo_confiante_2.image")
            fun write(file: File, color: Int) {
                val bitmap = Bitmap.createBitmap(3, 3, Bitmap.Config.ARGB_8888)
                try {
                    bitmap.eraseColor(color)
                    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                } finally {
                    bitmap.recycle()
                }
            }
            write(legacy, Color.RED)
            write(alternate, Color.BLUE)
            val expected = alternate.readBytes()
            settings.savePhrases(expression, br.com.contasalfa.mascot.KyuPhrases(), options)
            settings.setKyuReduceMotion(true)
            val archive = backups.readBackup(export(backups).inputStream())
            assertTrue(alternate.delete())
            settings.setKyuReduceMotion(false)
            backups.restore(archive, replace = true)
            assertTrue(legacy.isFile)
            assertArrayEquals(expected, alternate.readBytes())
            assertEquals(options, settings.kyuMedia.first()[expression])
            assertTrue(settings.kyuReduceMotion.first())
        }
    }

    @Test fun restoresIndependentHomePresetsAndDayNightPalettesWithoutChangingFinances() = runBlocking {
        usingBackup { backups, db, settings, _ ->
            seed(db)
            val before = snapshot(db)
            val day = 0xFF126E92.toInt()
            val night = 0xFF9253AC.toInt()
            val modules = listOf(HomeModule.RECENT, HomeModule.INVOICE)
            val navigation = br.com.contasalfa.app.NavigationOptions(listOf(
                br.com.contasalfa.app.AppTab.PLANNING, br.com.contasalfa.app.AppTab.HOME,
                br.com.contasalfa.app.AppTab.ANALYSIS), floating = false, labels = false)
            val expression = br.com.contasalfa.mascot.MascotExpression.SERIOUS
            val phrases = br.com.contasalfa.mascot.KyuPhrases(br.com.contasalfa.mascot.PhraseMode.SEQUENTIAL,
                listOf("Primeira", "Segunda"))
            settings.setNavigation(navigation)
            settings.savePhrases(expression, phrases)
            settings.setAgendaList(true)
            val display = HomeDisplay(HomeDensity.SPACIOUS, HomeLimitStyle.SEGMENTS, setOf(HomeModule.RECENT))
            val editable = br.com.contasalfa.app.SemanticColors(
                light = mapOf(br.com.contasalfa.app.ColorRole.INCOME to day),
                dark = mapOf(br.com.contasalfa.app.ColorRole.ARC to night))
            settings.setHomeModules(HomeLayout.BENTO, modules, display)
            settings.setHomeModules(HomeLayout.AGENDA, emptyList())
            settings.applyAppearance(true, false, day, night, editable)
            val backup = backups.readBackup(export(backups).inputStream())
            settings.setHomeModules(HomeLayout.BENTO, listOf(HomeModule.LIMITS))
            settings.setAgendaList(false)
            backups.restore(backup, replace = false)
            assertEquals(listOf(HomeModule.LIMITS), settings.homeModules.first()[HomeLayout.BENTO])
            assertFalse(settings.agendaList.first())
            backups.restore(backup, replace = true)
            assertEquals(modules, settings.homeModules.first()[HomeLayout.BENTO])
            assertEquals(display, settings.homeDisplay.first()[HomeLayout.BENTO])
            assertEquals(editable, settings.semanticColors.first())
            assertEquals(emptyList<HomeModule>(), settings.homeModules.first()[HomeLayout.AGENDA])
            assertEquals(HomeLayout.ESSENTIAL.originalModules, settings.homeModules.first()[HomeLayout.ESSENTIAL])
            assertTrue(settings.agendaList.first())
            assertEquals(navigation, settings.navigation.first())
            assertEquals(phrases, settings.kyuPhrases.first()[expression])
            assertTrue(settings.systemTheme.first())
            assertEquals(day to night, settings.themeSeeds.first())
            assertEquals(before, snapshot(db))
            settings.restorePreferences(mapOf("accent_seed" to night, "light_theme" to true), replace = true)
            assertEquals(night to night, settings.themeSeeds.first())
            assertEquals(br.com.contasalfa.app.SemanticColors(), settings.semanticColors.first())
            assertFalse(settings.systemTheme.first())
            assertEquals(HomeLayout.BENTO.originalModules, settings.homeModules.first()[HomeLayout.BENTO])
        }
    }

    @Test fun interruptedRestoreRollsBackExternalStateBeforeOpeningTheApp() = runBlocking {
        usingBackup { backups, db, settings, files ->
            seed(db)
            val recovery = File(files, "restore-recovery.zip")
            ZipOutputStream(recovery.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry(MANIFEST_ENTRY))
                zip.write("""{"preferences":{"light_theme":true},"tools":{}}""".toByteArray())
                zip.closeEntry()
            }
            settings.setLightTheme(false)
            backups.recoverInterruptedRestore()
            assertEquals(true, settings.backupPreferences()["light_theme"])
            assertFalse(recovery.exists())
            assertEquals(1, db.openHelper.readableDatabase.query("SELECT id FROM transactions").use { it.count })
        }
    }

    @Test fun damagedArchiveLeavesExistingDataUntouched() = runBlocking {
        usingBackup { backups, db, settings, _ ->
            seed(db)
            settings.setLightTheme(true)
            val before = snapshot(db)
            val good = export(backups)
            val broken = good.copyOf(good.size / 2)
            assertTrue(runCatching { backups.readBackup(broken.inputStream()) }.isFailure)
            assertEquals(before, snapshot(db))
            assertEquals(true, settings.backupPreferences()["light_theme"])
        }
    }

    @Test fun schemaSixMigratesLegacyShoppingStatusAndMissingColumns() = runBlocking {
        usingBackup { backups, db, _, _ ->
            seed(db)
            val manifest = db.withTransaction { db.openHelper.readableDatabase.backupManifest(emptyMap()) }
                .put("schema", 6).put("format", 1).also { it.remove("media") }
            val tables = manifest.getJSONObject("tables")
            tables.remove("purchase_simulations")
            tables.getJSONArray("shopping_items").getJSONObject(0).put("status", "WANTED")
            for (column in listOf("dueDay", "card", "method", "firstInstallment", "totalInstallments", "category")) {
                tables.getJSONArray("fixed_items").getJSONObject(0).remove(column)
            }
            val zip = ByteArrayOutputStream()
            ZipOutputStream(zip).use {
                it.putNextEntry(ZipEntry(MANIFEST_ENTRY))
                it.write(manifest.toString().toByteArray())
                it.closeEntry()
            }
            val legacy = backups.readBackup(zip.toByteArray().inputStream())
            assertEquals(6, legacy.summary.schema)
            backups.restore(legacy, replace = true)
            val after = JSONObject(snapshot(db)).getJSONObject("tables")
            assertEquals("OPEN", after.getJSONArray("shopping_items").getJSONObject(0).getString("status"))
            assertTrue(after.getJSONArray("fixed_items").getJSONObject(0).isNull("card"))
            assertTrue(after.getJSONArray("fixed_items").getJSONObject(0).isNull("category"))
            assertEquals(0, after.getJSONArray("purchase_simulations").length())
        }
    }

    @Test fun manifestRejectsArchiveWithDeclaredImageMissing() = runBlocking {
        usingBackup { backups, db, _, _ ->
            val manifest = db.withTransaction {
                db.openHelper.readableDatabase.backupManifest(
                    emptyMap(),
                    mapOf("mascot/gojo_confiante.image" to byteArrayOf(1, 2, 3)),
                )
            }
            val archive = ByteArrayOutputStream().also { bytes ->
                ZipOutputStream(bytes).use { zip ->
                    zip.putNextEntry(ZipEntry(MANIFEST_ENTRY))
                    zip.write(manifest.toString().toByteArray())
                    zip.closeEntry()
                }
            }
            assertTrue(runCatching { backups.readBackup(archive.toByteArray().inputStream()) }.isFailure)
        }
    }

    @Test fun fullRoundTripRestoresAllTablesPreferencesAndCustomGojo() = runBlocking {
        usingBackup { backups, db, settings, files ->
            seed(db)
            settings.setLightTheme(true)
            settings.setAccentSeed(0xFFFFCC00.toInt())
            settings.setMascotEnabled(false)
            settings.setPrivateHome(true)
            val expectedSettings = settings.backupPreferences()
            val image = File(files, "gojo_confiante.image")
            Bitmap.createBitmap(3, 3, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.CYAN)
                image.outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }
                recycle()
            }
            val expectedImage = image.readBytes()
            val before = snapshot(db)
            val file = export(backups)
            db.withTransaction {
                listOf("transactions", "monthly_budgets", "credit_statements", "shopping_items",
                    "monthly_savings", "category_limits", "fixed_items", "monthly_payments", "recurring_statements")
                    .forEach { db.openHelper.writableDatabase.execSQL("DELETE FROM $it") }
            }
            settings.restorePreferences(emptyMap(), replace = true)
            assertTrue(image.delete())
            val parsed = backups.readBackup(file.inputStream())
            assertEquals(1, parsed.summary.transactions)
            assertEquals(1, parsed.summary.cards)
            assertEquals(1, parsed.summary.images)
            backups.restore(parsed, replace = true)
            assertEquals(before, snapshot(db))
            assertEquals(expectedSettings, settings.backupPreferences())
            assertArrayEquals(expectedImage, image.readBytes())
        }
    }

    @Test fun backupRestoresReserveMovementsWithoutDuplicatingAnOperationOnMerge() = runBlocking {
        usingBackup { backups, db, _, _ ->
            val dao = db.reserveLedgerDao()
            val day = LocalDate.of(2026, 11, 12).toEpochDay()
            dao.save(ReserveAccount(EMERGENCY_RESERVE_ID, "Reserva", 50_000, 0, "HIGH", "ACTIVE", 20_000))
            dao.insert(listOf(ReserveMovement("deposit", EMERGENCY_RESERVE_ID, day, 20_000),
                ReserveMovement("withdrawal", EMERGENCY_RESERVE_ID, day, -5_000)))
            val parsed = backups.readBackup(export(backups).inputStream())
            backups.restore(parsed, replace = true)
            backups.restore(parsed, replace = false)
            assertEquals(15_000L, dao.balance(EMERGENCY_RESERVE_ID))
            assertEquals(20_000L, checkNotNull(dao.account(EMERGENCY_RESERVE_ID)?.referenceCents))
            assertEquals(1, dao.operation("deposit").size)
            assertEquals(1, dao.operation("withdrawal").size)
        }
    }

    @Test fun backupRoundTripPreservesCheckoutDraftAndFinancialMonth() = runBlocking {
        usingBackup { backups, db, preferences, _ ->
            db.shoppingDao().insert(ShoppingItem("Produto", ListKind.SHOPPING, 1_000, "Compras",
                ListPriority.MEDIUM, "", "", "", id = 1))
            val repository = ShoppingRepository(db)
            val draft = CheckoutDraft("1", "draft-operation",
                """{"selected":{"1":true},"prices":{"1":"10,"},"date":"2026-12-01","dateText":"2026-12-","components":[],"goalAmounts":{"trip":"3,"}}""")
            repository.saveCheckoutDraft(draft)
            val scopedDraft = draft.copy(draftKey = SCOPED_CART_DRAFT_ID.toString(), operationId = "scoped-operation")
            repository.saveCheckoutDraft(scopedDraft)
            preferences.setFinancialMonthStart(12)
            val sensitivity = br.com.contasalfa.finance.InsightSensitivity(1000, 500, 4)
            preferences.setInsightSensitivity(sensitivity)
            val filter = br.com.contasalfa.finance.CalendarProjectionFilter.DUE
            val limit = LimitPresentation(0x123456, 80)
            preferences.setCalendarProjectionFilter(filter)
            preferences.setLimitPresentation("Transporte", limit)
            val backup = backups.readBackup(export(backups).inputStream())
            preferences.setFinancialMonthStart(1)
            preferences.setInsightSensitivity(br.com.contasalfa.finance.InsightSensitivity())
            preferences.setCalendarProjectionFilter(br.com.contasalfa.finance.CalendarProjectionFilter.ALL)
            preferences.setLimitPresentation("Transporte", null)
            backups.restore(backup, replace = true)
            backups.restore(backup, replace = false)
            val restored = checkNotNull(repository.checkoutDraft("1"))
            assertEquals(scopedDraft, repository.checkoutDraft(SCOPED_CART_DRAFT_ID.toString()))
            assertEquals(draft.operationId, restored.operationId)
            val body = org.json.JSONObject(restored.content)
            assertEquals("2026-12-", body.getString("dateText"))
            assertEquals("10,", body.getJSONObject("prices").getString("1"))
            assertEquals("3,", body.getJSONObject("goalAmounts").getString("trip"))
            assertEquals(12, preferences.backupPreferences()["financial_month_start"])
            assertEquals(sensitivity, preferences.insightSensitivity.first())
            assertEquals(filter, preferences.calendarProjectionFilter.first())
            assertEquals(limit, preferences.limitPresentation.first()[limitCategoryKey("Transporte")])
            assertTrue(limit.warns(80, 100))
            assertFalse(limit.warns(79, 100))
        }
    }

    @Test fun checkoutAdvanceSurvivesBackupAndRestoresItsQuotedCostOnUndo() = runBlocking {
        usingBackup { backups, db, _, _ ->
            val shopping = ShoppingRepository(db)
            val today = LocalDate.now().withDayOfMonth(1)
            val month = java.time.YearMonth.from(today)
            db.cardsDao().save(BankCard("advance-card", "Cartão", 0, 31, 15, null))
            db.shoppingDao().insert(ShoppingItem("Compra", ListKind.SHOPPING, 1_000, "Compras",
                ListPriority.MEDIUM, "", "", "", id = 1))
            val component = br.com.contasalfa.finance.CheckoutCardComponent("part", "advance-card", 31, 2,
                java.math.BigDecimal.ZERO, null)
            val original = shopping.confirmCheckout(CheckoutConfirmation("advance-backup", mapOf(1L to 1_000L), 0, 0, 0,
                listOf(component), emptyMap(), today, true))
            val purchase = original.cardPurchaseIds().single()
            val cards = CardRepository(db)
            cards.advance(purchase, br.com.contasalfa.finance.CardAdvance(2, month, 25), today)
            val archive = backups.readBackup(export(backups).inputStream())
            backups.restore(archive, replace = true)
            repeat(2) { backups.restore(archive, replace = false) }
            assertEquals(mapOf(1L to 975L), shopping.observeCheckoutCosts().first())
            cards.reverseAdvance(purchase, 2)
            assertEquals(original.productEffectiveCosts(), shopping.observeCheckoutCosts().first())
        }
    }

    @Test fun checkoutMergeRemapsBothIdsAndReversedHistorySurvivesProductDeletion() = runBlocking {
        usingBackup { backups, db, _, _ ->
            val shopping = ShoppingRepository(db)
            val item = ShoppingItem("Compra original", ListKind.SHOPPING, 1_000, "Compras",
                ListPriority.MEDIUM, "", "", "", id = 1)
            db.shoppingDao().insert(item)
            val command = CheckoutConfirmation("backup-checkout", mapOf(1L to 1_000L), 0, 0,
                1_000, emptyList(), emptyMap(), LocalDate.now(), true)
            shopping.confirmCheckout(command)
            val archive = backups.readBackup(export(backups).inputStream())
            db.withTransaction {
                val sql = db.openHelper.writableDatabase
                sql.execSQL("DELETE FROM checkout_products")
                sql.execSQL("DELETE FROM checkout_records")
                sql.execSQL("UPDATE transactions SET description='Movimento local' WHERE id=1")
                sql.execSQL("UPDATE shopping_items SET name='Produto local' WHERE id=1")
            }
            backups.restore(archive, replace = false)
            backups.restore(archive, replace = false)
            val record = checkNotNull(db.checkoutDao().record(command.id))
            val productId = db.checkoutDao().products(command.id).single()
            assertTrue(productId != 1L && record.cashExpenseId != 1L)
            assertEquals(record.cashExpenseId, db.shoppingDao().find(productId)?.expenseId)
            val snapshot = org.json.JSONObject(record.snapshot)
            assertEquals(productId, snapshot.getJSONArray("products").getJSONObject(0).getLong("id"))
            assertEquals(record, shopping.confirmCheckout(command.copy(products = mapOf(productId to 1_000L))))
            assertTrue(shopping.reverseCheckoutForProduct(productId))
            shopping.delete(checkNotNull(db.shoppingDao().find(productId)))
            val reversed = backups.readBackup(export(backups).inputStream())
            backups.restore(reversed, replace = true)
            assertTrue(org.json.JSONObject(checkNotNull(db.checkoutDao().record(command.id)).snapshot).has("reversedOn"))
            assertTrue(db.checkoutDao().products(command.id).isEmpty())
            assertEquals("Produto local", db.shoppingDao().find(1)?.name)
        }
    }

    @Test fun mergeRemapsCollidingExpenseIdAndDoesNotDuplicateOnRetry() = runBlocking {
        usingBackup { backups, db, _, _ ->
            seed(db)
            val archived = backups.readBackup(export(backups).inputStream())
            db.withTransaction {
                db.openHelper.writableDatabase.execSQL("UPDATE transactions SET description='Local' WHERE id=1")
            }
            backups.restore(archived, replace = false)
            backups.restore(archived, replace = false)
            db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM transactions").use {
                assertTrue(it.moveToFirst())
                assertEquals(2, it.getInt(0))
            }
            db.openHelper.readableDatabase.query(
                "SELECT t.description FROM shopping_items s JOIN transactions t ON t.id=s.expenseId ORDER BY s.id",
            ).use {
                assertTrue(it.moveToFirst())
                assertEquals("Local", it.getString(0))
                assertTrue(it.moveToNext())
                assertEquals("Parcela", it.getString(0))
                assertFalse(it.moveToNext())
            }
        }
    }

    @Test fun restoreRemapsSimulationCashLinkAndKeepsScheduledCategory() = runBlocking {
        usingBackup { backups, db, _, _ ->
            val shopping = ShoppingRepository(db)
            shopping.save(ShoppingItem("Fone", ListKind.WISH, 9_000L, "Áudio", ListPriority.MEDIUM, "", "", ""))
            val item = shopping.items.first().single()
            val today = LocalDate.now()
            val month = YearMonth.from(today)
            val draft = PurchaseSimulationDraft("Com entrada", "Fone novo", "Áudio", 9_000L,
                month.plusMonths(1), PurchaseTerms.NoInterest(2), PurchasePayment(month, 1_000L))
            val id = shopping.saveSimulation(item.id, draft)
            val converted = shopping.convertSimulation(item.id, id, PurchaseConversion(today, today))
            val paidExpenseId = checkNotNull(converted.paidExpenseId)
            val archived = backups.readBackup(export(backups).inputStream())
            db.withTransaction {
                db.openHelper.writableDatabase.execSQL("UPDATE transactions SET description='Outra despesa' WHERE id=?",
                    arrayOf(paidExpenseId))
            }
            repeat(2) { backups.restore(archived, replace = false) }
            val remapped = shopping.items.first().single { it.expenseId != paidExpenseId }
            val restored = shopping.observeSimulations(remapped.id).first().single()
            assertEquals(remapped.expenseId, restored.convertedExpenseId)
            assertEquals("Fone novo", db.financeDao().findTransaction(checkNotNull(restored.convertedExpenseId))?.description)
            assertEquals(draft.quote, restored.draft.quote)
            assertEquals(converted.obligationIds.toSet(), db.planningDao().allFixed().map { it.id }.toSet())
            assertTrue(db.planningDao().allFixed().all { it.category == "Áudio" })

            backups.restore(archived, replace = true)
            val replaced = shopping.items.first().single()
            val replacedSimulation = shopping.observeSimulations(replaced.id).first().single()
            assertEquals(paidExpenseId, replacedSimulation.convertedExpenseId)
            assertEquals(converted.obligationIds.toSet(), db.planningDao().allFixed().map { it.id }.toSet())
            assertTrue(db.planningDao().allFixed().all { it.category == "Áudio" })
        }
    }

    @Test fun scenarioBackupRoundTripAndMergePreserveOfficialRecords() = runBlocking {
        usingBackupWithScenarios { backups, db, preferences, _, scenarios ->
            seed(db)
            val month = YearMonth.of(2027, 1)
            preferences.setFinancialMonthStart(25)
            preferences.setLimitPresentation("Compras", LimitPresentation(null, 80))
            val planning = PlanningRepository(db, preferences)
            planning.addFixed(month, FixedDraft("Receita do cenário", 40_000, true, 26, "", null, null, null))
            planning.saveLimits(month, listOf(CategoryLimitChange(null, "Compras", 8_000,
                br.com.contasalfa.data.defaultLimitIcon("Compras"), recurring = true)))
            val finance = FinanceRepository(db)
            val next = month.plusMonths(1)
            finance.setSavingsTarget(next, 3_000)
            val ledger = db.reserveLedgerDao()
            ledger.save(ReserveAccount("scenario-goal", "Meta individual", 5_000, 500, "HIGH", "ACTIVE", null))
            ledger.save(ReserveAccount(EMERGENCY_RESERVE_ID, "Reserva", 10_000, 1_000, "HIGH", "ACTIVE", null))
            ledger.insert(listOf(ReserveMovement("scenario-deposit", EMERGENCY_RESERVE_ID, month.atDay(25).toEpochDay(), 2_000)))
            val official = snapshot(db)
            val savedPreferences = preferences.backupPreferences()
            val date = month.atDay(25)
            val officialReference = finance.observeScenarioReference(date, 25).first()
            val officialBudget = br.com.contasalfa.finance.calculateMonthlyBudget(finance.observeSummary(month).first(), date)
            val officialLedger = finance.observeLedger(month, 25).first()
            val officialWarnings = finance.observeLimitWarnings(month, 25, preferences.limitPresentation.first()).first()
            suspend fun assertOfficialStateUnchanged() {
                assertEquals(officialReference, finance.observeScenarioReference(date, 25).first())
                assertEquals(officialBudget, br.com.contasalfa.finance.calculateMonthlyBudget(finance.observeSummary(month).first(), date))
                assertEquals(officialLedger, finance.observeLedger(month, 25).first())
                assertEquals(officialWarnings, finance.observeLimitWarnings(month, 25, preferences.limitPresentation.first()).first())
                assertEquals(official, snapshot(db))
                assertEquals(savedPreferences, preferences.backupPreferences())
            }

            assertTrue(officialWarnings.isNotEmpty())
            assertTrue(officialReference.margins.values.any { it != null })
            assertTrue(officialReference.officialSources.any {
                it.type == br.com.contasalfa.finance.ScenarioSourceType.SAVINGS_PLAN
            })
            val bill = br.com.contasalfa.finance.ScenarioBill("a:2027-02", "Fatura teste", month.plusMonths(1).atDay(26), 500,
                listOf(br.com.contasalfa.finance.ScenarioBillPart("purchase:2", "Parcela teste", 300)))
            val advance = br.com.contasalfa.finance.ScenarioAdvance(bill, month.atDay(26), "purchase:2")
            val goal = officialReference.officialSources.single { it.id == "goal:scenario-goal:$next" }
            val draw = officialReference.officialSources.single { it.id == "reserve:draw:$next" }
            assertEquals(5_000L, goal.maximumCents)
            assertEquals(2_000L, draw.maximumCents)
            fun funding(source: br.com.contasalfa.finance.ScenarioOfficialSource, cents: Long) =
                ScenarioChange(source.month, source.title, 0,
                    officialChange = br.com.contasalfa.finance.ScenarioOfficialChange(source, cents))
            val scenario = FinancialScenario("scenario", "Original",
                ScenarioReference(20_000, mapOf(month to 30_000L, next to 20_000L), 25, listOf(bill), listOf(goal, draw)),
                listOf(ScenarioChange(month, "Hipótese", -3_000, lastMonth = null), funding(goal, 1_000), funding(draw, 900),
                    ScenarioChange(month, "Antecipação", 0, advance = advance),
                    ScenarioChange(month, "Aquisição", 0, purchase = ScenarioPurchase(month.atDay(1), 1_000, 200,
                        listOf(ScenarioCardPayment("sim-card", "Cartão simulado", 15, 5, 2,
                            java.math.BigDecimal("10"), null, 2_000))))))
            val local = scenario.copy(id = "local", name = "Só local")
            scenarios.save(scenario)
            assertOfficialStateUnchanged()
            val archive = backups.readBackup(export(backups).inputStream())
            assertEquals(listOf(scenario), archive.scenarios)

            scenarios.delete(scenario.id)
            scenarios.save(local)
            assertOfficialStateUnchanged()
            repeat(2) {
                backups.restore(archive, replace = false)
                assertOfficialStateUnchanged()
            }
            assertEquals(listOf(local, scenario), scenarios.scenarios.first())
            scenarios.save(scenario.copy(name = "Editado localmente"))
            assertOfficialStateUnchanged()
            backups.restore(archive, replace = false)
            assertOfficialStateUnchanged()
            assertEquals("Editado localmente", scenarios.scenarios.first().single { it.id == scenario.id }.name)

            backups.restore(archive, replace = true)
            assertOfficialStateUnchanged()
            assertEquals(listOf(scenario), scenarios.scenarios.first())
            val legacy = db.withTransaction { db.openHelper.readableDatabase.backupManifest(savedPreferences) }
            val bytes = ByteArrayOutputStream()
            ZipOutputStream(bytes).use {
                it.putNextEntry(ZipEntry(MANIFEST_ENTRY))
                it.write(legacy.toString().toByteArray())
                it.closeEntry()
            }
            val older = backups.readBackup(bytes.toByteArray().inputStream())
            assertNull(older.scenarios)
            backups.restore(older, replace = true)
            assertOfficialStateUnchanged()
            assertEquals(listOf(scenario), scenarios.scenarios.first())

            scenarios.save(scenario.copy(name = "Modificado", changes = emptyList()))
            scenarios.save(scenario.copy(id = "copy"))
            scenarios.reviseReference("copy", officialReference)
            assertOfficialStateUnchanged()
            scenarios.delete("copy")
            assertOfficialStateUnchanged()
        }
    }

    private suspend fun export(backups: BackupRepository) = ByteArrayOutputStream().also { backups.writeBackup(it) }.toByteArray()

    private suspend fun snapshot(db: ContasAlfaDatabase) = db.withTransaction {
        db.openHelper.readableDatabase.backupManifest(emptyMap()).toString()
    }

    private suspend fun seed(db: ContasAlfaDatabase) = db.withTransaction {
        val sql = db.openHelper.writableDatabase
        sql.execSQL("INSERT INTO transactions (id,amountCents,description,type,dateEpochDay,category,purchaseDay,creditGroup) VALUES (1,1200,'Parcela','EXPENSE',20800,'Compras',20780,'grupo')")
        sql.execSQL("INSERT INTO shopping_items (id,name,kind,priority,category,platform,link,notes,status,price,expenseId) VALUES (1,'Item','SHOPPING','HIGH','','loja','','nota','BOUGHT',1200,1)")
        sql.execSQL("INSERT INTO fixed_items (id,name,cents,income,starts,card,dueDay,method,firstInstallment,totalInstallments) VALUES ('fixo','Fixo',2500,0,'2026-11','Cartão',10,'Crédito',1,2)")
        sql.execSQL("INSERT INTO monthly_payments (month,id,paid,paidEpochDay) VALUES ('2026-11','fixo',1,20780)")
        sql.execSQL("INSERT INTO monthly_budgets VALUES ('2026-11',8900)")
        sql.execSQL("INSERT INTO credit_statements VALUES ('2026-11',2000,1)")
        sql.execSQL("INSERT INTO recurring_statements VALUES ('2026-11',2000)")
        sql.execSQL("INSERT INTO category_limits VALUES ('2026-11','Compras',7000,'LEISURE')")
        sql.execSQL("INSERT INTO monthly_savings VALUES ('2026-11',60000,3000)")
    }

    private suspend fun usingBackup(block: suspend (BackupRepository, ContasAlfaDatabase, PreferencesRepository, File) -> Unit) =
        usingBackupWithScenarios { backups, db, preferences, temp, _ -> block(backups, db, preferences, temp) }

    private suspend fun usingBackupWithScenarios(
        block: suspend (BackupRepository, ContasAlfaDatabase, PreferencesRepository, File, ScenarioStore) -> Unit,
    ) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val temp = File(context.cacheDir, java.util.UUID.randomUUID().toString()).apply { mkdirs() }
        val wrapper = object : ContextWrapper(context) {
            override fun getFilesDir() = temp
            override fun getCacheDir() = temp
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val preferences = PreferencesRepository(PreferenceDataStoreFactory.create(scope = scope) {
            File(temp, "test.preferences_pb")
        })
        val scenarios = ScenarioStore(PreferenceDataStoreFactory.create(scope = scope) {
            File(temp, "test_scenarios.preferences_pb")
        })
        val db = Room.inMemoryDatabaseBuilder(context, ContasAlfaDatabase::class.java).build()
        try {
            block(BackupRepository(wrapper, db, preferences, scenarios) {}, db, preferences, temp, scenarios)
        } finally {
            db.close()
            scope.cancel()
            temp.deleteRecursively()
        }
    }
}

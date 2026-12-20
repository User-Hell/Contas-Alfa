package br.com.contasalfa

import kotlinx.coroutines.flow.first

import android.app.Application
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.runBlocking
import androidx.room.Room
import br.com.contasalfa.backup.BackupRepository
import br.com.contasalfa.data.ContasAlfaDatabase
import br.com.contasalfa.data.CardRepository
import br.com.contasalfa.data.migrateFinance7To8
import br.com.contasalfa.data.migrateFinance8To9
import br.com.contasalfa.data.migrateFinance9To10
import br.com.contasalfa.data.migrateFinance10To11
import br.com.contasalfa.data.migrateFinance11To12
import br.com.contasalfa.data.migrateFinance12To13
import br.com.contasalfa.data.migrateFinance13To14
import br.com.contasalfa.data.migrateFinance14To15
import br.com.contasalfa.data.migrateFinance15To16
import br.com.contasalfa.data.migrateFinance16To17
import br.com.contasalfa.data.migrateFinance17To18
import br.com.contasalfa.data.migrateFinance18To19
import br.com.contasalfa.data.migrateFinance19To20
import br.com.contasalfa.data.migrateFinance20To21
import br.com.contasalfa.data.migrateFinance21To22
import br.com.contasalfa.data.migrateFinance22To23
import br.com.contasalfa.data.migrateFinance23To24
import br.com.contasalfa.data.migrateFinance24To25
import br.com.contasalfa.data.migrateFinance25To26
import br.com.contasalfa.data.migrateFinance26To27
import br.com.contasalfa.data.migrateFinance27To28
import br.com.contasalfa.data.migrateFinance28To29
import br.com.contasalfa.data.migrateFinance29To30
import br.com.contasalfa.data.FinanceRepository
import br.com.contasalfa.data.migrateFinance1To2
import br.com.contasalfa.data.migrateFinance2To3
import br.com.contasalfa.data.migrateFinance3To4
import br.com.contasalfa.data.migrateFinance4To5
import br.com.contasalfa.data.migrateFinance5To6
import br.com.contasalfa.data.migrateFinance6To7
import br.com.contasalfa.data.PlanningRepository
import br.com.contasalfa.data.ShoppingRepository
import br.com.contasalfa.data.PreferencesRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException

class ContasAlfaApplication : Application() {
    private val observations = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO,
    )

    override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(DemoEnvironment.initialize(base))
    }

    override fun onCreate() {
        super.onCreate()
        if (DemoEnvironment.active) return
        if (br.com.contasalfa.mascot.hasMascotRecovery(this)) {
            try {
                runBlocking { br.com.contasalfa.mascot.recoverMascotDraft(this@ContasAlfaApplication) { preferencesRepository.committedKyuMedia() } }
            } catch (failure: Exception) {
                android.util.Log.e("Arcanum", "Recuperação de mídia do Kyu pendente.", failure)
            }
        }
        if (backups.hasInterruptedRestore()) {
            runBlocking { backups.recoverInterruptedRestore() }
        }
        financeTools.schedule()
        if (backups.backupFolder.value != null) br.com.contasalfa.backup.scheduleAutomaticBackup(this, true)
        observations.launch {
            while (true) {
                try {
                    financeTools.watchLimits()
                    break
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    android.util.Log.e("Arcanum", "Observação de limites interrompida.", failure)
                    delay(30_000)
                }
            }
        }
    }

    internal val database by lazy {
        if (DemoEnvironment.active) Room.inMemoryDatabaseBuilder(this, ContasAlfaDatabase::class.java).build()
        else
        Room.databaseBuilder(this, ContasAlfaDatabase::class.java, "contas-alfa.db")
            .addMigrations(migrateFinance1To2, migrateFinance2To3, migrateFinance3To4,
                migrateFinance4To5, migrateFinance5To6, migrateFinance6To7, migrateFinance7To8, migrateFinance8To9, migrateFinance9To10,
                migrateFinance10To11, migrateFinance11To12, migrateFinance12To13, migrateFinance13To14, migrateFinance14To15, migrateFinance15To16, migrateFinance16To17, migrateFinance17To18, migrateFinance18To19, migrateFinance19To20, migrateFinance20To21, migrateFinance21To22, migrateFinance22To23, migrateFinance23To24, migrateFinance24To25, migrateFinance25To26, migrateFinance26To27, migrateFinance27To28, migrateFinance28To29, migrateFinance29To30).build()
    }

    internal val financeTools by lazy { br.com.contasalfa.tools.FinanceTools(this) }
    internal val cardRepository by lazy { CardRepository(database) }
    val shoppingRepository by lazy { ShoppingRepository(database) }
    internal val reserveLedger by lazy { br.com.contasalfa.data.ReserveLedgerRepository(database, financeRepository) {
        preferencesRepository.financialMonthStart.first()
    } }
    val financeRepository by lazy { FinanceRepository(database, planningRepository::importOnce, preferencesRepository.registrationRules) }
    internal val planningRepository by lazy { PlanningRepository(database, preferencesRepository) }
    internal val backups by lazy { BackupRepository(this, database, preferencesRepository, planningRepository::importOnce) }

    val preferencesRepository by lazy {
        if (DemoEnvironment.active) PreferencesRepository(DemoPreferences()) else PreferencesRepository(this)
    }
    private val demoSeedLock = kotlinx.coroutines.sync.Mutex()
    private var demoReady = false

    internal suspend fun prepareDemo() = demoSeedLock.withLock {
        if (!demoReady) {
            seedDemo()
            demoReady = true
        }
    }

    internal val scenarioStore by lazy {
        if (DemoEnvironment.active) br.com.contasalfa.data.ScenarioStore(DemoPreferences())
        else br.com.contasalfa.data.ScenarioStore(this)
    }
}

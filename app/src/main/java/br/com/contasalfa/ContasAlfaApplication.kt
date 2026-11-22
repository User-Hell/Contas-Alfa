package br.com.contasalfa

import android.app.Application
import androidx.room.Room
import br.com.contasalfa.data.ContasAlfaDatabase
import br.com.contasalfa.data.FinanceRepository
import br.com.contasalfa.data.PreferencesRepository

class ContasAlfaApplication : Application() {
    private val database by lazy {
        Room.databaseBuilder(this, ContasAlfaDatabase::class.java, "contas-alfa.db").build()
    }

    val financeRepository by lazy { FinanceRepository(database.financeDao()) }
    val preferencesRepository by lazy { PreferencesRepository(this) }
}

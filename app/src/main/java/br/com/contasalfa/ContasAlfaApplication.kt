package br.com.contasalfa

import android.app.Application
import androidx.room.Room
import br.com.contasalfa.data.ContasAlfaDatabase

class ContasAlfaApplication : Application() {
    val database by lazy {
        Room.databaseBuilder(this, ContasAlfaDatabase::class.java, "contas-alfa.db").build()
    }
}

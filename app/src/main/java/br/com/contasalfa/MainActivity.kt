package br.com.contasalfa

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import br.com.contasalfa.app.ContasAlfaApp
import br.com.contasalfa.app.ContasAlfaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ContasAlfaTheme { ContasAlfaApp() }
        }
    }
}

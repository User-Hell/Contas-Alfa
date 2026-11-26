package br.com.contasalfa

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import android.graphics.Color
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.com.contasalfa.app.FinanceViewModel
import br.com.contasalfa.app.ContasAlfaApp
import br.com.contasalfa.app.ContasAlfaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val model: FinanceViewModel = viewModel()
            val seed by model.accentSeed.collectAsStateWithLifecycle()
            val light by model.lightTheme.collectAsStateWithLifecycle()
            SideEffect {
                val style = if (light) SystemBarStyle.light(Color.TRANSPARENT, Color.BLACK)
                    else SystemBarStyle.dark(Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            ContasAlfaTheme(dark = !light, seed = seed) { ContasAlfaApp(model) }
        }
    }
}

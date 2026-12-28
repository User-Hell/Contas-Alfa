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

open class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val ready = androidx.compose.runtime.produceState(!DemoEnvironment.active) {
                if (DemoEnvironment.active) {
                    try {
                        (application as ContasAlfaApplication).prepareDemo()
                        value = true
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        android.util.Log.e("Arcanum", "Falha ao iniciar a demonstração", failure)
                        finishDemo()
                    }
                }
            }
            if (!ready.value) {
                androidx.compose.material3.CircularProgressIndicator()
                return@setContent
            }
            val model: FinanceViewModel = viewModel()
            val iconStyle by model.iconStyle.collectAsStateWithLifecycle()
            val semantic by model.semanticColors.collectAsStateWithLifecycle()
            val seeds by model.themeSeeds.collectAsStateWithLifecycle()
            val followsSystem by model.systemTheme.collectAsStateWithLifecycle()
            val manualLight by model.lightTheme.collectAsStateWithLifecycle()
            br.com.contasalfa.app.PreviewRoot {
            val light = if (br.com.contasalfa.app.LocalR2.current != null) false else if (followsSystem) !androidx.compose.foundation.isSystemInDarkTheme() else manualLight
            val seed = if (light) seeds.first else seeds.second
            SideEffect {
                val style = if (light) SystemBarStyle.light(Color.TRANSPARENT, Color.BLACK)
                    else SystemBarStyle.dark(Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            ContasAlfaTheme(dark = !light, seed = seed, overrides = if (light) semantic.light else semantic.dark) {
                androidx.compose.runtime.CompositionLocalProvider(
                    br.com.contasalfa.app.LocalArcanumIconStyle provides br.com.contasalfa.app.ArcanumIconStyle.fromName(iconStyle),
                    br.com.contasalfa.feature.LocalDemoExit provides if (DemoEnvironment.active) ::finishDemo else null,
                ) {
                ContasAlfaApp(model, onStartDemo = {
                    startActivity(android.content.Intent(this, DemoActivity::class.java)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                }, onExitDemo = ::finishDemo)
                }
                }
            }
        }
    }
}

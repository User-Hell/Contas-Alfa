package br.com.contasalfa.data

import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.*
import br.com.contasalfa.app.*
import org.junit.Rule
import org.junit.Test

/** Supplement the launch test with a sweep using the actual navigation graph. */
class R2RoutesTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    @Test fun routes(){
        val args=InstrumentationRegistry.getArguments()
        val activity=ui.activity
        val phase=args.getString("routePhase")
        if(activity.packageName!="br.com.contasalfa.preview"||phase !in listOf("empty","populated"))return
        lateinit var nav:androidx.navigation.NavHostController
        var current by mutableStateOf(R2.Amber)
        ui.runOnIdle{
            activity.setContent{
                val controller=androidx.navigation.compose.rememberNavController()
                SideEffect { nav=controller }
                CompositionLocalProvider(LocalR2 provides current){
                    ContasAlfaTheme(dark=true){ContasAlfaApp(nav=controller)}
                }
            }
        }
        ui.waitForIdle()
        val routes=ui.runOnIdle{nav.graph.mapNotNull{it.route}}
        val month=DemoEnvironment.month().toString()
        val paths=routes.mapNotNull{
            when{
                it=="kyu-expression/{name}"->"kyu-expression/CONFIDENT"
                it=="goal-details/{id}"&&phase=="populated"->"goal-details/"+VisualScene.goals.first().id
                it.startsWith("planning-limits/")->"planning-limits/"+month
                it.startsWith("planning-records/")->"planning-records/"+month
                '{' in it->null
                else->it
            }
        }.distinct()
        check(paths.size>=15)
        for(look in R2.entries){
            ui.runOnIdle{current=look}
            for(path in paths){
                ui.runOnIdle{nav.navigate(path){popUpTo(nav.graph.startDestinationId);launchSingleTop=true}}
                ui.waitForIdle()
                Thread.sleep(180)
                ui.waitForIdle()
                ui.onAllNodes(isRoot()).onFirst().assertIsDisplayed()
                println("R2 route $phase ${look.name} $path")
            }
        }
        InstrumentationRegistry.getInstrumentation().sendStatus(0,android.os.Bundle().apply{
            putString("routes","$phase: ${paths.size} x ${R2.entries.size} = ${paths.joinToString()}")
        })
    }
}

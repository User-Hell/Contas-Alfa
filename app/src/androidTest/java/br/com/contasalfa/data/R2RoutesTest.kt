package br.com.contasalfa.data

import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.*
import br.com.contasalfa.app.*
import org.junit.Rule
import org.junit.Test

/** Supplement the launch test with a sweep using the actual navigation graph. */
class R2RoutesTest {
    @get:Rule val rule=ActivityScenarioRule(MainActivity::class.java)
    @Test fun routes(){
        val args=InstrumentationRegistry.getArguments()
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        lateinit var activity:MainActivity
        rule.scenario.onActivity { activity=it }
        fun main(block:()->Unit)=instrumentation.runOnMainSync { block() }
        val phase=args.getString("routePhase")
        if(activity.packageName!="br.com.contasalfa.preview"||phase !in listOf("empty","populated"))return
        val ready=java.util.concurrent.CountDownLatch(1)
        lateinit var nav:androidx.navigation.NavHostController
        var current by mutableStateOf(R2.Amber)
        main{
            activity.setContent{
                val controller=androidx.navigation.compose.rememberNavController()
                SideEffect { nav=controller;ready.countDown() }
                CompositionLocalProvider(LocalR2 provides current){
                    ContasAlfaTheme(dark=true){ContasAlfaApp(nav=controller)}
                }
            }
        }
        check(ready.await(15,java.util.concurrent.TimeUnit.SECONDS))
        instrumentation.waitForIdleSync()
        lateinit var routes:List<String>
        main{routes=nav.graph.mapNotNull{it.route}}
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
            main{current=look}
            for(path in paths){
                main{nav.navigate(path){popUpTo(nav.graph.startDestinationId);launchSingleTop=true}}
                Thread.sleep(550)
                instrumentation.waitForIdleSync()
                main {
                    val root=activity.window.decorView
                    check(root.isShown && root.width>0 && root.height>0 && nav.currentDestination!=null)
                }
                println("R2 route $phase ${look.name} $path")
            }
        }
        InstrumentationRegistry.getInstrumentation().sendStatus(0,android.os.Bundle().apply{
            putString("routes","$phase: ${paths.size} x ${R2.entries.size} = ${paths.joinToString()}")
        })
    }
}

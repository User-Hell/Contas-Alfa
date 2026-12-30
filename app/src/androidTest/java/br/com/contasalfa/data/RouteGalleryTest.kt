package br.com.contasalfa.data

import androidx.activity.compose.setContent
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.ContasAlfaApplication
import br.com.contasalfa.MainActivity
import br.com.contasalfa.app.*
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

/** Isolated synthetic scenes, rendered through the real route graph on the platform clock. */
class RouteGalleryTest {
    @get:Rule(order=0) val clock=SceneClock()
    @get:Rule(order=1) val rule=ActivityScenarioRule(MainActivity::class.java)

    @Test fun inspectRoutes(){
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val args=InstrumentationRegistry.getArguments()
        lateinit var activity:MainActivity
        rule.scenario.onActivity { activity=it }
        org.junit.Assume.assumeTrue(activity.packageName=="br.com.contasalfa.cadastros.test" &&
            args.getString("structure")=="disposable")
        val app=activity.application as ContasAlfaApplication
        runBlocking {
            app.preferencesRepository.setHomeLayout(HomeLayout.BENTO)
            VisualScene.populate(app)
        }
        val ready=java.util.concurrent.CountDownLatch(1)
        lateinit var nav:androidx.navigation.NavHostController
        val dark=args.getString("scheme")=="dark"
        instrumentation.runOnMainSync {
            activity.setContent {
                val controller=androidx.navigation.compose.rememberNavController()
                androidx.compose.runtime.SideEffect { nav=controller;ready.countDown() }
                ContasAlfaTheme(dark=dark,seed=if(dark)CarbonAccent else DefaultAccent) {
                    ContasAlfaApp(nav=controller)
                }
            }
        }
        check(ready.await(15,java.util.concurrent.TimeUnit.SECONDS))
        instrumentation.waitForIdleSync()
        lateinit var routes:List<String>
        instrumentation.runOnMainSync {routes=nav.graph.mapNotNull{it.route}}
        val month=VisualScene.december
        check(routes.size>=30)
        for(route in routes){
            val path=when{
                route=="kyu-expression/{name}" -> "kyu-expression/CONFIDENT"
                route=="goal-details/{id}" -> "goal-details/"+VisualScene.goals.first().id
                route.startsWith("planning-limits/") -> "planning-limits/$month"
                route.startsWith("planning-records/") -> "planning-records/$month"
                '{' in route -> continue
                else -> route
            }
            instrumentation.runOnMainSync {
                nav.navigate(path){popUpTo(nav.graph.startDestinationId);launchSingleTop=true}
            }
            Thread.sleep(950)
            instrumentation.waitForIdleSync()
            var actual:String?=null
            instrumentation.runOnMainSync {actual=nav.currentDestination?.route}
            instrumentation.sendStatus(2,android.os.Bundle().apply{putString("scene","$path -> $actual")})
            val image=checkNotNull(instrumentation.uiAutomation.takeScreenshot())
            java.io.File(activity.cacheDir,"rota-${path.substringBefore('/')}.jpg").outputStream().use{
                check(image.compress(android.graphics.Bitmap.CompressFormat.JPEG,94,it))
            }
            image.recycle()
            check(actual==route){"$path abriu $actual"}
        }
    }
}

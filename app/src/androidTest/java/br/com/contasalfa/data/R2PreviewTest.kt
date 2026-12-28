package br.com.contasalfa.data

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.ContasAlfaApplication
import br.com.contasalfa.MainActivity
import br.com.contasalfa.DemoEnvironment
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import java.io.File

class R2PreviewTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private fun tag(id:String):SemanticsNodeInteraction{
        ui.waitUntil(15000){ui.onAllNodesWithTag(id).fetchSemanticsNodes().isNotEmpty()}
        return ui.onAllNodesWithTag(id).onFirst()
    }
    private fun snap(name:String){
        ui.waitForIdle()
        Thread.sleep(650)
        ui.waitForIdle()
        val node=if(name.endsWith("-entry")) ui.onNode(isDialog()) else ui.onAllNodes(isRoot()).onLast()
        val image=node.captureToImage().asAndroidBitmap()
        File(ui.activity.cacheDir,"r2-$name.png").outputStream().use{check(image.compress(Bitmap.CompressFormat.PNG,100,it))}
    }
    @Test fun navigate(){
        val app=ui.activity.application as ContasAlfaApplication
        if(app.packageName!="br.com.contasalfa.preview"||InstrumentationRegistry.getArguments().getString("freshPreview")!="yes")return
        check(!DemoEnvironment.active)
        tag("look-Amber")
        snap("empty")
        val date=DemoEnvironment.today()
        runBlocking {
            VisualScene.seedShopping(app.shoppingRepository)
            VisualScene.seedGoals(app.database)
            VisualScene.seedReserve(app.database)
            val dao=app.database.cardsDao()
            dao.save(BankCard("atlas","Atlas",0xff2c3e6bL,14,21,250000L,35))
            dao.save(BankCard("lago","Lago",0xff254e46L,3,10,100000L,30))
            dao.save(CardPurchase("studio","atlas",78000L,1,date.toEpochDay(),DemoEnvironment.month().toString(),"Casa Som","Compras"))
            listOf(464000L,-144500L,-1990L,-11000L,-2840L,-21850L).forEachIndexed{i,n->
                app.financeRepository.saveTransaction(TransactionEntity(kotlin.math.abs(n),"Exemplo "+i,
                    if(n>0)TransactionType.INCOME else TransactionType.EXPENSE,
                    date.minusDays((5-i).coerceAtMost(date.dayOfMonth-1).toLong()).toEpochDay(),"Casa"),null,1)
            }
        }
        for(style in listOf("Amber","Coral","Jade","Cyan")){
            tag("look-"+style).performScrollTo().assertIsDisplayed().performClick()
            snap(style+"-home")
            if(style=="Jade"){
                val plus=tag("tab-new")
                check(kotlin.math.abs(plus.fetchSemanticsNode().boundsInRoot.center.x-ui.activity.window.decorView.width/2f)<2f)
                plus.performClick()
            }else ui.onAllNodesWithText("Lançar").onFirst().performScrollTo().performClick()
            fun press(label:String){
                ui.waitUntil(12000){ui.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()}
                ui.onAllNodesWithText(label).onLast().performClick()
            }
            ui.waitUntil(12000){ui.onAllNodesWithText("Valor do gasto").fetchSemanticsNodes().isNotEmpty()}
            for(n in listOf("8","6","5","0")) ui.onAllNodesWithText(n).onLast().performClick()
            press("Escolher · Data")
            press("Hoje")
            press("Escolher · Pagamento")
            press("Pix")
            ui.waitUntil(12000){ui.onAllNodesWithText("Salvar gasto").fetchSemanticsNodes().isNotEmpty()}
            snap(style+"-entry")
            if(style=="Jade"){
                press("Salvar gasto")
                press("Desfazer")
                ui.waitUntil(12000){ui.onAllNodesWithText("Salvar gasto").fetchSemanticsNodes().isNotEmpty()}
            }
            ui.onAllNodesWithContentDescription("Fechar").onLast().performClick()
            tag("tab-lists").performClick()
            snap(style+"-shop")
            tag("tab-transactions").performClick()
            snap(style+"-ledger")
            tag("tab-monthly-overview").performClick()
            snap(style+"-analysis")
            tag("tab-home").performClick()
            tag("look-"+style)
            if(style=="Jade")ui.onAllNodesWithText("Cartões").onFirst().performScrollTo().performClick()
            else tag("tab-cards").performClick()
            snap(style+"-cards")
            tag("tab-home").performClick()
        }
    }
}

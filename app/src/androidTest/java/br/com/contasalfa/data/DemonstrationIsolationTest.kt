package br.com.contasalfa.data

import android.content.Intent
import android.graphics.Rect
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.app.UiAutomation
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.ContasAlfaApplication
import br.com.contasalfa.DemoActivity
import br.com.contasalfa.MainActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DemonstrationIsolationTest {
    @get:Rule val activity = ActivityScenarioRule(MainActivity::class.java)

    @Test fun startsAndDiscardsDemoWithoutChangingTheRealLedgerOrSettings() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val app = instrumentation.targetContext.applicationContext as ContasAlfaApplication
        val automation = instrumentation.uiAutomation
        suspend fun realSnapshot() = Triple(
            app.database.financeDao().cashTransactions(Long.MIN_VALUE, Long.MAX_VALUE),
            app.scenarioStore.scenarios.first(),
            app.preferencesRepository.financialMonthStart.first(),
        )
        val before = runBlocking { realSnapshot() }
        activity.scenario.onActivity { main ->
            main.startActivity(Intent(main, DemoActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

        val banner = waitForNode("Modo demonstração") { automation.rootInActiveWindow }
        assertNotNull("A home da demonstração deve abrir depois de preparar os dados", banner)
        val lists = waitForNode("Compras") { automation.rootInActiveWindow }
        assertTrue("A demonstração deve manter a navegação utilizável", click(lists))
        val exit = waitForNode("Sair e apagar") { automation.rootInActiveWindow }
        assertNotNull("A faixa da demonstração deve manter o botão de saída", exit)
        tap(automation, requireNotNull(exit))

        val deadline = SystemClock.uptimeMillis() + 10_000
        while (SystemClock.uptimeMillis() < deadline && find(automation.rootInActiveWindow, "Sair e apagar") != null) {
            SystemClock.sleep(100)
        }
        assertEquals(null, find(automation.rootInActiveWindow, "Sair e apagar"))
        assertEquals(before, runBlocking { realSnapshot() })
    }

    private fun waitForNode(label: String, root: () -> AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        val deadline = SystemClock.uptimeMillis() + 20_000
        while (SystemClock.uptimeMillis() < deadline) {
            find(root(), label)?.let { return it }
            SystemClock.sleep(100)
        }
        return null
    }

    private fun find(node: AccessibilityNodeInfo?, label: String): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.text?.toString() == label || node.contentDescription?.toString() == label) return node
        return (0 until node.childCount).firstNotNullOfOrNull { find(node.getChild(it), label) }
    }

    private fun tap(automation: UiAutomation, node: AccessibilityNodeInfo) {
        val bounds = Rect().also(node::getBoundsInScreen)
        assertTrue("O botão de saída precisa estar visível", !bounds.isEmpty)
        val downTime = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action,
                bounds.exactCenterX(), bounds.exactCenterY(), 0)
            try {
                event.source = InputDevice.SOURCE_TOUCHSCREEN
                assertTrue(automation.injectInputEvent(event, true))
            } finally {
                event.recycle()
            }
        }
    }

    private fun click(node: AccessibilityNodeInfo?): Boolean {
        var target = node
        while (target != null) {
            if (target.isClickable) return target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            target = target.parent
        }
        return false
    }
}

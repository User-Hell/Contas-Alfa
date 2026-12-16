package br.com.contasalfa.feature

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.MainActivity
import br.com.contasalfa.app.ContasAlfaTheme
import br.com.contasalfa.finance.CategorySpending
import br.com.contasalfa.finance.InsightSpendingDay
import br.com.contasalfa.finance.MonthlyInsights
import br.com.contasalfa.finance.WeeklyFlow
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Rule
import org.junit.Test

class GraphVisualReview {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun weekly() {
        val start = LocalDate.of(2026, 12, 8)
        fun days(startDate: LocalDate, amounts: List<Int>) = amounts.mapIndexed { index, value ->
            InsightSpendingDay(startDate.plusDays(index.toLong()), listOf(CategorySpending("Compras", value * 100L, 1)))
        }
        val current = days(start, listOf(44, 24, 31, 213, 18, 81, 26))
        val previous = days(start.minusDays(7), listOf(51, 47, 96, 35, 42, 49, 36))
        val summary = MonthlyInsights(emptyList(), listOf(WeeklyFlow(1, 7, 0, current.sumOf { it.cents })),
            current.size, 0, null, current)
        render { WeeklySpendingPace(summary, start.plusDays(6), previous) }
        compose.onNodeWithText("11").performClick()
        capture("semanal")
    }

    @Test fun simulator() {
        render {
            ScenarioMonthBreakdown(YearMonth.of(2027, 2), 74000, 36000, -38000,
                listOf("Compra" to -42000L, "Compromissos" to -8000L, "Receita extra" to 12000L))
        }
        compose.onNodeWithText("Ver valores do mês").performClick()
        capture("simulador")
    }

    private fun render(content: @Composable () -> Unit) {
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                ContasAlfaTheme(dark = true) {
                    Surface(Modifier.fillMaxSize()) {
                        Column(Modifier.padding(20.dp)) { content() }
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val image = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        instrumentation.targetContext.openFileOutput("$name.jpg", 0).use {
            check(image.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, it))
        }
        image.recycle()
    }
}

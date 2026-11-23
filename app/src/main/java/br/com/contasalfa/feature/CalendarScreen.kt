package br.com.contasalfa.feature

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.com.contasalfa.app.AlfaTokens
import br.com.contasalfa.data.TransactionEntity
import br.com.contasalfa.finance.CalendarDay
import br.com.contasalfa.finance.formatMoney
import br.com.contasalfa.finance.ledgerCalendar
import java.time.LocalDate
import java.time.YearMonth

@Composable
internal fun CalendarScreen(
    month: YearMonth,
    transactions: List<TransactionEntity>,
    onMonthChange: (YearMonth) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
) {
    val today = LocalDate.now()
    var selectedDay by rememberSaveable(month.toString()) {
        mutableIntStateOf(if (YearMonth.from(today) == month) today.dayOfMonth else 1)
    }
    val weeks = remember(month, transactions) { ledgerCalendar(month, transactions) }
    val day = weeks.asSequence().flatten().filterNotNull().first { it.date.dayOfMonth == selectedDay }
    FinanceScreen(title = "Calendário financeiro") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            MonthPill(month, onMonthChange)
            TextButton(onClick = {
                if (month == YearMonth.from(today)) selectedDay = today.dayOfMonth
                else onMonthChange(YearMonth.from(today))
            }) { Text("Hoje") }
        }
        SectionCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom").forEach { label ->
                    Text(label, Modifier.weight(1f), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                weeks.forEach { week ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        week.forEach { cell ->
                            Box(Modifier.weight(1f)) {
                                if (cell != null) CalendarCell(cell, cell.date == day.date, cell.date == today) {
                                    selectedDay = cell.date.dayOfMonth
                                }
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                CalendarLegend("Entradas", AlfaTokens.Income)
                CalendarLegend("Saídas", MaterialTheme.colorScheme.primary)
            }
        }
        SectionCard {
            val label = day.date.format(transactionDateFormat)
            Text("Dia $label", Modifier.testTag("calendar-selected-date"),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            OverviewLine("Entradas", "", formatMoney(day.incomeCents))
            OverviewLine("Saídas", "", formatMoney(day.expenseCents))
            if (day.entries.isEmpty()) {
                Text("Nenhum lançamento neste dia.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                TransactionList(day.entries.take(3), showDate = false)
            }
            TextButton(onClick = { onOpenDay(day.date) }) { Text("Ver extrato do dia") }
        }
    }
}

@Composable
private fun CalendarCell(day: CalendarDay, isSelected: Boolean, today: Boolean, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .testTag("calendar-day-${day.date.dayOfMonth}")
            .semantics {
                selected = isSelected
                contentDescription = "${day.date.format(transactionDateFormat)}. ${day.entries.size} lançamentos."
            },
        shape = MaterialTheme.shapes.small,
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier.padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(day.date.dayOfMonth.toString(),
                fontWeight = if (today || isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (today) primary else MaterialTheme.colorScheme.onSurface)
            Row(Modifier.width(14.dp).heightIn(min = 7.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                if (day.incomeCents > 0) Box(Modifier.size(5.dp).background(AlfaTokens.Income, CircleShape))
                if (day.expenseCents > 0) Box(Modifier.size(5.dp).background(primary, CircleShape))
            }
        }
    }
}

@Composable
private fun CalendarLegend(label: String, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(7.dp).background(color, CircleShape))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

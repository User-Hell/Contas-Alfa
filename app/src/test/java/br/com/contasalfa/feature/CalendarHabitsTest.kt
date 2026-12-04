package br.com.contasalfa.feature

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalendarHabitsTest {
    @Test fun storeAndCategoryMustMatchTheSameProductInAnAcquisition() {
        val date = LocalDate.of(2027, 1, 26)
        val basket = AcquisitionEntry("checkout", date, "Compra", 1_400, false, true, emptyList(),
            mapOf("Casa" to 600, "Mercado" to 800), listOf(
                AcquisitionProductCost("Casa", "Local", 600),
                AcquisitionProductCost("Mercado", "Outra", 800),
            ))
        val older = basket.copy(id = "legacy", productCosts = emptyList())
        val entries = listOf(basket, basket, older)
        val selected = calendarHabits(entries, date, date.plusDays(1), date, null, "casa", "local")
        assertEquals(600L, selected.total.total)
        assertEquals(1, selected.total.count)
        val unmatched = calendarHabits(entries, date, date.plusDays(1), date, null, "Mercado", "local")
        assertEquals(0, unmatched.total.count)
    }

    @Test
    fun aggregatesDistinctActiveAcquisitionsByPurchaseDateAndAppliesSmallPurchaseLimit() {
        val first = LocalDate.of(2024, 2, 27)
        val today = first.plusDays(1)
        val purchase = AcquisitionEntry("id", first, "Compra", 1250, false, false, emptyList())
        val acquisitions = listOf(
            purchase, purchase,
            purchase.copy(id = "next", date = today, total = 1900),
            purchase.copy(id = "large", date = today, total = 10000),
            purchase.copy(id = "reversed", reversed = true),
            purchase.copy(id = "future", date = today.plusDays(1)),
        )
        val habits = calendarHabits(acquisitions, first, first.plusDays(3), today, smallLimit = 2000)
        assertEquals(3150L, habits.total.total)
        assertEquals(2, habits.total.count)
        assertEquals(1575L, habits.total.average)
        assertEquals(2, habits.streak)
        assertEquals(setOf(first, today), habits.days.keys)
    }

    @Test
    fun categoryFilterCountsEachAcquisitionOnceAndUsesOnlyItsAllocatedCost() {
        val date = LocalDate.of(2024, 2, 29)
        val mixed = AcquisitionEntry("mix", date, "Compra", 2_100, false, true, emptyList(),
            mapOf("Casa" to 600L, "Mercado" to 1_500L))
        val other = mixed.copy(id = "other", total = 700, categoryTotals = mapOf("Mercado" to 700L))
        val rows = listOf(mixed, mixed, other)
        val all = calendarHabits(rows, date, date.plusDays(1), date, null)
        val filtered = calendarHabits(rows, date, date.plusDays(1), date, null, "casa")
        assertEquals(2_800L, all.total.total)
        assertEquals(2_800L, all.total.categories.values.sum())
        assertEquals(600L, filtered.total.total)
        assertEquals(1, filtered.total.count)
    }

    @Test
    fun averageRemainsUndefinedWithoutPurchases() {
        val date = LocalDate.of(2024, 2, 29)
        val habits = calendarHabits(emptyList(), date, date.plusDays(1), date, smallLimit = null)
        assertEquals(0, habits.total.count)
        assertEquals(0, habits.streak)
        assertNull(habits.total.average)
    }
}

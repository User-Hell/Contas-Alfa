package br.com.contasalfa.finance

import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class ReserveReplenishmentTest {
    @Test fun trajectoryKeepsPartialFinalContributionAndBoundsLongHorizons() {
        val recovery = ReserveReplenishment(480_000)
        assertEquals(listOf(RecoveryPoint(0, 300_000), RecoveryPoint(1, 390_000),
            RecoveryPoint(2, 480_000)), recovery.trajectory(300_000, 90_000))
        assertEquals(listOf(RecoveryPoint(0, 300_000), RecoveryPoint(1, 400_000),
            RecoveryPoint(2, 480_000)), recovery.trajectory(300_000, 100_000))
        assertEquals(emptyList<RecoveryPoint>(), recovery.trajectory(300_000, 0))
        val long = ReserveReplenishment(Long.MAX_VALUE).trajectory(0, 1)
        assertEquals(7, long.size)
        assertEquals(RecoveryPoint(Long.MAX_VALUE, Long.MAX_VALUE), long.last())
        assertEquals(3L, reserveCoveredWholeMonths(360_000, 120_000))
        assertEquals(7L, reserveDesiredMonths(720_001, 120_000))
        assertEquals(null, reserveCoveredWholeMonths(100, null))
    }

    @Test fun forecastUsesCeilingAndDistinguishesNoContributionFromCompletion() {
        val replenishment = ReserveReplenishment(480_000)
        assertEquals(2L, replenishment.estimatedMonths(300_000, 90_000))
        assertEquals(3L, replenishment.estimatedMonths(299_999, 90_000))
        assertEquals(null, replenishment.estimatedMonths(300_000, 0))
        assertEquals(0L, replenishment.estimatedMonths(480_000, 0))
    }

    @Test fun successiveWithdrawalsKeepTheOriginalReferenceUntilFullReplenishment() {
        val active = reserveReferenceAfterWithdrawal(100_000, null)
        assertEquals(20_000L, active.deficitCents(80_000))
        assertEquals(active, reserveReferenceAfterWithdrawal(80_000, active))
        assertEquals(30_000L, active.deficitCents(70_000))
        assertEquals(0L, active.deficitCents(105_000))
        assertEquals(105_000L, reserveReferenceAfterWithdrawal(105_000, active).referenceCents)
    }

    @Test fun expirationRestoresRegularContributionWithoutClearingDeficit() {
        val month = YearMonth.of(2026, 11)
        val temporary = TemporaryReserveContribution(7_500, month, month.plusMonths(1))
        val replenishment = ReserveReplenishment(100_000)
        assertEquals(4_000L, reserveContributionFor(month.minusMonths(1), 4_000, temporary))
        assertEquals(7_500L, reserveContributionFor(month, 4_000, temporary))
        assertEquals(7_500L, reserveContributionFor(month.plusMonths(1), 4_000, temporary))
        assertEquals(4_000L, reserveContributionFor(month.plusMonths(2), 4_000, temporary))
        assertEquals(5_000L, replenishment.deficitCents(95_000))
    }
}

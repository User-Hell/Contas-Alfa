package br.com.contasalfa.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import br.com.contasalfa.finance.MonthlyPlan

@Entity(tableName = "monthly_closing_plans")
internal data class MonthlyClosingPlan(
    @PrimaryKey val month: String,
    val incomeCents: Long,
    val expenseCents: Long,
    val savingsCents: Long,
) {
    fun asPlan() = MonthlyPlan(incomeCents, expenseCents, savingsCents)
}

@Dao
internal interface MonthlyClosingPlanDao {
    @Query("SELECT * FROM monthly_closing_plans WHERE month = :month")
    suspend fun find(month: String): MonthlyClosingPlan?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun capture(plan: MonthlyClosingPlan): Long
}

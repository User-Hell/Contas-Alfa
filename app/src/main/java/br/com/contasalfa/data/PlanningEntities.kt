package br.com.contasalfa.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class LimitIcon(val label: String) {
    GENERAL("Geral"), GROCERIES("Mercado"), DELIVERY("Delivery"), TRANSPORT("Transporte"),
    LEISURE("Lazer"), HEALTH("Saúde"),
}

@Entity(tableName = "category_limits", primaryKeys = ["month", "name"])
data class CategoryLimit(val month: String, val name: String, val cents: Long, val icon: String) {
    @androidx.room.Ignore var baseCents: Long = cents
        internal set
    @androidx.room.Ignore var recurring: Boolean = false
        internal set
    @androidx.room.Ignore var carry: Boolean = false
        internal set
    val symbol: LimitIcon get() = LimitIcon.entries.firstOrNull { it.name == icon } ?: LimitIcon.GENERAL
}

@Entity(tableName = "category_limit_rules", primaryKeys = ["month", "name"])
internal data class CategoryLimitRule(
    val month: String,
    val name: String,
    val cents: Long?,
    val icon: String,
    val carry: Boolean,
)

@Entity(tableName = "fixed_items")
internal data class FixedItem(
    @PrimaryKey val id: String,
    val name: String,
    val cents: Long,
    val income: Boolean,
    val starts: String,
    val endsBefore: String? = null,
    val dueDay: Int? = null,
    val card: String? = null,
    val method: String? = null,
    val firstInstallment: Int? = null,
    val totalInstallments: Int? = null,
    val category: String? = null,
    val intervalMonths: Int? = null,
    val subscription: Boolean? = null,
    val intervalDays: Int? = null,
    val firstDueEpochDay: Long? = null,
    val variableAmount: Boolean? = null,
    val note: String? = null,
    val symbol: String? = null,
    val colorRgb: Int? = null,
)

@Entity(tableName = "monthly_payments", primaryKeys = ["month", "id"])
internal data class MonthlyPayment(
    val month: String,
    val id: String,
    val paid: Boolean,
    val paidEpochDay: Long? = null,
    val overrideCents: Long? = null,
    val originalCents: Long? = null,
)

@Entity(tableName = "obligation_payments", primaryKeys = ["month", "id", "paidEpochDay"],
    indices = [Index("paidEpochDay")])
internal data class ObligationPaymentRow(
    val month: String,
    val id: String,
    val paidEpochDay: Long,
    val cents: Long,
    val settled: Boolean,
    val plannedCents: Long,
    val note: String? = null,
)

@Entity(tableName = "recurring_statements")
internal data class RecurringStatement(@PrimaryKey val month: String, val cents: Long)

data class CategoryLimitChange(val previous: String?, val name: String, val cents: Long?, val icon: LimitIcon,
    val recurring: Boolean = false, val carry: Boolean = false)

internal fun isUncategorized(name: String) = name.isBlank() || name.equals("Sem categoria", ignoreCase = true)

internal fun defaultLimitIcon(name: String): LimitIcon = when {
    name.contains("mercado", true) || name.contains("alimentação", true) -> LimitIcon.GROCERIES
    name.contains("restaurante", true) || name.contains("delivery", true) -> LimitIcon.DELIVERY
    name.contains("transporte", true) -> LimitIcon.TRANSPORT
    name.contains("lazer", true) || name.contains("compras", true) -> LimitIcon.LEISURE
    name.contains("saúde", true) -> LimitIcon.HEALTH
    else -> LimitIcon.GENERAL
}

@Entity(tableName = "fixed_amount_revisions", primaryKeys = ["id", "month"])
internal data class FixedAmountRevision(val id: String, val month: String, val cents: Long,
    val effectiveEpochDay: Long? = null,
)

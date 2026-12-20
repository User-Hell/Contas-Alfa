package br.com.contasalfa.backup

import br.com.contasalfa.data.checkoutCardAdvances
import br.com.contasalfa.mascot.phraseKey
import br.com.contasalfa.mascot.mediaKey
import br.com.contasalfa.mascot.decodeKyuMedia
import br.com.contasalfa.mascot.MascotExpression
import br.com.contasalfa.mascot.KyuPhrases
import br.com.contasalfa.data.modulesKey
import br.com.contasalfa.data.displayKey
import br.com.contasalfa.data.decodeHomeDisplay
import br.com.contasalfa.data.decodeHomeModules
import android.content.ContentValues
import br.com.contasalfa.data.decodeScenarioBackup
import br.com.contasalfa.finance.FinancialScenario
import android.database.Cursor
import androidx.sqlite.db.SupportSQLiteDatabase
import br.com.contasalfa.data.DATABASE_SCHEMA
import br.com.contasalfa.data.parsePurchaseTerms
import br.com.contasalfa.data.parseSimulationObligationIds
import br.com.contasalfa.finance.PurchasePayment
import br.com.contasalfa.finance.quotePurchase
import java.security.MessageDigest
import java.time.LocalDate
import java.time.YearMonth
import org.json.JSONArray
import org.json.JSONObject

private data class BackupTable(val name: String, val since: Int, val key: List<String>)

private val tables = listOf(
    BackupTable("transactions", 1, listOf("id")),
    BackupTable("monthly_budgets", 1, listOf("month")),
    BackupTable("credit_statements", 2, listOf("month")),
    BackupTable("shopping_items", 3, listOf("id")),
    BackupTable("monthly_savings", 4, listOf("month")),
    BackupTable("category_limits", 5, listOf("month", "name")),
    BackupTable("fixed_items", 5, listOf("id")),
    BackupTable("monthly_payments", 5, listOf("month", "id")),
    BackupTable("recurring_statements", 5, listOf("month")),
    BackupTable("bank_cards", 8, listOf("id")),
    BackupTable("card_purchases", 8, listOf("id")),
    BackupTable("card_invoices", 8, listOf("cardId", "month")),
    BackupTable("obligation_payments", 9, listOf("month", "id", "paidEpochDay")),
    BackupTable("purchase_simulations", 10, listOf("id")),
    BackupTable("monthly_closing_plans", 11, listOf("month")),
    BackupTable("fixed_amount_revisions", 12, listOf("id", "month")),
    BackupTable("category_limit_rules", 13, listOf("month", "name")),
    BackupTable("reserve_accounts", 15, listOf("id")),
    BackupTable("reserve_movements", 15, listOf("operationId", "accountId")),
    BackupTable("reserve_cost_history", 28, listOf("id")),
    BackupTable("checkout_records", 16, listOf("id")),
    BackupTable("shopping_collections", 19, listOf("id")),
    BackupTable("goal_photos", 22, listOf("goalId")),
    BackupTable("shopping_product_photos", 21, listOf("productId")),
    BackupTable("shopping_product_goals", 20, listOf("productId")),
    BackupTable("shopping_collection_products", 19, listOf("collectionId", "productId")),
    BackupTable("checkout_products", 16, listOf("productId")),
    BackupTable("checkout_drafts", 18, listOf("draftKey")),
)

internal const val MANIFEST_ENTRY = "arcanum.json"
internal const val BACKUP_FORMAT = 2

internal data class BackupSummary(
    val transactions: Int,
    val fixed: Int,
    val cards: Int,
    val shopping: Int,
    val images: Int,
    val schema: Int,
)

internal data class ValidatedBackup(
    val rows: Map<String, List<ContentValues>>,
    val preferences: Map<String, Any>,
    val media: Map<String, ByteArray>,
    val summary: BackupSummary,
    val toolPreferences: Map<String, Any>? = null,
    val scenarios: List<FinancialScenario>? = null,
)

internal fun SupportSQLiteDatabase.backupManifest(
    preferences: Map<String, Any>,
    media: Map<String, ByteArray> = emptyMap(),
    toolPreferences: Map<String, Any>? = null,
): JSONObject {
    val data = JSONObject()
    tables.forEach { table ->
        val rows = JSONArray()
        query("SELECT * FROM ${table.name}").use { cursor ->
            while (cursor.moveToNext()) rows.put(JSONObject().apply {
                cursor.columnNames.forEachIndexed { index, name ->
                    put(name, when (cursor.getType(index)) {
                        Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
                        Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(index)
                        Cursor.FIELD_TYPE_STRING -> cursor.getString(index)
                        else -> error("Tipo de coluna não suportado")
                    })
                }
            })
        }
        data.put(table.name, rows)
    }
    return JSONObject().put("format", BACKUP_FORMAT).put("schema", DATABASE_SCHEMA)
        .put("tables", data).put("preferences", JSONObject(preferences))
        .put("media", JSONObject(media.mapValues { (_, bytes) -> mediaDigest(bytes) }))
        .apply { toolPreferences?.let { put("toolPreferences", JSONObject(it)) } }
}

private data class Column(val name: String, val integer: Boolean, val required: Boolean)

internal fun validateManifest(
    db: SupportSQLiteDatabase,
    manifest: JSONObject,
    media: Map<String, ByteArray>,
): ValidatedBackup {
    val format = manifest.get("format") as? Int ?: error("Formato inválido")
    require(format in 1..BACKUP_FORMAT)
    if (format >= 2) {
        val inventory = manifest.getJSONObject("media")
        require(inventory.keys().asSequence().toSet() == media.keys) { "Mídia ausente ou não declarada." }
        media.forEach { (name, bytes) ->
            require(inventory.getString(name) == mediaDigest(bytes)) { "Mídia alterada: $name" }
        }
    }
    val schema = manifest.get("schema") as? Int ?: error("Esquema inválido")
    require(schema in 1..DATABASE_SCHEMA)
    val data = manifest.getJSONObject("tables")
    require(data.keys().asSequence().all { name -> tables.any { it.name == name } })
    val rows = tables.associate { table ->
        val columns = db.query("PRAGMA table_info(${table.name})").use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(Column(cursor.getString(1), cursor.getString(2) == "INTEGER", cursor.getInt(3) == 1))
                }
            }
        }
        val array = if (data.has(table.name)) data.getJSONArray(table.name) else {
            require(schema < table.since) { "Tabela ausente: ${table.name}" }
            JSONArray()
        }
        val keys = HashSet<List<String>>()
        table.name to List(array.length()) { index ->
            val row = array.getJSONObject(index)
            require(row.keys().asSequence().all { key -> columns.any { it.name == key } })
            val values = ContentValues()
            columns.forEach { column ->
                val value = if (table.name == "card_invoices" && column.name == "locked") {
                    if (schema < 30) 0 else row.get(column.name).also {
                        require((it is Int || it is Long) && (it as Number).toLong() in 0L..1L)
                    }
                } else row.opt(column.name)
                when {
                    value == null || value == JSONObject.NULL -> {
                        require(!column.required)
                        values.putNull(column.name)
                    }
                    column.integer -> {
                        require(value is Int || value is Long)
                        values.put(column.name, (value as Number).toLong())
                    }
                    else -> {
                        require(value is String && value.length <= 262_144)
                        values.put(column.name, value)
                    }
                }
            }
            if (schema < 7 && table.name == "shopping_items" && values.getAsString("status") == "WANTED") {
                values.put("status", "OPEN")
            }
            require(keys.add(table.key.map { checkNotNull(values.getAsString(it)) }))
            validateRow(table.name, values)
            values
        }
    }
    val preferences = manifest.optJSONObject("preferences") ?: JSONObject()
    val restored = preferences.keys().asSequence().associateWith { key ->
        val value = preferences.get(key)
        require(when (key) {
            "light_theme", "mascot_enabled", "private_home", "home_agenda_list", "system_theme", "drawer_organization", "drawer_insights", "kyu_reduce_motion" -> value is Boolean
            "semantic_light", "semantic_dark" -> value is String && br.com.contasalfa.app.decodeRoles(value) != null
            "accent_seed", "accent_light", "accent_dark" -> value is Int
            in MascotExpression.entries.map { it.mediaKey } -> value is String && decodeKyuMedia(value) != null
            in MascotExpression.entries.map { it.phraseKey } -> value is String && KyuPhrases.decode(value) != null
            in br.com.contasalfa.data.HomeLayout.entries.map { it.displayKey } -> value is String && decodeHomeDisplay(value) != null
            in br.com.contasalfa.data.HomeLayout.entries.map { it.modulesKey } -> value is String && decodeHomeModules(value) != null
            "navigation_options" -> value is String && br.com.contasalfa.app.NavigationOptions.decode(value) != null
            "home_layout" -> value is String && br.com.contasalfa.data.HomeLayout.entries.any { it.name == value }
            "financial_month_start" -> value is Int && value in 1..31
            br.com.contasalfa.data.CALENDAR_PREFERENCES_KEY -> value is String && br.com.contasalfa.data.decodeCalendarPreferences(value) != null
            "calendar_habit_category" -> value is String && value.isNotBlank() && value.length <= 240
            "calendar_projection_filter" -> value is String &&
                br.com.contasalfa.finance.CalendarProjectionFilter.entries.any { it.name == value }
            br.com.contasalfa.data.REGISTRATION_RULES_KEY -> value is String &&
                br.com.contasalfa.data.decodeRegistrationRules(value) != null
            "limit_presentation" -> value is String && br.com.contasalfa.data.decodeLimitPresentation(value) != null
            br.com.contasalfa.data.INSIGHT_HISTORY_KEY -> value is String && br.com.contasalfa.data.decodeInsightHistory(value) != null
            br.com.contasalfa.finance.INSIGHT_SENSITIVITY_KEY -> value is String &&
                br.com.contasalfa.finance.InsightSensitivity.decode(value) != null
            else -> false
        })
        value
    }
    val fixed = rows.getValue("fixed_items")
    val fixedById = fixed.associateBy { it.getAsString("id") }
    for (table in listOf("monthly_payments", "obligation_payments")) {
        rows.getValue(table).forEach { payment ->
            val id = payment.getAsString("id")
            if (br.com.contasalfa.data.isDatedFixedOccurrenceId(id)) {
                val occurrence = requireNotNull(br.com.contasalfa.data.decodeDatedFixedOccurrence(id))
                val series = requireNotNull(fixedById[occurrence.seriesId])
                val first = requireNotNull(series.getAsLong("firstDueEpochDay"))
                val interval = requireNotNull(series.getAsLong("intervalDays"))
                val elapsed = occurrence.due.toEpochDay() - first
                require(occurrence.key.period == payment.getAsString("month") && elapsed >= 0 && elapsed % interval == 0L)
            }
        }
    }
    rows.getValue("fixed_amount_revisions").forEach { revision ->
        val item = requireNotNull(fixedById[revision.getAsString("id")])
        require(item.getAsInteger("firstInstallment") == null)
        val effective = revision.getAsLong("effectiveEpochDay")
        if (item.getAsInteger("intervalDays") == null) {
            require(effective == null && revision.getAsString("month") >= item.getAsString("starts"))
        } else {
            require(effective != null && effective >= item.getAsLong("firstDueEpochDay") &&
                YearMonth.from(LocalDate.ofEpochDay(effective)).toString() == revision.getAsString("month"))
        }
        require(revision.getAsLong("cents") > 0)
    }
    val reserveAccounts = rows.getValue("reserve_accounts").mapTo(hashSetOf()) { it.getAsString("id") }
    val collectionIds = rows.getValue("shopping_collections").map { row ->
        require(row.getAsString("name").orEmpty().let { it.isNotBlank() && it.length <= 80 })
        requireNotNull(row.getAsString("id")).also { require(it.isNotBlank()) }
    }.toSet()
    val productIds = rows.getValue("shopping_items").map { it.getAsLong("id") }.toSet()
    require(rows.getValue("shopping_collection_products").all {
        it.getAsString("collectionId") in collectionIds && it.getAsLong("productId") in productIds
    })
    require(rows.getValue("shopping_product_goals").all {
        it.getAsLong("productId") in productIds && it.getAsString("goalId") in reserveAccounts &&
            it.getAsString("goalId") != br.com.contasalfa.data.EMERGENCY_RESERVE_ID
    })
    val photos = rows.getValue("shopping_product_photos")
    require(photos.size <= br.com.contasalfa.data.PHOTO_COUNT_LIMIT)
    photos.forEach {
        require(it.getAsLong("productId") in productIds)
        br.com.contasalfa.data.validateProductPhoto(requireNotNull(it.getAsString("jpeg")))
    }
    val goalPhotos = rows.getValue("goal_photos")
    require(goalPhotos.size <= br.com.contasalfa.data.PHOTO_COUNT_LIMIT)
    goalPhotos.forEach {
        val goalId = it.getAsString("goalId")
        require(goalId in reserveAccounts && goalId != br.com.contasalfa.data.EMERGENCY_RESERVE_ID)
        br.com.contasalfa.data.validateProductPhoto(requireNotNull(it.getAsString("jpeg")))
    }
    validateCheckoutLinks(rows)
    val checkoutIds = rows.getValue("checkout_records").mapTo(hashSetOf()) { it.getAsString("id") }
    val reserveMovements = rows.getValue("reserve_movements")
    require(reserveMovements.all { it.getAsString("accountId") in reserveAccounts })
    reserveMovements.groupBy { it.getAsString("operationId") }.values.forEach { movements ->
        require(movements.map { it.getAsLong("epochDay") }.distinct().size == 1)
        val operation = movements.first().getAsString("operationId")
        val checkoutWithdrawal = operation.startsWith("checkout:") && operation.removePrefix("checkout:") in checkoutIds
        require(movements.size == 1 || movements.all { it.getAsLong("cents") > 0L } ||
            checkoutWithdrawal && movements.all { it.getAsLong("cents") < 0L })
    }
    val summary = BackupSummary(rows.getValue("transactions").size, fixed.size,
        rows.getValue("bank_cards").size + fixed.mapNotNull { it.getAsString("card")?.trim()?.takeIf(String::isNotBlank)?.lowercase() }.distinct().size,
        rows.getValue("shopping_items").size, media.size, schema)
    val tools = if (manifest.has("toolPreferences")) {
        val saved = manifest.getJSONObject("toolPreferences")
        saved.keys().asSequence().associateWith { key ->
            saved.get(key).also { require(isBackupToolSetting(key, it)) }
        }
    } else null
    val scenarios = if (manifest.has("scenarios")) decodeScenarioBackup(manifest.getJSONObject("scenarios")) else null
    return ValidatedBackup(rows, restored, media, summary, tools, scenarios)
}

private fun validateRow(table: String, row: ContentValues) {
    listOf("month", "starts", "endsBefore", "firstInvoice", "stopMonth").forEach { field -> row.getAsString(field)?.let { YearMonth.parse(it) } }
    listOf("paidEpochDay", "dateEpochDay", "purchaseDay").forEach { field -> row.getAsLong(field)?.let { LocalDate.ofEpochDay(it) } }
    listOf("paid", "income", "settled", "carry").forEach { field -> row.getAsLong(field)?.let { require(it in 0..1) } }
    listOf("amountCents", "price", "expectedCents", "limitCents", "targetCents", "savedCents", "plannedCents", "overrideCents", "originalCents").forEach {
        field -> row.getAsLong(field)?.let { require(it in 0..99_999_999_999L) }
    }
    if (table != "reserve_movements") row.getAsLong("cents")?.let { require(it in 0L..99_999_999_999L) }
    when (table) {
        "fixed_items" -> {
            require(!br.com.contasalfa.data.isDatedFixedOccurrenceId(row.getAsString("id")))
            val interval = row.getAsInteger("intervalDays")
            val anchor = row.getAsLong("firstDueEpochDay")
            require((interval == null) == (anchor == null))
            if (anchor != null) {
                val first = LocalDate.ofEpochDay(anchor)
                require(first.year in 1..9989 && YearMonth.from(first).toString() == row.getAsString("starts"))
                require(interval in setOf(7, 14) && row.getAsInteger("firstInstallment") == null &&
                    row.getAsInteger("dueDay") == null && (row.getAsInteger("intervalMonths") ?: 1) == 1)
            }
            row.getAsInteger("variableAmount")?.let { require(it in 0..1) }
            row.getAsString("symbol")?.let { value -> require(br.com.contasalfa.data.LimitIcon.entries.any { it.name == value }) }
            row.getAsInteger("colorRgb")?.let { require(it in 0..0xffffff) }
            row.getAsString("note")?.let { require(it.length <= 500) }
            row.getAsLong("intervalMonths")?.let {
                require(it in br.com.contasalfa.finance.fixedMonthlyIntervals.map(Int::toLong))
                require(row.getAsInteger("firstInstallment") == null || it == 1L)
            }
            row.getAsLong("subscription")?.let {
                require(it in 0L..1L)
                if (it == 1L) require(row.getAsLong("income") == 0L && row.getAsInteger("firstInstallment") == null)
            }
        }
        "reserve_cost_history" -> {
            require(row.getAsString("id").isNotBlank())
            require(row.getAsLong("costCents") in 0..br.com.contasalfa.finance.MAX_AMOUNT_CENTS)
            require(row.getAsLong("coverageBalanceCents") in 0..br.com.contasalfa.finance.MAX_AMOUNT_CENTS)
        }
        "reserve_accounts" -> {
            row.getAsString("essentialCosts")?.let { raw ->
                val total = br.com.contasalfa.finance.essentialMonthlyTotal(br.com.contasalfa.data.decodeEssentialCosts(raw))
                require(row.getAsString("id") == br.com.contasalfa.data.EMERGENCY_RESERVE_ID &&
                    row.getAsLong("essentialMonthlyCents") == total.takeIf { it > 0 })
            }
            row.getAsString("desiredMonth")?.let {
                require(row.getAsString("id") != br.com.contasalfa.data.EMERGENCY_RESERVE_ID && br.com.contasalfa.finance.isDesiredMonth(it))
            }
            require(row.getAsString("id").isNotBlank() && row.getAsString("name").isNotBlank())
            require(row.getAsLong("targetCents") in 1L..99_999_999_999L)
            require(row.getAsLong("monthlyCents") in 0L..99_999_999_999L)
            require(row.getAsString("priority") in setOf("LOW", "MEDIUM", "HIGH"))
            require(row.getAsString("status") in setOf("ACTIVE", "PAUSED", "COMPLETED", "ARCHIVED"))
            row.getAsLong("essentialMonthlyCents")?.let {
                require(row.getAsString("id") == "emergency-reserve" && it in 1L..99_999_999_999L)
            }
            row.getAsLong("temporaryMonthlyCents")?.let {
                require(row.getAsString("id") == "emergency-reserve" &&
                    row.getAsLong("referenceCents") != null && it in 0L..99_999_999_999L)
            }
            row.getAsLong("referenceCents")?.let { require(it in 0L..99_999_999_999L) }
        }
        "reserve_movements" -> {
            require(row.getAsString("operationId").isNotBlank())
            LocalDate.ofEpochDay(row.getAsLong("epochDay"))
            require(row.getAsLong("cents") in -99_999_999_999L..99_999_999_999L && row.getAsLong("cents") != 0L)
        }
        "monthly_closing_plans" -> {
            require(row.getAsLong("incomeCents") >= 0L)
            require(row.getAsLong("expenseCents") >= 0L)
            require(row.getAsLong("savingsCents") >= 0L)
        }
        "obligation_payments" -> {
            require(row.getAsLong("cents") > 0L || row.getAsLong("settled") == 1L)
            row.getAsString("note")?.let { require(it.length <= 500) }
        }
        "purchase_simulations" -> {
            require(row.getAsLong("id") > 0 && row.getAsLong("itemId") > 0)
            val firstMonth = YearMonth.parse(row.getAsString("firstMonth"))
            val initialMonth = row.getAsString("initialMonth")?.let(YearMonth::parse)
            val initialCents = row.getAsLong("initialCents")
            require((initialMonth == null) == (initialCents == null))
            require(firstMonth.year in 1..9994 && (initialMonth == null || initialMonth.year in 1..9994))
            val initial = initialMonth?.let { PurchasePayment(it, checkNotNull(initialCents)) }
            quotePurchase(row.getAsLong("cashPriceCents"), firstMonth, parsePurchaseTerms(row.getAsString("terms")), initial)
            val convertedOn = row.getAsLong("convertedEpochDay")?.let(LocalDate::ofEpochDay)
            val obligationIds = parseSimulationObligationIds(row.getAsString("obligationIds"))
            require(obligationIds.size <= 61)
            require(convertedOn != null || obligationIds.isEmpty() && row.getAsLong("convertedExpenseId") == null)
        }
        "bank_cards" -> {
            require(row.getAsInteger("closeDay") in 1..31 && row.getAsInteger("dueDay") in 1..31)
            row.getAsLong("idealUsagePercent")?.let { require(it in 1L..100L) }
        }
        "card_purchases" -> {
            val count = row.getAsInteger("count")
            val total = row.getAsLong("totalCents")
            require(count in 1..br.com.contasalfa.data.MAX_CARD_REGISTRATION_INSTALLMENTS && total >= count.toLong())
            row.getAsString("advancedParts")?.let { encoded ->
                require(row.getAsString("stopMonth") == null && row.getAsString("stoppedAs") == null)
                br.com.contasalfa.finance.decodeCardAdvances(encoded, YearMonth.parse(row.getAsString("firstInvoice")), count, total)
            }
        }
        "transactions" -> {
            require(row.getAsLong("id") > 0)
            require(row.getAsString("type") in setOf("INCOME", "EXPENSE"))
        }
        "shopping_items" -> {
            require(row.getAsLong("id") > 0)
            require(row.getAsString("kind") in setOf("SHOPPING", "WISH"))
            require(row.getAsString("priority") in setOf("LOW", "MEDIUM", "HIGH"))
            require(row.getAsString("status") in setOf("OPEN", "CART", "BOUGHT"))
        }
    }
}

internal fun clearBackupTables(db: SupportSQLiteDatabase, keepCatalog: Boolean = false) {
    val catalog = setOf("shopping_items", "shopping_collections", "shopping_collection_products", "shopping_product_photos")
    if (keepCatalog) db.execSQL("UPDATE shopping_items SET expenseId = NULL WHERE expenseId IS NOT NULL")
    tables.asReversed().filterNot { keepCatalog && it.name in catalog }.forEach {
        db.execSQL("DELETE FROM ${it.name}")
    }
}

internal fun restoreTables(db: SupportSQLiteDatabase, backup: ValidatedBackup, replace: Boolean) {
    if (replace) clearBackupTables(db)
    if (!replace) {
        backup.rows.getValue("reserve_movements").groupBy { it.getAsString("operationId") }.forEach { (id, incoming) ->
            val expected = incoming.associate { it.getAsString("accountId") to (it.getAsLong("epochDay") to it.getAsLong("cents")) }
            db.query("SELECT accountId, epochDay, cents FROM reserve_movements WHERE operationId = ?", arrayOf(id)).use { cursor ->
                val existing = buildMap {
                    while (cursor.moveToNext()) put(cursor.getString(0), cursor.getLong(1) to cursor.getLong(2))
                }
                require(existing.isEmpty() || existing == expected) { "Conflito em uma movimentação de reserva." }
            }
        }
    }
    val transactionIds = HashMap<Long, Long>()
    val shoppingIds = HashMap<Long, Long>()
    val incomingFixedIds = backup.rows.getValue("fixed_items").map { it.getAsString("id") }.toSet()
    tables.forEach { table ->
        if (table.name in setOf("transactions", "shopping_items", "purchase_simulations")) {
            val used = HashSet<Long>()
            backup.rows.getValue(table.name).forEach row@{ input ->
                val row = ContentValues(input)
                if (table.name == "shopping_items") {
                    row.getAsLong("expenseId")?.let { old ->
                        transactionIds[old]?.let { row.put("expenseId", it) } ?: row.putNull("expenseId")
                    }
                }
                if (table.name == "purchase_simulations") {
                    val itemId = shoppingIds[row.getAsLong("itemId")] ?: return@row
                    row.put("itemId", itemId)
                    row.getAsLong("convertedExpenseId")?.let { old ->
                        transactionIds[old]?.let { row.put("convertedExpenseId", it) } ?: row.putNull("convertedExpenseId")
                    }
                    row.getAsString("obligationIds")?.let { ids ->
                        val survivingIds = parseSimulationObligationIds(ids).filter { it in incomingFixedIds }
                        row.put("obligationIds", JSONArray(survivingIds).toString())
                    }
                }
                val oldId = row.getAsLong("id")
                val found = if (replace) null else findMatchingRow(db, table.name, row, used)
                val id = found ?: run {
                    if (!replace && db.query("SELECT 1 FROM ${table.name} WHERE id = ?", arrayOf<Any>(oldId))
                            .use { it.moveToFirst() }) row.remove("id")
                    db.insert(table.name, android.database.sqlite.SQLiteDatabase.CONFLICT_ABORT, row)
                }
                used.add(id)
                if (table.name == "transactions") transactionIds[oldId] = id
                if (table.name == "shopping_items") shoppingIds[oldId] = id
            }
        } else if (table.name in setOf("shopping_collection_products", "shopping_product_goals", "shopping_product_photos")) {
            backup.rows.getValue(table.name).forEach { input ->
                val row = ContentValues(input)
                row.put("productId", shoppingIds.getValue(row.getAsLong("productId")))
                db.insert(table.name, android.database.sqlite.SQLiteDatabase.CONFLICT_IGNORE, row)
            }
        } else if (table.name == "checkout_drafts") {
            backup.rows.getValue(table.name).forEach draft@{ input ->
                val row = ContentValues(input)
                val operation = requireNotNull(row.getAsString("operationId"))
                require(operation.isNotBlank())
                if (db.query("SELECT 1 FROM checkout_records WHERE id = ?", arrayOf(operation)).use { it.moveToFirst() }) {
                    return@draft
                }
                val key = requireNotNull(row.getAsString("draftKey"))
                if (key != "-1" && key != br.com.contasalfa.data.SCOPED_CART_DRAFT_ID.toString()) {
                    val product = shoppingIds[key.toLong()] ?: return@draft
                    row.put("draftKey", product.toString())
                }
                val content = JSONObject(row.getAsString("content"))
                for (field in listOf("selected", "prices")) {
                    val old = content.getJSONObject(field)
                    val updated = JSONObject()
                    old.keys().forEach { id -> shoppingIds[id.toLong()]?.let { updated.put(it.toString(), old.get(id)) } }
                    content.put(field, updated)
                }
                row.put("content", content.toString())
                db.insert(table.name, android.database.sqlite.SQLiteDatabase.CONFLICT_IGNORE, row)
            }
        } else if (table.name == "checkout_records" || table.name == "checkout_products") {
            backup.rows.getValue(table.name).forEach { input ->
                val row = ContentValues(input)
                if (table.name == "checkout_records" && !JSONObject(row.getAsString("snapshot")).has("reversedOn")) {
                    row.getAsLong("cashExpenseId")?.let { row.put("cashExpenseId", transactionIds.getValue(it)) }
                    val request = JSONObject(row.getAsString("request"))
                    val products = request.getJSONArray("products")
                    request.put("products", JSONArray((0 until products.length()).map { index ->
                        val product = products.getJSONArray(index)
                        JSONArray(listOf(shoppingIds.getValue(product.getLong(0)), product.getLong(1)))
                    }.sortedBy { it.getLong(0) }))
                    row.put("request", request.toString())
                    val snapshot = JSONObject(row.getAsString("snapshot"))
                    val items = snapshot.getJSONArray("products")
                    snapshot.put("products", JSONArray((0 until items.length()).map { index ->
                        items.getJSONObject(index).apply { put("id", shoppingIds.getValue(getLong("id"))) }
                    }.sortedBy { it.getLong("id") }))
                    row.put("snapshot", snapshot.toString())
                } else if (table.name == "checkout_products") {
                    row.put("productId", shoppingIds.getValue(row.getAsLong("productId")))
                }
                val key = table.key.single()
                val id = checkNotNull(row.getAsString(key))
                db.query("SELECT * FROM ${table.name} WHERE $key = ?", arrayOf(id)).use { cursor ->
                    if (cursor.moveToFirst()) {
                        require(row.keySet().all { column ->
                            cursor.getString(cursor.getColumnIndexOrThrow(column)) == row.getAsString(column)
                        }) { "Conflito nos vínculos de uma aquisição." }
                    } else {
                        db.insert(table.name, android.database.sqlite.SQLiteDatabase.CONFLICT_ABORT, row)
                    }
                }
            }
        } else {
            val strategy = if (replace) android.database.sqlite.SQLiteDatabase.CONFLICT_ABORT
                else android.database.sqlite.SQLiteDatabase.CONFLICT_IGNORE
            backup.rows.getValue(table.name).forEach { db.insert(table.name, strategy, it) }
        }
    }
    db.query("SELECT COUNT(*) FROM goal_photos").use {
        check(it.moveToFirst())
        require(it.getInt(0) <= br.com.contasalfa.data.PHOTO_COUNT_LIMIT) { "A mesclagem excede o limite de fotos de Metas." }
    }
    db.query("SELECT COUNT(*) FROM shopping_product_photos").use {
        check(it.moveToFirst())
        require(it.getInt(0) <= br.com.contasalfa.data.PHOTO_COUNT_LIMIT) { "A mesclagem excede o limite de fotos." }
    }
    db.query("""
        SELECT a.id FROM reserve_accounts a
        LEFT JOIN reserve_movements m ON m.accountId = a.id
        GROUP BY a.id HAVING COALESCE(SUM(m.cents), 0) NOT BETWEEN 0 AND 99999999999
            OR (a.status = 'ARCHIVED' AND COALESCE(SUM(m.cents), 0) <> 0)
    """.trimIndent()).use { require(!it.moveToFirst()) { "Saldo de reserva incompatível com a restauração." } }

}

private fun findMatchingRow(db: SupportSQLiteDatabase, table: String, row: ContentValues, used: Set<Long>): Long? {
    val id = row.getAsLong("id")
    val entries = row.keySet().filterNot { it == "id" }
    val where = entries.joinToString(" AND ") { "$it IS ?" }
    db.query("SELECT id FROM $table WHERE $where ORDER BY id = ? DESC, id",
        (entries.map { row.get(it) } + id).toTypedArray()).use { cursor ->
        while (cursor.moveToNext()) {
            val candidate = cursor.getLong(0)
            if (candidate !in used) return candidate
        }
    }
    return null
}


private fun mediaDigest(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

private fun validateCheckoutLinks(rows: Map<String, List<ContentValues>>) {
    val transactions = rows.getValue("transactions").associateBy { it.getAsLong("id") }
    val products = rows.getValue("shopping_items").associateBy { it.getAsLong("id") }
    val purchases = rows.getValue("card_purchases").associateBy { it.getAsString("id") }
    val records = rows.getValue("checkout_records").associateBy { it.getAsString("id") }
    val links = rows.getValue("checkout_products")
    require(links.all { it.getAsString("checkoutId") in records && it.getAsLong("productId") in products })
    val usedExpenses = hashSetOf<Long>()
    val usedPurchases = hashSetOf<String>()
    records.forEach { (id, record) ->
        require(!id.isNullOrBlank())
        val snapshot = JSONObject(record.getAsString("snapshot"))
        val request = JSONObject(record.getAsString("request"))
        val items = snapshot.getJSONArray("products")
        val itemIds = (0 until items.length()).map { items.getJSONObject(it).getLong("id") }
        val requested = request.getJSONArray("products")
        val requestedIds = (0 until requested.length()).map { requested.getJSONArray(it).getLong(0) }
        val linkedIds = links.filter { it.getAsString("checkoutId") == id }.map { it.getAsLong("productId") }
        require(itemIds.isNotEmpty() && itemIds.sorted() == requestedIds.sorted())
        if (snapshot.has("reversedOn")) {
            LocalDate.parse(snapshot.getString("reversedOn"))
            require(linkedIds.isEmpty() && record.getAsLong("cashExpenseId") == null)
            return@forEach
        }
        require(itemIds.sorted() == linkedIds.sorted())
        val expenseId = record.getAsLong("cashExpenseId")
        val finances = request.getBoolean("recordFinances")
        val cash = request.getLong("cashCents")
        require((expenseId != null) == (finances && cash > 0))
        expenseId?.let {
            val expense = requireNotNull(transactions[it])
            require(usedExpenses.add(it) && expense.getAsString("type") == "EXPENSE" &&
                expense.getAsLong("amountCents") == cash)
        }
        require(itemIds.all { products.getValue(it).getAsLong("expenseId") == expenseId })
        val cards = snapshot.getJSONArray("cards")
        repeat(cards.length()) { index ->
            val component = cards.getJSONObject(index)
            require(component.has("purchaseId") == finances)
            if (finances) {
                val purchaseId = component.getString("purchaseId")
                val purchase = requireNotNull(purchases[purchaseId])
                require(usedPurchases.add(purchaseId) && purchase.getAsString("cardId") == component.getString("cardId") &&
                    purchase.getAsLong("totalCents") == component.getLong("totalCents") &&
                    purchase.getAsString("advancedParts") ==
                    component.takeIf { it.has("advancedParts") }?.getString("advancedParts"))
                component.checkoutCardAdvances()
            } else {
                require(!component.has("advancedParts"))
            }
        }
        if ((0 until cards.length()).any { cards.getJSONObject(it).has("advancedParts") }) {
            val indexes = (0 until items.length()).map { items.getJSONObject(it).getInt("advanceAllocationIndex") }
            require(indexes.sorted() == (0 until items.length()).toList())
        }
    }
}

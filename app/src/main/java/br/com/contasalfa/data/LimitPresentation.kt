package br.com.contasalfa.data

import org.json.JSONObject

internal data class LimitPresentation(
    val color: Int?,
    val warningPercent: Int?,
    val categoryName: String? = null,
    val categoryIcon: LimitIcon? = null,
) {
    init {
        require(color == null || color in 0..0xffffff)
        require(warningPercent == null || warningPercent in 1..100)
        require(color != null || warningPercent != null)
        require((categoryName == null) == (categoryIcon == null))
        require(categoryName == null || (color != null && categoryName.length <= 80 && !isUncategorized(categoryName)))
    }

    fun warns(used: Long, limit: Long): Boolean =
        warningPercent?.let { limit > 0L && used.toBigInteger() * 100.toBigInteger() >=
            limit.toBigInteger() * it.toBigInteger() } == true
}

internal fun encodeLimitPresentation(values: Map<String, LimitPresentation>): String =
    JSONObject(values.mapValues { (_, value) ->
        JSONObject().put("color", value.color ?: JSONObject.NULL).put("warning", value.warningPercent ?: JSONObject.NULL).apply {
            if (value.categoryName != null) put("categoryName", value.categoryName).put("categoryIcon", value.categoryIcon?.name)
        }
    }).toString()

internal fun decodeLimitPresentation(raw: String): Map<String, LimitPresentation>? = runCatching {
    val json = JSONObject(raw)
    fun JSONObject.optionalInt(key: String): Int? = if (isNull(key)) null else get(key) as Int
    json.keys().asSequence().associateWith { key ->
        require(key.isNotBlank() && key == limitCategoryKey(key))
        val row = json.getJSONObject(key)
        val name = row.optString("categoryName").takeIf { it.isNotEmpty() }
        require(name == null || limitCategoryKey(name) == key)
        val icon = row.optString("categoryIcon").takeIf { it.isNotEmpty() }?.let(LimitIcon::valueOf)
        LimitPresentation(row.optionalInt("color"), row.optionalInt("warning"), name, icon)
    }
}.getOrNull()

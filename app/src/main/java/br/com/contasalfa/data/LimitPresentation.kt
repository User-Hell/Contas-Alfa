package br.com.contasalfa.data

import org.json.JSONObject

internal data class LimitPresentation(val color: Int?, val warningPercent: Int?) {
    init {
        require(color == null || color in 0..0xffffff)
        require(warningPercent == null || warningPercent in 1..100)
        require(color != null || warningPercent != null)
    }

    fun warns(used: Long, limit: Long): Boolean =
        warningPercent?.let { limit > 0L && used.toBigInteger() * 100.toBigInteger() >=
            limit.toBigInteger() * it.toBigInteger() } == true
}

internal fun encodeLimitPresentation(values: Map<String, LimitPresentation>): String =
    JSONObject(values.mapValues { (_, value) ->
        JSONObject().put("color", value.color ?: JSONObject.NULL).put("warning", value.warningPercent ?: JSONObject.NULL)
    }).toString()

internal fun decodeLimitPresentation(raw: String): Map<String, LimitPresentation>? = runCatching {
    val json = JSONObject(raw)
    fun JSONObject.optionalInt(key: String): Int? = if (isNull(key)) null else get(key) as Int
    json.keys().asSequence().associateWith { key ->
        require(key.isNotBlank() && key == limitCategoryKey(key))
        val row = json.getJSONObject(key)
        LimitPresentation(row.optionalInt("color"), row.optionalInt("warning"))
    }
}.getOrNull()

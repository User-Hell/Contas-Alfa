package br.com.contasalfa.mascot

import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

internal enum class PhraseMode(val label: String) { FIXED("Fixa"), RANDOM("Aleatória"), SEQUENTIAL("Sequencial") }

internal data class KyuPhrases(val mode: PhraseMode = PhraseMode.FIXED, val lines: List<String> = emptyList(),
    val fixed: Int = 0) {
    fun encode(): String = JSONObject().put("mode", mode.name).put("lines", JSONArray(lines)).put("fixed", fixed).toString()

    companion object {
        fun decode(raw: String): KyuPhrases? = runCatching {
            val json = JSONObject(raw)
            val array = json.getJSONArray("lines")
            val lines = (0 until array.length()).map { array.getString(it) }
            require(lines.all { it.isNotBlank() })
            val fixed = json.getInt("fixed")
            require(fixed in 0..lines.lastIndex.coerceAtLeast(0))
            KyuPhrases(PhraseMode.valueOf(json.getString("mode")), lines, fixed)
        }.getOrNull()
    }
}

internal val MascotExpression.phraseKey get() = "kyu_phrases_" + name.lowercase()

internal class KyuPhraseSession(private val random: Random = Random.Default) {
    private val last = mutableMapOf<MascotExpression, Pair<KyuPhrases, Int>>()
    private var active: MascotExpression? = null

    fun text(presentation: MascotPresentation, config: KyuPhrases): String {
        val expression = presentation.expression
        val previous = last[expression]?.takeIf { it.first == config }?.second
        val same = active == expression
        active = expression
        if (config.lines.isEmpty()) {
            last.remove(expression)
            return presentation.message
        }
        val count = config.lines.size
        val index = when {
            same && previous != null -> previous
            config.mode == PhraseMode.FIXED -> config.fixed
            config.mode == PhraseMode.SEQUENTIAL -> ((previous ?: -1) + 1) % count
            previous == null || count == 1 -> random.nextInt(count)
            else -> (previous + 1 + random.nextInt(count - 1)) % count
        }
        last[expression] = config to index
        return config.lines[index]
    }
}

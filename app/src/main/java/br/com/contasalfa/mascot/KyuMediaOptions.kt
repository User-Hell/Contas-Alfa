package br.com.contasalfa.mascot

import kotlin.random.Random

internal const val KYU_MEDIA_SLOTS = 5
internal const val KYU_MEDIA_BYTES = 60 * 1024 * 1024

internal data class AvatarCrop(val horizontal: Int = 0, val vertical: Int = 0)

internal data class KyuMediaOptions(
    val mode: PhraseMode = PhraseMode.FIXED,
    val fixedSlot: Int = 0,
    val crops: Map<Int, AvatarCrop> = emptyMap(),
) {
    fun encode(): String = "${mode.name}|$fixedSlot|" + crops.entries.sortedBy { it.key }
        .joinToString(",") { (slot, crop) -> "$slot:${crop.horizontal}:${crop.vertical}" }
}

internal fun decodeKyuMedia(raw: String): KyuMediaOptions? = runCatching {
    val parts = raw.split('|')
    require(parts.size == 3)
    val fixed = parts[1].toInt()
    require(fixed in -1 until KYU_MEDIA_SLOTS)
    val crops = mutableMapOf<Int, AvatarCrop>()
    if (parts[2].isNotEmpty()) parts[2].split(',').forEach { item ->
        val values = item.split(':').map(String::toInt)
        require(values.size == 3 && values[0] in 0 until KYU_MEDIA_SLOTS)
        require(values[1] in -100..100 && values[2] in -100..100)
        require(crops.put(values[0], AvatarCrop(values[1], values[2])) == null)
    }
    KyuMediaOptions(PhraseMode.valueOf(parts[0]), fixed, crops)
}.getOrNull()

internal val MascotExpression.mediaKey get() = "kyu_media_" + name.lowercase()

internal data class AvatarStyle(val slot: Int = 0, val crop: AvatarCrop = AvatarCrop(), val reducedMotion: Boolean = false)

internal class KyuMediaSession(private val random: Random = Random.Default) {
    private var active: MascotExpression? = null
    private val last = mutableMapOf<MascotExpression, Pair<PhraseMode, Int>>()

    fun select(expression: MascotExpression, options: KyuMediaOptions, slots: List<Int>): Int {
        val previous = last[expression]?.takeIf { it.first == options.mode }?.second
        val same = active == expression
        active = expression
        if (options.mode == PhraseMode.FIXED && options.fixedSlot == -1) return -1
        if (slots.isEmpty()) {
            last.remove(expression)
            return 0
        }
        val previousIndex = previous?.let(slots::indexOf) ?: -1
        val selected = when {
            options.mode == PhraseMode.FIXED -> options.fixedSlot.takeIf { it in slots } ?: slots.first()
            same && previousIndex >= 0 -> slots[previousIndex]
            options.mode == PhraseMode.SEQUENTIAL -> slots[(previousIndex + 1) % slots.size]
            previousIndex < 0 || slots.size == 1 -> slots[random.nextInt(slots.size)]
            else -> slots[(previousIndex + 1 + random.nextInt(slots.size - 1)) % slots.size]
        }
        last[expression] = options.mode to selected
        return selected
    }
}

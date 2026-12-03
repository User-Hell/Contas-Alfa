package br.com.contasalfa.mascot

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class KyuMediaSessionTest {
    @Test fun sequentialAndFixedRespectTheSlotInventory() {
        val session = KyuMediaSession()
        val expression = MascotExpression.HURT
        val ordered = KyuMediaOptions(PhraseMode.SEQUENTIAL)
        assertEquals(0, session.select(expression, ordered, emptyList()))
        assertEquals(1, session.select(expression, ordered, listOf(1, 3)))
        assertEquals(1, session.select(expression, ordered, listOf(1, 3)))
        assertEquals(0, session.select(MascotExpression.SERIOUS, ordered, emptyList()))
        assertEquals(3, session.select(expression, ordered, listOf(1, 3)))
        assertEquals(1, session.select(expression, KyuMediaOptions(fixedSlot = 3), listOf(1)))
        val original = KyuMediaOptions(fixedSlot = -1)
        assertEquals(original, decodeKyuMedia(original.encode()))
        assertEquals(-1, session.select(expression, original, listOf(1, 3)))
    }

    @Test fun randomDoesNotRepeatAfterAChangeOfExpression() {
        val session = KyuMediaSession(Random(8))
        val expression = MascotExpression.CONFIDENT
        val options = KyuMediaOptions(PhraseMode.RANDOM, 2, mapOf(2 to AvatarCrop(100, -100)))
        assertEquals(options, decodeKyuMedia(options.encode()))
        assertNull(decodeKyuMedia("FIXED|0|0:101:0"))
        val first = session.select(expression, options, listOf(0, 2))
        session.select(MascotExpression.SERIOUS, options, listOf(1))
        assertNotEquals(first, session.select(expression, options, listOf(0, 2)))
    }
}

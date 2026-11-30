package br.com.contasalfa.mascot

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class KyuPhraseSessionTest {
    private val calm = MascotPresentation(MascotExpression.CONFIDENT, "Original")
    private val serious = MascotPresentation(MascotExpression.SERIOUS, "Alerta")

    @Test fun sequentialAdvancesOnReturnToExpressionAndKeepsRecompositionsStable() {
        val session = KyuPhraseSession()
        val config = KyuPhrases(PhraseMode.SEQUENTIAL, listOf("A", "B"))
        assertEquals("A", session.text(calm, config))
        assertEquals("A", session.text(calm, config))
        assertEquals("Alerta", session.text(serious, KyuPhrases()))
        assertEquals("B", session.text(calm, config))
        assertEquals("Original", session.text(calm, KyuPhrases()))
    }

    @Test fun randomAvoidsImmediateRepeatAndFixedRespectsExplicitChoice() {
        val session = KyuPhraseSession(Random(9))
        val config = KyuPhrases(PhraseMode.RANDOM, listOf("A", "B", "C"))
        val first = session.text(calm, config)
        assertEquals(first, session.text(calm, config))
        assertEquals("C", session.text(serious, config.copy(mode = PhraseMode.FIXED, fixed = 2)))
        assertNotEquals(first, session.text(calm, config))
    }
}

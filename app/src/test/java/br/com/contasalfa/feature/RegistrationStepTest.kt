package br.com.contasalfa.feature

import org.junit.Assert.*
import org.junit.Test

class RegistrationStepTest {
    private val category = RegistrationStep("Categoria", "Em qual categoria?",
        RegistrationInput.Choice, optional = true, allowCustomText = true,
        options = listOf(RegistrationChoice("mercado", "Mercado")))

    @Test fun typedCategoryMatchesTheValueSubmittedToTheLedger() {
        assertTrue(category.answered("  Estúdio  "))
        assertEquals("Estúdio", category.display("  Estúdio  "))
        assertEquals("Mercado", category.display("mercado"))
        assertFalse(category.answered("   "))
    }

    @Test fun unavailableCardCannotBeTreatedAsFreeText() {
        val restricted = category.copy(label = "Cartão", allowCustomText = false)
        assertFalse(restricted.answered("removido"))
        assertEquals("", restricted.display("removido"))
    }
}

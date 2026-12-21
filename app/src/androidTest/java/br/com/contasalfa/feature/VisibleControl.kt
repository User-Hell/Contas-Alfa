package br.com.contasalfa.feature

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.performScrollTo

// A sheet scrolls its content independently of its fixed header and footer.
internal fun SemanticsNodeInteraction.revealControl(): SemanticsNodeInteraction {
    if (hasAnyAncestor(hasScrollAction()).matches(fetchSemanticsNode())) performScrollTo()
    return assertIsDisplayed()
}

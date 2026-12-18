package br.com.contasalfa.app

import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {
    @Test
    fun referenceSwatchesRemainDistinctAndLegible() {
        assertTrue(referenceSwatches.map { it.seed }.distinct().size == 14)
        for (palette in referenceSwatches) {
            for (dark in listOf(false, true)) {
                val scheme = appColorScheme(palette.seed, dark)
                assertTrue(scheme.background == if (dark) palette.night else palette.paper)
                assertTrue(scheme.surface == if (dark) palette.nightCard else palette.card)
                val a = scheme.surface.luminance()
                val b = scheme.onSurface.luminance()
                assertTrue((maxOf(a, b) + .05f) / (minOf(a, b) + .05f) >= 4.5f)
            }
        }
    }

    @Test
    fun primaryTextRemainsReadableForBrightAndDarkSeeds() {
        val seeds = listOf(DefaultAccent, 0xFF000000.toInt(), 0xFFFFFFFF.toInt(),
            0xFFFFFF00.toInt(), 0xFF00FFFF.toInt(), 0xFFF00119.toInt()) + referenceSwatches.map { it.seed }
        for (seed in seeds) {
            for (dark in listOf(true, false)) {
                val scheme = appColorScheme(seed, dark)
                val light = maxOf(scheme.primary.luminance(), scheme.onPrimary.luminance())
                val shadow = minOf(scheme.primary.luminance(), scheme.onPrimary.luminance())
                assertTrue("Insufficient contrast for seed $seed, dark=$dark", (light + .05f) / (shadow + .05f) >= 4.5f)
            }
        }
    }
}

package br.com.contasalfa.app

import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {
    @Test
    fun primaryTextRemainsReadableForBrightAndDarkSeeds() {
        val seeds = listOf(DefaultAccent, 0xFF000000.toInt(), 0xFFFFFFFF.toInt(),
            0xFFFFFF00.toInt(), 0xFF00FFFF.toInt(), 0xFFF00119.toInt())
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

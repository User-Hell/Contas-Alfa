package br.com.contasalfa.backup

import java.util.Base64
import org.junit.Assert.assertTrue
import org.junit.Test

class GifValidationTest {
    private val gif = Base64.getDecoder().decode("R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7")

    @Test fun acceptsCompleteGif() {
        validateGifBlocks(gif)
    }

    @Test fun rejectsTruncatedGif() {
        for (length in gif.indices) {
            assertTrue(runCatching { validateGifBlocks(gif.copyOf(length)) }.isFailure)
        }
    }
}

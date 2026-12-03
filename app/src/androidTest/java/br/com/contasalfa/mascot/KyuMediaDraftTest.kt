package br.com.contasalfa.mascot

import android.content.Context
import android.content.ContextWrapper
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class KyuMediaDraftTest {
    @Test fun discardKeepsLiveFilesAndFailedSaveRestoresReplacementAndRemoval() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val root = createTempDir(prefix = "kyu-test-", directory = context.cacheDir)
        fun area(name: String): Context = object : ContextWrapper(context) {
            override fun getFilesDir() = File(root, name).apply { mkdirs() }
        }
        val live = area("live")
        val draft = area("draft")
        val face = MascotExpression.CONFIDENT
        try {
            mascotMedia(live, face, 0).writeText("original")
            mascotMedia(live, face, 1).writeText("second")
            mascotMedia(draft, face, 0).writeText("draft")
            draft.filesDir.deleteRecursively()
            assertEquals("original", mascotMedia(live, face, 0).readText())
            mascotMedia(draft, face, 0).writeText("draft")
            assertTrue(runCatching {
                applyMascotDraft(live, draft, face, setOf(1)) { error("save failed") }
            }.isFailure)
            assertEquals("original", mascotMedia(live, face, 0).readText())
            assertEquals("second", mascotMedia(live, face, 1).readText())
            applyMascotDraft(live, draft, face, setOf(1)) {}
            assertEquals("draft", mascotMedia(live, face, 0).readText())
            assertFalse(mascotMedia(live, face, 1).exists())
        } finally { root.deleteRecursively() }
    }
}

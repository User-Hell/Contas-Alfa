package br.com.contasalfa.mascot

import android.content.Context
import android.content.ContextWrapper
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class KyuMediaDraftTest {
    @Test fun committedMediaSurvivesReopeningDataStore() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val root = createTempDir(prefix = "kyu-store-", directory = context.cacheDir)
        fun area(name: String): Context = object : ContextWrapper(context) {
            override fun getFilesDir() = File(root, name).apply { mkdirs() }
        }
        suspend fun open(action: suspend (br.com.contasalfa.data.PreferencesRepository) -> Unit) {
            val job = kotlinx.coroutines.Job()
            try {
                val store = androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(
                    scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO + job)
                ) { File(root, "kyu.preferences_pb") }
                action(br.com.contasalfa.data.PreferencesRepository(store))
            } finally {
                job.cancel()
                job.join()
            }
        }
        val live = area("live")
        val draft = area("draft")
        val face = MascotExpression.CONFIDENT
        try {
            mascotMedia(live, face, 0).writeText("before")
            mascotMedia(draft, face, 0).writeText("after")
            open { prefs ->
                assertTrue(runCatching {
                    applyMascotDraft(live, draft, face, emptySet(), prefs::committedKyuMedia) { token ->
                        prefs.savePhrases(face, KyuPhrases(PhraseMode.FIXED, listOf("nova"), 0), KyuMediaOptions(), token)
                        throw AssertionError("interrupted after DataStore commit")
                    }
                }.isFailure)
            }
            open { prefs ->
                assertNotNull(prefs.committedKyuMedia())
                recoverMascotDraft(live, prefs::committedKyuMedia)
                assertEquals("after", mascotMedia(live, face, 0).readText())
                assertFalse(hasMascotRecovery(live))
            }
        } finally { root.deleteRecursively() }
    }

    @Test fun restartRecoversUncommittedFilesAndKeepsCommittedFiles() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val root = createTempDir(prefix = "kyu-restart-", directory = context.cacheDir)
        fun area(name: String): Context = object : ContextWrapper(context) {
            override fun getFilesDir() = File(root, name).apply { mkdirs() }
        }
        val live = area("live")
        val draft = area("draft")
        val face = MascotExpression.CONFIDENT
        try {
            mascotMedia(live, face, 0).writeText("old")
            mascotMedia(draft, face, 0).writeText("new")
            var marker: String? = null
            assertTrue(runCatching {
                applyMascotDraft(live, draft, face, emptySet(), { marker }) { throw AssertionError("interrupted") }
            }.isFailure)
            assertTrue(hasMascotRecovery(live))
            val original = File(File(live.filesDir, "kyu-recovery"), mascotMedia(live, face, 0).name)
            val missing = File(root, "missing")
            assertTrue(original.renameTo(missing))
            assertTrue(runCatching { recoverMascotDraft(live) { marker } }.isFailure)
            assertTrue(hasMascotRecovery(live))
            assertTrue(missing.renameTo(original))
            recoverMascotDraft(live) { marker }
            assertEquals("old", mascotMedia(live, face, 0).readText())
            assertFalse(hasMascotRecovery(live))
            assertTrue(runCatching {
                applyMascotDraft(live, draft, face, emptySet(), { marker }) { token ->
                    marker = token
                    throw AssertionError("interrupted after preference commit")
                }
            }.isFailure)
            recoverMascotDraft(live) { marker }
            assertEquals("new", mascotMedia(live, face, 0).readText())
            assertFalse(hasMascotRecovery(live))
        } finally { root.deleteRecursively() }
    }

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
                applyMascotDraft(live, draft, face, setOf(1), { null }) { error("save failed") }
            }.isFailure)
            assertEquals("original", mascotMedia(live, face, 0).readText())
            assertEquals("second", mascotMedia(live, face, 1).readText())
            var marker: String? = null
            applyMascotDraft(live, draft, face, setOf(1), { marker }) { marker = it }
            assertEquals("draft", mascotMedia(live, face, 0).readText())
            assertFalse(mascotMedia(live, face, 1).exists())
        } finally { root.deleteRecursively() }
    }
}

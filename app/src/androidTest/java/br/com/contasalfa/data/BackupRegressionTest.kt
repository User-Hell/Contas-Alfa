package br.com.contasalfa.data

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Color
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import br.com.contasalfa.backup.BackupRepository
import br.com.contasalfa.backup.MANIFEST_ENTRY
import br.com.contasalfa.backup.backupManifest
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class BackupRegressionTest {
    @Test fun damagedArchiveLeavesExistingDataUntouched() = runBlocking {
        usingBackup { backups, db, settings, _ ->
            seed(db)
            settings.setLightTheme(true)
            val before = snapshot(db)
            val good = export(backups)
            val broken = good.copyOf(good.size / 2)
            assertTrue(runCatching { backups.readBackup(broken.inputStream()) }.isFailure)
            assertEquals(before, snapshot(db))
            assertEquals(true, settings.backupPreferences()["light_theme"])
        }
    }

    @Test fun schemaSixMigratesLegacyShoppingStatusAndMissingColumns() = runBlocking {
        usingBackup { backups, db, _, _ ->
            seed(db)
            val manifest = db.withTransaction { db.openHelper.readableDatabase.backupManifest(emptyMap()) }
                .put("schema", 6)
            val tables = manifest.getJSONObject("tables")
            tables.getJSONArray("shopping_items").getJSONObject(0).put("status", "WANTED")
            for (column in listOf("dueDay", "card", "method", "firstInstallment", "totalInstallments")) {
                tables.getJSONArray("fixed_items").getJSONObject(0).remove(column)
            }
            val zip = ByteArrayOutputStream()
            ZipOutputStream(zip).use {
                it.putNextEntry(ZipEntry(MANIFEST_ENTRY))
                it.write(manifest.toString().toByteArray())
                it.closeEntry()
            }
            val legacy = backups.readBackup(zip.toByteArray().inputStream())
            assertEquals(6, legacy.summary.schema)
            backups.restore(legacy, replace = true)
            val after = JSONObject(snapshot(db)).getJSONObject("tables")
            assertEquals("OPEN", after.getJSONArray("shopping_items").getJSONObject(0).getString("status"))
            assertTrue(after.getJSONArray("fixed_items").getJSONObject(0).isNull("card"))
        }
    }

    @Test fun fullRoundTripRestoresAllTablesPreferencesAndCustomGojo() = runBlocking {
        usingBackup { backups, db, settings, files ->
            seed(db)
            settings.setLightTheme(true)
            settings.setAccentSeed(0xFFFFCC00.toInt())
            settings.setMascotEnabled(false)
            settings.setPrivateHome(true)
            val expectedSettings = settings.backupPreferences()
            val image = File(files, "gojo_confiante.image")
            Bitmap.createBitmap(3, 3, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.CYAN)
                image.outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }
                recycle()
            }
            val expectedImage = image.readBytes()
            val before = snapshot(db)
            val file = export(backups)
            db.withTransaction {
                listOf("transactions", "monthly_budgets", "credit_statements", "shopping_items",
                    "monthly_savings", "category_limits", "fixed_items", "monthly_payments", "recurring_statements")
                    .forEach { db.openHelper.writableDatabase.execSQL("DELETE FROM $it") }
            }
            settings.restorePreferences(emptyMap(), replace = true)
            assertTrue(image.delete())
            val parsed = backups.readBackup(file.inputStream())
            assertEquals(1, parsed.summary.transactions)
            assertEquals(1, parsed.summary.cards)
            assertEquals(1, parsed.summary.images)
            backups.restore(parsed, replace = true)
            assertEquals(before, snapshot(db))
            assertEquals(expectedSettings, settings.backupPreferences())
            assertArrayEquals(expectedImage, image.readBytes())
        }
    }

    @Test fun mergeRemapsCollidingExpenseIdAndDoesNotDuplicateOnRetry() = runBlocking {
        usingBackup { backups, db, _, _ ->
            seed(db)
            val archived = backups.readBackup(export(backups).inputStream())
            db.withTransaction {
                db.openHelper.writableDatabase.execSQL("UPDATE transactions SET description='Local' WHERE id=1")
            }
            backups.restore(archived, replace = false)
            backups.restore(archived, replace = false)
            db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM transactions").use {
                assertTrue(it.moveToFirst())
                assertEquals(2, it.getInt(0))
            }
            db.openHelper.readableDatabase.query(
                "SELECT t.description FROM shopping_items s JOIN transactions t ON t.id=s.expenseId ORDER BY s.id",
            ).use {
                assertTrue(it.moveToFirst())
                assertEquals("Local", it.getString(0))
                assertTrue(it.moveToNext())
                assertEquals("Parcela", it.getString(0))
                assertFalse(it.moveToNext())
            }
        }
    }

    private suspend fun export(backups: BackupRepository) = ByteArrayOutputStream().also { backups.writeBackup(it) }.toByteArray()

    private suspend fun snapshot(db: ContasAlfaDatabase) = db.withTransaction {
        db.openHelper.readableDatabase.backupManifest(emptyMap()).toString()
    }

    private suspend fun seed(db: ContasAlfaDatabase) = db.withTransaction {
        val sql = db.openHelper.writableDatabase
        sql.execSQL("INSERT INTO transactions (id,amountCents,description,type,dateEpochDay,category,purchaseDay,creditGroup) VALUES (1,1200,'Parcela','EXPENSE',20800,'Compras',20780,'grupo')")
        sql.execSQL("INSERT INTO shopping_items (id,name,kind,priority,category,platform,link,notes,status,price,expenseId) VALUES (1,'Item','SHOPPING','HIGH','','loja','','nota','BOUGHT',1200,1)")
        sql.execSQL("INSERT INTO fixed_items (id,name,cents,income,starts,card,dueDay,method,firstInstallment,totalInstallments) VALUES ('fixo','Fixo',2500,0,'2026-11','Cartão',10,'Crédito',1,2)")
        sql.execSQL("INSERT INTO monthly_payments (month,id,paid,paidEpochDay) VALUES ('2026-11','fixo',1,20780)")
        sql.execSQL("INSERT INTO monthly_budgets VALUES ('2026-11',8900)")
        sql.execSQL("INSERT INTO credit_statements VALUES ('2026-11',2000,1)")
        sql.execSQL("INSERT INTO recurring_statements VALUES ('2026-11',2000)")
        sql.execSQL("INSERT INTO category_limits VALUES ('2026-11','Compras',7000,'LEISURE')")
        sql.execSQL("INSERT INTO monthly_savings VALUES ('2026-11',60000,3000)")
    }

    private suspend fun usingBackup(block: suspend (BackupRepository, ContasAlfaDatabase, PreferencesRepository, File) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val temp = File(context.cacheDir, java.util.UUID.randomUUID().toString()).apply { mkdirs() }
        val wrapper = object : ContextWrapper(context) {
            override fun getFilesDir() = temp
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val preferences = PreferencesRepository(PreferenceDataStoreFactory.create(scope = scope) {
            File(temp, "test.preferences_pb")
        })
        val db = Room.inMemoryDatabaseBuilder(context, ContasAlfaDatabase::class.java).build()
        try {
            block(BackupRepository(wrapper, db, preferences) {}, db, preferences, temp)
        } finally {
            db.close()
            scope.cancel()
            temp.deleteRecursively()
        }
    }
}

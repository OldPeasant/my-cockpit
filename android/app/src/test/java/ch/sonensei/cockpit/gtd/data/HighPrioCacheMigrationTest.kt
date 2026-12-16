package ch.sonensei.cockpit.gtd.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The cache schema 4 adds `highPrioSince`; an installed version 3 cache is not migrated but dropped and reloaded (the
 * cache's destructive-fallback policy, SPEC.md §9.3), so the app opens it instead of crashing on the schema change.
 */
@RunWith(AndroidJUnit4::class)
class HighPrioCacheMigrationTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @After
    fun tearDown() {
        context.deleteDatabase(GtdCacheDatabase.NAME)
    }

    private fun schema(version: Int): JsonObject =
        Json
            .parseToJsonElement(File("schemas/${GtdCacheDatabase::class.java.name}/$version.json").readText())
            .jsonObject["database"]!!
            .jsonObject

    private fun createSql(
        schema: JsonObject,
        table: String,
    ): String =
        schema["entities"]!!
            .jsonArray
            .map { it.jsonObject }
            .first { it["tableName"]!!.jsonPrimitive.content == table }["createSql"]!!
            .jsonPrimitive.content
            .replace("\${TABLE_NAME}", table)

    /** A cache as the previous app version left it: schema 3 from its committed export, with one cached Next task. */
    private fun writeVersion3Cache() {
        val v3 = schema(3)
        val file = context.getDatabasePath(GtdCacheDatabase.NAME).apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            for (entity in v3["entities"]!!.jsonArray) {
                db.execSQL(createSql(v3, entity.jsonObject["tableName"]!!.jsonPrimitive.content))
            }
            v3["setupQueries"]!!.jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
            db.execSQL(
                "INSERT INTO cached_task (view, id, ordinal, title, list, position, version, contextIds) " +
                    "VALUES ('NEXT', '${uuid(1)}', 0, 'Sort the photos', 'NEXT', 0, 1, '')",
            )
            db.execSQL("INSERT INTO cache_meta (`key`, refreshedAtEpochMs) VALUES ('NEXT', 1)")
            db.version = 3
        }
    }

    @Test
    fun `the exported schema 4 stores highPrioSince as a nullable text column, schema 3 did not`() {
        val v4 = schema(4)
        assertEquals(4, v4["version"]!!.jsonPrimitive.int)
        // Nullable (no NOT NULL): a task without the flag has no time.
        assertTrue(createSql(v4, "cached_task").contains("`highPrioSince` TEXT,"))
        assertFalse(createSql(schema(3), "cached_task").contains("highPrioSince"))
    }

    @Test
    fun `a version 3 cache opens as version 4, emptied, and then keeps highPrioSince`() =
        runBlocking {
            writeVersion3Cache()

            // The database exactly as the app builds it (with its fallback policy), not a test-only builder.
            val database = GtdDataModule.database(context)
            try {
                val dao = database.dao()
                val dropped = dao.taskRows("NEXT")
                assertEquals(emptyList<CachedTaskEntity>(), dropped.rows)
                assertNull(dropped.meta)

                val sqlite = database.openHelper.readableDatabase
                assertEquals(4, sqlite.version)
                sqlite.query("SELECT identity_hash FROM room_master_table").use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    // The running schema is the committed export: the export is what a later migration starts from.
                    assertEquals(schema(4)["identityHash"]!!.jsonPrimitive.content, cursor.getString(0))
                }

                val flagged =
                    CachedTaskEntity(
                        view = "NEXT",
                        id = uuid(2),
                        ordinal = 0,
                        title = "Renew the passport",
                        list = "NEXT",
                        position = 0,
                        version = 1,
                        projectId = null,
                        contextIds = "",
                        dueDate = null,
                        dueTime = null,
                        scheduledDate = null,
                        releasedOn = null,
                        energy = null,
                        creativity = null,
                        timeEstimateMin = null,
                        waitingForText = null,
                        waitingForContactId = null,
                        waitingSince = null,
                        notesMd = null,
                        highPrioSince = "2026-10-02T07:00:00Z",
                    )
                dao.replaceTasks("NEXT", listOf(flagged), 2L)
                assertEquals(listOf(flagged), dao.taskRows("NEXT").rows)
            } finally {
                database.close()
            }
        }
}

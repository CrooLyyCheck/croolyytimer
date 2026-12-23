package pl.croolyy.timer

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pl.croolyy.timer.data.CrooDatabase

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], application = android.app.Application::class)
class MigrationTest {
    @Test fun migrationOneToTwoPreservesLibraryAndDefaultsFinishedToFalse() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-${java.util.UUID.randomUUID()}.db"
        val schema = Json.parseToJsonElement(javaClass.getResource("/pl.croolyy.timer.data.CrooDatabase/2.json")!!.readText()).jsonObject
            .getValue("database").jsonObject.getValue("entities").jsonArray
        val helper = FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(name).callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    schema.forEach { entry ->
                        val entity = entry.jsonObject
                        val table = entity.getValue("tableName").jsonPrimitive.content
                        var sql = entity.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table)
                        if (table == "books") sql = sql.replace(", `finished` INTEGER NOT NULL DEFAULT 0", "")
                        db.execSQL(sql)
                        entity["indices"]?.jsonArray?.forEach { index ->
                            db.execSQL(index.jsonObject.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                        }
                    }
                    db.execSQL("INSERT INTO books (id,title,author,totalPages,currentPage,cover,createdAt) VALUES ('book-1','Ocalona książka','Autorka',120,0,NULL,1)")
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }).build())
        helper.writableDatabase
        helper.close()
        val migrated = Room.databaseBuilder(context, CrooDatabase::class.java, name).addMigrations(CrooDatabase.MIGRATION_1_2).build()
        try {
            assertEquals("Ocalona książka", migrated.dao().allBooks().single().title)
            assertFalse(migrated.dao().allBooks().single().finished)
        } finally { migrated.close(); context.deleteDatabase(name) }
    }

    /** Installed 1.0-1.2.1 databases must open unchanged: identity hash of the published schema 2. */
    @Test fun publishedSchemaIsUnchanged() {
        val database = Json.parseToJsonElement(javaClass.getResource("/pl.croolyy.timer.data.CrooDatabase/2.json")!!.readText())
            .jsonObject.getValue("database").jsonObject
        assertEquals(2, database.getValue("version").jsonPrimitive.int)
        assertEquals("522bb79a6a4a555adc9f1441221cca6f", database.getValue("identityHash").jsonPrimitive.content)
        assertNull(javaClass.getResource("/pl.croolyy.timer.data.CrooDatabase/3.json"))
    }
    @Test fun libraryWrittenByVersion121KeepsEverySessionAndFeedsSummaries() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "published-${java.util.UUID.randomUUID()}.db"
        val database = Json.parseToJsonElement(javaClass.getResource("/pl.croolyy.timer.data.CrooDatabase/2.json")!!.readText())
            .jsonObject.getValue("database").jsonObject
        val helper = FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(name).callback(object : SupportSQLiteOpenHelper.Callback(2) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    database.getValue("entities").jsonArray.map { it.jsonObject }.forEach { entity ->
                        val table = entity.getValue("tableName").jsonPrimitive.content
                        db.execSQL(entity.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                        entity["indices"]?.jsonArray?.forEach { db.execSQL(it.jsonObject.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table)) }
                    }
                    database.getValue("setupQueries").jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
                    db.execSQL("INSERT INTO books (id,title,author,totalPages,currentPage,cover,createdAt,finished) VALUES ('book','Tytuł','Autorka',120,30,NULL,1,1)")
                    db.execSQL("INSERT INTO timers (id,bookId,name) VALUES ('timer','book','Wieczór')")
                    db.execSQL("INSERT INTO reading_sessions (id,bookId,timerId,startedAt,endedAt,durationMs,startPage,endPage) VALUES ('one','book','timer',1793952000000,1793955600000,3600000,0,30)")
                    db.execSQL("INSERT INTO reading_sessions (id,bookId,timerId,startedAt,endedAt,durationMs,startPage,endPage) VALUES ('two','book','timer',1794052000000,1794053800000,1800000,NULL,NULL)")
                    db.execSQL("INSERT INTO general_sessions (id,startedAt,endedAt,durationMs) VALUES ('general',1793952000000,1793952060000,60000)")
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }).build())
        helper.writableDatabase
        helper.close()
        val opened = Room.databaseBuilder(context, CrooDatabase::class.java, name).addMigrations(CrooDatabase.MIGRATION_1_2).build()
        try {
            val sessions = opened.dao().allSessions()
            assertEquals(setOf("one", "two"), sessions.map { it.id }.toSet())
            assertEquals("general", opened.dao().allGeneral().single().id)
            val summary = pl.croolyy.timer.domain.ReadingSummary(opened.dao().allBooks(), pl.croolyy.timer.domain.ReadingAnalytics(sessions),
                pl.croolyy.timer.domain.SummaryPeriod.ALL, java.time.LocalDate.parse("2026-12-23"), java.time.LocalDate.parse("2026-12-23"))
            assertEquals(5_400_000L, summary.totalMs)
            assertEquals(30, summary.analytics.knownPages)
            assertEquals(sessions.toSet(), opened.dao().allSessions().toSet())
        } finally { opened.close(); context.deleteDatabase(name) }
    }
}

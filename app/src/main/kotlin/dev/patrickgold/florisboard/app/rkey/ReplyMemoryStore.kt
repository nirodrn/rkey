package dev.patrickgold.florisboard.app.rkey

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Private, on-device full-text index. Calls are intended for explicit user-approved text only. */
class ReplyMemoryStore(
    context: Context,
    databaseName: String = "rkey_reply_memory.db",
) : SQLiteOpenHelper(context, databaseName, null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE VIRTUAL TABLE reply_memory USING fts4(body, tokenize=unicode61)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun save(body: String) {
        val normalized = body.trim().take(4_000)
        require(normalized.isNotBlank()) { "Text to remember is empty." }
        readableDatabase.rawQuery("SELECT 1 FROM reply_memory WHERE body = ? LIMIT 1", arrayOf(normalized)).use {
            if (it.moveToFirst()) return
        }
        writableDatabase.insert("reply_memory", null, ContentValues().apply { put("body", normalized) })
    }

    fun search(query: String, limit: Int = 8): List<String> {
        // Build prefix terms from Unicode letters and digits only so user punctuation cannot
        // change the FTS query syntax. The newest words are the most useful typing context.
        val terms = Regex("[\\p{L}\\p{N}]{2,}")
            .findAll(query.lowercase())
            .map { it.value }
            .distinct()
            .toList()
            .takeLast(8)
        if (terms.isEmpty()) return emptyList()
        val match = terms.joinToString(" OR ") { "$it*" }
        return readableDatabase.rawQuery(
            "SELECT body FROM reply_memory WHERE reply_memory MATCH ? ORDER BY rowid DESC LIMIT ?",
            arrayOf(match, limit.coerceIn(1, 20).toString()),
        ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(0)) } }
    }

    fun clear() {
        writableDatabase.delete("reply_memory", null, null)
    }
}

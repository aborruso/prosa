package io.github.aborruso.prosa

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.net.URLEncoder

const val KEEP_MS = 90 * 24 * 60 * 60 * 1000L // entries older than this go at start-up
const val SAME_VISIT_MS = 30 * 60 * 1000L // the same URL again within this time only updates the time

/** One page in the history. */
data class Visit(val id: Long, val url: String, val title: String, val visitedAt: Long)

/**
 * The URL kept for a page: a DuckDuckGo search is kept as its text alone, without the colour parameters,
 * so the same search is one entry in either theme and is redone in the theme of the moment.
 */
fun historyUrl(url: String): String =
    searchQuery(url)?.let { "https://duckduckgo.com/?q=" + URLEncoder.encode(it, Charsets.UTF_8) } ?: url

/** Pages seen, kept on this phone only. [name] null keeps the database in memory (tests). Use off the main thread. */
class HistoryDb(context: Context, name: String? = "history.db") : SQLiteOpenHelper(context, name, null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE history(id INTEGER PRIMARY KEY, url TEXT NOT NULL, title TEXT, visited_at INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX history_visited_at ON history(visited_at)")
        db.execSQL("CREATE INDEX history_url ON history(url)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    /** Adds a visit, or moves the time of the same URL's visit of the last 30 minutes (its title stays). */
    fun record(url: String, title: String, now: Long) {
        val db = writableDatabase
        val recent = db.rawQuery(
            "SELECT id FROM history WHERE url = ? AND visited_at >= ? ORDER BY visited_at DESC LIMIT 1",
            arrayOf(url, (now - SAME_VISIT_MS).toString())
        ).use { if (it.moveToFirst()) it.getLong(0) else null }
        if (recent != null) {
            db.update("history", ContentValues().apply { put("visited_at", now) }, "id = ?", arrayOf(recent.toString()))
        } else {
            db.insert("history", null, ContentValues().apply { put("url", url); put("title", title); put("visited_at", now) })
        }
    }

    /** The article's title replaces the page's on the latest visit of the URL. */
    fun retitle(url: String, title: String) {
        writableDatabase.execSQL(
            "UPDATE history SET title = ? WHERE id = (SELECT id FROM history WHERE url = ? ORDER BY visited_at DESC LIMIT 1)",
            arrayOf(title, url)
        )
    }

    /** Newest first; with text, only the visits whose title or URL contains it. */
    fun search(text: String = ""): List<Visit> {
        val like = "%" + text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
        val where = if (text.isEmpty()) "" else "WHERE title LIKE ? ESCAPE '\\' OR url LIKE ? ESCAPE '\\'"
        val args = if (text.isEmpty()) emptyArray() else arrayOf(like, like)
        return readableDatabase.rawQuery("SELECT id, url, title, visited_at FROM history $where ORDER BY visited_at DESC", args).use {
            buildList { while (it.moveToNext()) add(Visit(it.getLong(0), it.getString(1), it.getString(2) ?: "", it.getLong(3))) }
        }
    }

    fun delete(id: Long) {
        writableDatabase.delete("history", "id = ?", arrayOf(id.toString()))
    }

    /** Puts back a deleted visit, as it was. */
    fun restore(visit: Visit) {
        writableDatabase.insert("history", null, ContentValues().apply {
            put("id", visit.id); put("url", visit.url); put("title", visit.title); put("visited_at", visit.visitedAt)
        })
    }

    fun clear() {
        writableDatabase.delete("history", null, null)
    }

    /** Deletes the visits older than 90 days. */
    fun prune(now: Long) {
        writableDatabase.delete("history", "visited_at < ?", arrayOf((now - KEEP_MS).toString()))
    }
}

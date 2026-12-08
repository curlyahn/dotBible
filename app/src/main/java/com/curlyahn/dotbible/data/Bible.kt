package com.curlyahn.dotbible.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File

data class Book(
    val id: Int,          // 1 창세기 ~ 66 요한계시록
    val name: String,     // 창세기
    val abbr: String,     // 창
    val oldTestament: Boolean,
    val chapters: Int
)

data class Verse(val number: Int, val text: String)

/** 한 장을 가리키는 위치. 진도 저장 키로도 씀 */
data class ChapterRef(val book: Int, val chapter: Int) {
    val key: Int get() = book * 1000 + chapter
    companion object { fun fromKey(k: Int) = ChapterRef(k / 1000, k % 1000) }
}

/**
 * 개역개정 본문 (앱에 들어 있는 bible.db, 읽기 전용).
 * 처음 실행할 때 assets 에서 앱 저장소로 한 번 복사해 씁니다.
 */
class Bible(context: Context) {
    private val db: SQLiteDatabase

    val books: List<Book>
    val totalChapters: Int
    val oldChapters: Int

    init {
        val file = File(context.noBackupFilesDir, "bible-v$DB_VERSION.db")
        if (!file.exists()) {
            context.noBackupFilesDir.listFiles { f -> f.name.startsWith("bible-v") }?.forEach { it.delete() }
            val tmp = File(file.path + ".tmp")
            context.assets.open("database/bible.db").use { input ->
                tmp.outputStream().use { input.copyTo(it) }
            }
            tmp.renameTo(file)
        }
        db = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)

        books = db.rawQuery("SELECT id, name_ko, abbr_ko, testament, chapter_count FROM books ORDER BY id", null).use { c ->
            buildList {
                while (c.moveToNext()) add(Book(c.getInt(0), c.getString(1), c.getString(2), c.getString(3) == "OT", c.getInt(4)))
            }
        }
        totalChapters = books.sumOf { it.chapters }
        oldChapters = books.filter { it.oldTestament }.sumOf { it.chapters }
    }

    fun book(id: Int): Book = books[id - 1]

    /** translation: "KRV"(개역개정) 또는 "NIV" */
    fun verses(book: Int, chapter: Int, translation: String = "KRV"): List<Verse> =
        db.rawQuery(
            "SELECT verse, text FROM verses WHERE translation_id=? AND book_id=? AND chapter=? ORDER BY verse",
            arrayOf(translation, book.toString(), chapter.toString())
        ).use { c ->
            buildList { while (c.moveToNext()) add(Verse(c.getInt(0), c.getString(1))) }
        }

    /** 책 이름·약어("요", "요한복음", "롬")로 책 번호 찾기. 공백·점은 무시 */
    fun findBookId(alias: String): Int? =
        db.rawQuery("SELECT book_id FROM book_aliases WHERE alias=?", arrayOf(alias.replace(Regex("[\\s.]"), "").lowercase()))
            .use { c -> if (c.moveToFirst()) c.getInt(0) else null }

    /** 한 장 안의 몇몇 절 (예: [9,10]) */
    fun versesIn(book: Int, chapter: Int, numbers: List<Int>): List<Verse> {
        val set = numbers.toSet()
        return verses(book, chapter).filter { it.number in set }
    }

    fun next(ref: ChapterRef): ChapterRef? = when {
        ref.chapter < book(ref.book).chapters -> ChapterRef(ref.book, ref.chapter + 1)
        ref.book < 66 -> ChapterRef(ref.book + 1, 1)
        else -> null
    }

    fun previous(ref: ChapterRef): ChapterRef? = when {
        ref.chapter > 1 -> ChapterRef(ref.book, ref.chapter - 1)
        ref.book > 1 -> ChapterRef(ref.book - 1, book(ref.book - 1).chapters)
        else -> null
    }

    fun title(ref: ChapterRef): String {
        val b = book(ref.book)
        return if (b.id == 19) "${b.name} ${ref.chapter}편" else "${b.name} ${ref.chapter}장"
    }

    companion object { private const val DB_VERSION = 2 }   // 2: NIV 추가
}

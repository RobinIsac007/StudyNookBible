package com.studynookbible.core.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.Book
import com.studynookbible.core.domain.Passage
import com.studynookbible.core.domain.SearchResults
import com.studynookbible.core.domain.reference.PassageReference
import com.studynookbible.core.domain.reference.ReferenceParser
import com.studynookbible.core.domain.search.QueryTerms
import com.studynookbible.core.domain.DOUAY_RHEIMS_ID
import com.studynookbible.core.domain.THIRUVIVILIAM_ID
import com.studynookbible.core.domain.CrossReference
import com.studynookbible.core.domain.CrossReferenceRepository
import com.studynookbible.core.domain.Footnote
import com.studynookbible.core.domain.Verse
import com.studynookbible.core.domain.VerseComparison
import com.studynookbible.core.domain.plan.ChapterRef
import com.studynookbible.core.domain.plan.ChapterSize
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class LocalBibleRepository @Inject constructor(@ApplicationContext private val context: Context) : BibleRepository, CrossReferenceRepository {
    private val db: SQLiteDatabase by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        val file = File(context.filesDir, "bible_content.db")
        val versionFile = File(context.filesDir, "bible_content.version")
        val version = try {
            context.assets.open("bible_content.sha256").bufferedReader().use { it.readText().trim() }
        } catch (_: java.io.FileNotFoundException) {
            "tamil-ov-bsi-1957-eng-web-2020-mal1910-web-c-v2"
        }
        if (!file.exists() || versionFile.takeIf { it.exists() }?.readText()?.trim() != version) {
            val staged = File(context.filesDir, "bible_content.db.new")
            context.assets.open("bible_content.db").use { input -> staged.outputStream().use(input::copyTo) }
            check(staged.length() > 0L) { "Bundled Bible database is empty" }
            if (file.exists()) check(file.delete()) { "Could not replace old Bible database" }
            check(staged.renameTo(file)) { "Could not install bundled Bible database" }
            versionFile.writeText(version)
        }
        SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS)
    }
    private val bookRows: List<Book> by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        buildList {
            db.rawQuery("SELECT id,sort_order,name_ta,name_en,testament,name_ml FROM books ORDER BY sort_order", null).use { c ->
                while (c.moveToNext()) add(Book(c.getString(0),c.getInt(1),c.getString(2),c.getString(3),c.getString(4),c.getString(5)))
            }
        }
    }

    private val referenceParser by lazy { ReferenceParser(bookRows) }

    private val readerBooks: List<Book> by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        val ids = buildSet {
            db.rawQuery("SELECT DISTINCT book_id FROM verses WHERE translation_id='engwebp'", null).use { cursor ->
                while (cursor.moveToNext()) add(cursor.getString(0))
            }
        }
        bookRows.filter { it.id in ids }
    }

    private val thiruviviliamBooks by lazy { editionBooks(THIRUVIVILIAM_ID) }
    private val douayRheimsBooks by lazy { editionBooks(DOUAY_RHEIMS_ID) }

    private fun editionBooks(translationId: String): List<Book> {
        val installed = db.rawQuery("SELECT 1 FROM translations WHERE id=?", arrayOf(translationId))
            .use { it.moveToFirst() }
        if (!installed) return emptyList()
        val nameColumn = if (translationId == DOUAY_RHEIMS_ID) "name_en" else "name_ta"
        return buildList {
            db.rawQuery(
                "SELECT book_id, sort_order, $nameColumn FROM edition_books WHERE translation_id=? ORDER BY sort_order",
                arrayOf(translationId)
            ).use { cursor ->
                val byId = bookRows.associateBy(Book::id)
                while (cursor.moveToNext()) {
                    val book = byId.getValue(cursor.getString(0))
                    if (translationId == DOUAY_RHEIMS_ID) {
                        add(book.copy(order = cursor.getInt(1), englishName = cursor.getString(2)))
                        continue
                    }
                    val englishName = when (book.id) {
                        "ESG" -> "Esther"
                        "DAG" -> "Daniel"
                        else -> book.englishName
                    }
                    add(book.copy(order = cursor.getInt(1), tamilName = cursor.getString(2), englishName = englishName))
                }
            }
        }
    }

    override suspend fun books(translationId: String?): List<Book> = withContext(Dispatchers.IO) { editionBookList(translationId) }

    override suspend fun chapter(translationId: String, bookId: String, chapter: Int): List<Verse> = withContext(Dispatchers.IO) {
        val args = arrayOf(translationId, bookId, chapter.toString())
        val notes = buildMap<Int, MutableList<Footnote>> {
            db.rawQuery("SELECT verse,position,text FROM footnotes WHERE translation_id=? AND book_id=? AND chapter=? ORDER BY verse,position", args).use { c ->
                while (c.moveToNext()) getOrPut(c.getInt(0)) { mutableListOf() } += Footnote(c.getInt(1), c.getString(2))
            }
        }
        buildList {
            db.rawQuery("SELECT verse,text FROM verses WHERE translation_id=? AND book_id=? AND chapter=? ORDER BY verse", args).use { c ->
                while (c.moveToNext()) add(Verse(translationId, bookId, chapter, c.getInt(0), c.getString(1), notes[c.getInt(0)].orEmpty()))
            }
        }
    }

    override suspend fun crossReferences(bookId: String, chapter: Int, verse: Int): List<CrossReference> = withContext(Dispatchers.IO) {
        buildList {
            db.rawQuery(
                "SELECT to_book,to_chapter,to_verse,to_end_chapter,to_end_verse FROM cross_references WHERE book_id=? AND chapter=? AND verse=? ORDER BY rank",
                arrayOf(bookId, chapter.toString(), verse.toString()),
            ).use { c -> while (c.moveToNext()) add(CrossReference(c.getString(0), c.getInt(1), c.getInt(2), c.getInt(3), c.getInt(4))) }
        }
    }

    override suspend fun verse(translationId: String, bookId: String, chapter: Int, verse: Int): Verse? = withContext(Dispatchers.IO) {
        db.rawQuery("SELECT text FROM verses WHERE translation_id=? AND book_id=? AND chapter=? AND verse=?",arrayOf(translationId,bookId,chapter.toString(),verse.toString())).use { c ->
            if(c.moveToFirst()) Verse(translationId,bookId,chapter,verse,c.getString(0)) else null
        }
    }

    override suspend fun searchText(query: String, translationId: String, testament: String?, limit: Int): SearchResults = withContext(Dispatchers.IO) {
        val words = query.trim().split(Whitespace).filter(String::isNotBlank).take(6).map(QueryTerms::stem)
        if (words.isEmpty()) return@withContext SearchResults(emptyList(), 0)
        val books = editionBookList(translationId)
        val byId = books.associateBy(Book::id)
        val inTestament = testament?.let { t -> books.filter { it.testament == t }.map(Book::id) }
        val where = buildString {
            append("v.translation_id = ?")
            words.forEach { _ -> append(" AND v.text LIKE ? ESCAPE '\\'") }
            inTestament?.let { ids -> append(" AND v.book_id IN (${ids.joinToString(",") { "?" }})") }
        }
        val args = (listOf(translationId) + words.map { "%${it.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")}%" } + inTestament.orEmpty()).toTypedArray()
        val total = db.rawQuery("SELECT COUNT(*) FROM verses v WHERE $where", args).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
        val passages = buildList {
            db.rawQuery(
                "SELECT v.book_id, v.chapter, v.verse, v.text FROM verses v ${orderJoin(translationId)} WHERE $where ORDER BY o.sort_order, v.chapter, v.verse LIMIT ${limit.coerceIn(1, 1000)}",
                args
            ).use { c ->
                while (c.moveToNext()) {
                    val book = byId[c.getString(0)] ?: continue
                    add(Passage(book, c.getInt(1), c.getInt(2), c.getString(3), translationId))
                }
            }
        }
        SearchResults(passages, total)
    }

    private fun editionBookList(translationId: String?) = when (translationId) {
        THIRUVIVILIAM_ID -> thiruviviliamBooks
        DOUAY_RHEIMS_ID -> douayRheimsBooks
        else -> readerBooks
    }

    /** Joins the table that holds the edition's canonical book order, as `o`. */
    private fun orderJoin(translationId: String) =
        if (translationId == THIRUVIVILIAM_ID || translationId == DOUAY_RHEIMS_ID)
            "JOIN edition_books o ON o.book_id = v.book_id AND o.translation_id = v.translation_id"
        else "JOIN books o ON o.id = v.book_id"

    override suspend fun relevantPassages(query: String, translationId: String, limit: Int): List<Passage> = withContext(Dispatchers.IO) {
        val reference = Regex("(?i)(?<![\\p{L}\\d])((?:[1-3]\\s+)?[\\p{L}.]+(?:\\s+[\\p{L}.]+)?)\\s+(\\d{1,3}):(\\d{1,3})(?!\\d)").find(query)
        reference?.let { match ->
            val parsed = referenceParser.parse("${match.groupValues[1]} ${match.groupValues[2]}:${match.groupValues[3]}")
            val verse = parsed?.verse
            if (parsed != null && verse != null) {
                val (bookId, chapter) = parsed
                val text = db.rawQuery("SELECT text FROM verses WHERE translation_id=? AND book_id=? AND chapter=? AND verse=?", arrayOf(translationId,bookId,chapter.toString(),verse.toString())).use { c -> if(c.moveToFirst()) c.getString(0) else null }
                if (text != null) return@withContext listOf(Passage(bookRows.first { it.id == bookId },chapter,verse,text,translationId))
            }
        }
        val stop = setOf("what","where","when","does","do","did","the","and","for","from","with","about","this","that","are","was","were","how","who","why","which","say","says","bible","scripture","என்ன","எங்கே","எப்போது","எப்படி","சொல்","சொல்கிறது","வேதாகமம்","பைபிள்","பற்றி","என்று","ஒரு")
        val terms = Regex("[\\p{L}\\p{N}]{2,}").findAll(query.lowercase(Locale.ROOT)).map { it.value }
            .filter { it !in stop }.distinct().take(8).toList()
        if (terms.isEmpty()) return@withContext emptyList()
        // Each typed word is looked for in its forms and in words of similar meaning; verses that say it most rank first.
        val groups = terms.map { term -> listOf(QueryTerms.stem(term)) + QueryTerms.related(term).map(QueryTerms::stem) }
        data class Candidate(val passage: Passage, val groups: MutableSet<Int> = mutableSetOf(), var score: Int = 0)
        val found = linkedMapOf<String,Candidate>()
        groups.forEachIndexed { group, alternatives ->
            for (term in alternatives.distinct()) {
                val pattern = "%${term.replace("%", "").replace("_", "")}%"
                db.rawQuery("SELECT book_id,chapter,verse,text FROM verses WHERE translation_id=? AND text LIKE ? COLLATE NOCASE LIMIT 300",arrayOf(translationId,pattern)).use { c ->
                    while(c.moveToNext()) {
                        val bookId=c.getString(0); val chapter=c.getInt(1); val verse=c.getInt(2); val text=c.getString(3)
                        val book=bookRows.firstOrNull { it.id==bookId } ?: continue
                        val candidate=found.getOrPut("$bookId:$chapter:$verse") { Candidate(Passage(book,chapter,verse,text,translationId)) }
                        candidate.groups += group
                        candidate.score += Regex(Regex.escape(term),RegexOption.IGNORE_CASE).findAll(text).count().coerceAtMost(4)
                    }
                }
            }
        }
        val minimumHits=if(terms.size>=2) 2 else 1
        val ranked=found.values.filter { it.groups.size>=minimumHits }.ifEmpty { found.values.toList() }
        ranked.sortedWith(compareByDescending<Candidate>{it.groups.size}.thenByDescending{it.score}.thenBy{it.passage.book.order}.thenBy{it.passage.chapter}.thenBy{it.passage.verse})
            .take(limit.coerceIn(1,20)).map { it.passage }
    }

    private val chapterSizeCache = java.util.concurrent.ConcurrentHashMap<String, List<ChapterSize>>()

    override suspend fun chapterSizes(translationId: String): List<ChapterSize> = withContext(Dispatchers.IO) {
        chapterSizeCache.getOrPut(translationId) {
            buildList {
                db.rawQuery(
                    "SELECT v.book_id, v.chapter, COUNT(*) FROM verses v ${orderJoin(translationId)} WHERE v.translation_id = ? GROUP BY v.book_id, v.chapter ORDER BY o.sort_order, v.chapter",
                    arrayOf(translationId)
                ).use { c -> while (c.moveToNext()) add(ChapterSize(ChapterRef(c.getString(0), c.getInt(1)), c.getInt(2))) }
            }
        }
    }

    override suspend fun reference(query: String): PassageReference? = withContext(Dispatchers.IO) { referenceParser.parse(query) }

    override suspend fun compareVerse(reference: String): VerseComparison? = withContext(Dispatchers.IO) {
        val ref = referenceParser.parse(reference)?.takeIf { it.verse != null } ?: return@withContext null
        val (bookId, chapter, verse) = Triple(ref.bookId, ref.chapter, ref.verse!!)
        val book = bookRows.first { it.id == bookId }
        val readings = buildList {
            db.rawQuery(
                """
                SELECT translation_id, text
                FROM verses
                WHERE book_id=? AND chapter=? AND verse=?
                ORDER BY translation_id
                """.trimIndent(),
                arrayOf(bookId, chapter.toString(), verse.toString())
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    add(Verse(cursor.getString(0), bookId, chapter, verse, cursor.getString(1)))
                }
            }
        }
        if (readings.isEmpty()) null else VerseComparison(book, chapter, verse, readings)
    }
}

private val Whitespace = Regex("""\s+""")

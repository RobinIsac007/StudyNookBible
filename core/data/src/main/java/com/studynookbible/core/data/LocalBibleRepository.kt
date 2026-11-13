package com.studynookbible.core.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.Book
import com.studynookbible.core.domain.Passage
import com.studynookbible.core.domain.Verse
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class LocalBibleRepository @Inject constructor(@ApplicationContext private val context: Context) : BibleRepository {
    private val db: SQLiteDatabase by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        val file = File(context.filesDir, "bible_content.db")
        val versionFile = File(context.filesDir, "bible_content.version")
        val version = "tamil-ov-bsi-1957-eng-web-2020-mal1910-v1"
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

    override suspend fun books(): List<Book> = withContext(Dispatchers.IO) { bookRows }

    override suspend fun chapter(translationId: String, bookId: String, chapter: Int): List<Verse> = withContext(Dispatchers.IO) {
        buildList {
            db.rawQuery("SELECT verse,text FROM verses WHERE translation_id=? AND book_id=? AND chapter=? ORDER BY verse",arrayOf(translationId,bookId,chapter.toString())).use { c ->
                while(c.moveToNext()) add(Verse(translationId,bookId,chapter,c.getInt(0),c.getString(1)))
            }
        }
    }

    override suspend fun verse(translationId: String, bookId: String, chapter: Int, verse: Int): Verse? = withContext(Dispatchers.IO) {
        db.rawQuery("SELECT text FROM verses WHERE translation_id=? AND book_id=? AND chapter=? AND verse=?",arrayOf(translationId,bookId,chapter.toString(),verse.toString())).use { c ->
            if(c.moveToFirst()) Verse(translationId,bookId,chapter,verse,c.getString(0)) else null
        }
    }

    override suspend fun chapterCount(bookId: String): Int = withContext(Dispatchers.IO) {
        db.rawQuery("SELECT MAX(chapter) FROM verses WHERE book_id=?",arrayOf(bookId)).use { c -> if(c.moveToFirst()) c.getInt(0) else 1 }
    }

    override suspend fun search(query: String, translationId: String?): List<Passage> = withContext(Dispatchers.IO) {
        val parsed = parseReference(query)
        if(parsed != null) {
            val (bookId,chapter,verse) = parsed
            val editions = translationId?.let(::listOf) ?: listOf("tamtcv","engwebp","mal1910")
            return@withContext editions.mapNotNull { id ->
                val verseData = db.rawQuery("SELECT text FROM verses WHERE translation_id=? AND book_id=? AND chapter=? AND verse=?",arrayOf(id,bookId,chapter.toString(),verse.toString())).use { c -> if(c.moveToFirst()) c.getString(0) else null }
                verseData?.let { Passage(bookRows.first { b -> b.id==bookId },chapter,verse,it,id) }
            }
        }
        val pattern = "%${query.trim()}%"
        val results=mutableListOf<Passage>()
        val sql=if(translationId==null) "SELECT translation_id,book_id,chapter,verse,text FROM verses WHERE text LIKE ? COLLATE NOCASE ORDER BY book_id,chapter,verse LIMIT 200" else "SELECT translation_id,book_id,chapter,verse,text FROM verses WHERE translation_id=? AND text LIKE ? COLLATE NOCASE ORDER BY book_id,chapter,verse LIMIT 200"
        val args=if(translationId==null) arrayOf(pattern) else arrayOf(translationId,pattern)
        db.rawQuery(sql,args).use { c -> while(c.moveToNext()) {
            val id=c.getString(0); val book=bookRows.firstOrNull { it.id==c.getString(1) } ?: continue
            results += Passage(book,c.getInt(2),c.getInt(3),c.getString(4),id)
        } }
        results
    }

    override suspend fun relevantPassages(query: String, translationId: String, limit: Int): List<Passage> = withContext(Dispatchers.IO) {
        val reference = Regex("(?i)(?<![\\p{L}\\d])((?:[1-3]\\s+)?[\\p{L}.]+(?:\\s+[\\p{L}.]+)?)\\s+(\\d{1,3}):(\\d{1,3})(?!\\d)").find(query)
        reference?.let { match ->
            val parsed = parseReference("${match.groupValues[1]} ${match.groupValues[2]}:${match.groupValues[3]}")
            if (parsed != null) {
                val (bookId, chapter, verse) = parsed
                val text = db.rawQuery("SELECT text FROM verses WHERE translation_id=? AND book_id=? AND chapter=? AND verse=?", arrayOf(translationId,bookId,chapter.toString(),verse.toString())).use { c -> if(c.moveToFirst()) c.getString(0) else null }
                if (text != null) return@withContext listOf(Passage(bookRows.first { it.id == bookId },chapter,verse,text,translationId))
            }
        }
        val stop = setOf("what","where","when","does","do","did","the","and","for","from","with","about","this","that","are","was","were","how","who","why","which","say","says","bible","scripture","என்ன","எங்கே","எப்போது","எப்படி","சொல்","சொல்கிறது","வேதாகமம்","பைபிள்","பற்றி","என்று","ஒரு")
        val terms = Regex("[\\p{L}\\p{N}]{2,}").findAll(query.lowercase(Locale.ROOT)).map { it.value }
            .filter { it !in stop }.distinct().take(8).toList()
        if (terms.isEmpty()) return@withContext emptyList()
        data class Candidate(val passage: Passage, var hits: Int = 0, var score: Int = 0)
        val found = linkedMapOf<String,Candidate>()
        for (term in terms) {
            val pattern = "%${term.replace("%", "").replace("_", "")}%"
            db.rawQuery("SELECT book_id,chapter,verse,text FROM verses WHERE translation_id=? AND text LIKE ? COLLATE NOCASE LIMIT 300",arrayOf(translationId,pattern)).use { c ->
                while(c.moveToNext()) {
                    val bookId=c.getString(0); val chapter=c.getInt(1); val verse=c.getInt(2); val text=c.getString(3)
                    val book=bookRows.firstOrNull { it.id==bookId } ?: continue
                    val key="$bookId:$chapter:$verse"
                    val candidate=found.getOrPut(key) { Candidate(Passage(book,chapter,verse,text,translationId)) }
                    candidate.hits++
                    candidate.score += Regex(Regex.escape(term),RegexOption.IGNORE_CASE).findAll(text).count().coerceAtMost(4)
                }
            }
        }
        val minimumHits=if(terms.size>=2) 2 else 1
        val ranked=found.values.filter { it.hits>=minimumHits }.ifEmpty { found.values.toList() }
        ranked.sortedWith(compareByDescending<Candidate>{it.hits}.thenByDescending{it.score}.thenBy{it.passage.book.order}.thenBy{it.passage.chapter}.thenBy{it.passage.verse})
            .take(limit.coerceIn(1,20)).map { it.passage }
    }

    override suspend fun chapterNumberForReference(query: String): Triple<String,Int,Int>? = withContext(Dispatchers.IO) { parseReference(query) }

    private fun parseReference(query: String): Triple<String,Int,Int>? {
        val match=Regex("^\\s*(.+?)\\s+(\\d+)(?::(\\d+))?\\s*$").find(query) ?: return null
        val name=match.groupValues[1].trim().lowercase(Locale.ROOT).replace(".","")
        val chapter=match.groupValues[2].toIntOrNull() ?: return null
        val verse=match.groupValues[3].toIntOrNull() ?: 1
        val aliases=mapOf(
            "genesis" to "GEN","gen" to "GEN","ஆதியாகமம்" to "GEN","exodus" to "EXO","exo" to "EXO","யாத்திராகமம்" to "EXO",
            "psalm" to "PSA","psalms" to "PSA","சங்கீதம்" to "PSA","matthew" to "MAT","matt" to "MAT","மத்தேயு" to "MAT",
            "mark" to "MRK","மாற்கு" to "MRK","luke" to "LUK","லூக்கா" to "LUK","john" to "JHN","jhn" to "JHN","யோவான்" to "JHN",
            "acts" to "ACT","அப்போஸ்தலர்" to "ACT","romans" to "ROM","ரோமர்" to "ROM","revelation" to "REV","rev" to "REV","வெளிப்படுத்தின விசேஷம்" to "REV"
        )
        val book=aliases[name] ?: bookRows.firstOrNull { it.englishName.lowercase(Locale.ROOT)==name || it.tamilName==name || it.malayalamName==name }?.id ?: return null
        return Triple(book,chapter,verse)
    }
}

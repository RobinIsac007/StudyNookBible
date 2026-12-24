package com.studynookbible.core.domain.reference

import com.studynookbible.core.domain.Book
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReferenceParserTest {
    private val parser = ReferenceParser(
        listOf(
            Book("GEN", 1, "ஆதியாகமம்", "Genesis", "OT", "ഉല്പത്തി"),
            Book("JOS", 6, "யோசுவா", "Joshua", "OT", "യോശുവ"),
            Book("PSA", 19, "சங்கீதம்", "Psalms", "OT", "സങ്കീൎത്തനങ്ങൾ"),
            Book("JHN", 43, "யோவான்", "John", "NT", "യോഹന്നാൻ"),
            Book("ROM", 45, "ரோமர்", "Romans", "NT", "റോമർ"),
            Book("1CO", 46, "1 கொரிந்தியர்", "1 Corinthians", "NT", "൧. കൊരിന്ത്യർ"),
            Book("PHP", 50, "பிலிப்பியர்", "Philippians", "NT", "ഫിലിപ്പിയർ"),
            Book("PHM", 57, "பிலேமோன்", "Philemon", "NT", "ഫിലേമോൻ"),
            Book("1JN", 62, "1 யோவான்", "1 John", "NT", "൧. യോഹന്നാൻ"),
        )
    )

    @Test fun `reads English names, codes and abbreviations`() {
        assertEquals(PassageReference("JHN", 3, 16), parser.parse("John 3:16"))
        assertEquals(PassageReference("JHN", 3, 16), parser.parse("jn 3 16"))
        assertEquals(PassageReference("JHN", 3, 16), parser.parse("JHN 3.16"))
        assertEquals(PassageReference("PSA", 23), parser.parse("Ps 23"))
        assertEquals(PassageReference("PHM", 1), parser.parse("phlm 1"))
        assertEquals(PassageReference("PHP", 4, 6), parser.parse("Phil 4:6"))
    }

    @Test fun `reads numbered books in every spelling`() {
        val love = PassageReference("1CO", 13, 4, 7)
        assertEquals(love, parser.parse("1 Cor 13:4-7"))
        assertEquals(love, parser.parse("1cor 13:4–7"))
        assertEquals(love, parser.parse("I Corinthians 13:4-7"))
        assertEquals(love, parser.parse("First Corinthians 13:4-7"))
        assertEquals(PassageReference("1JN", 4, 8), parser.parse("1 John 4:8"))
    }

    @Test fun `reads Tamil and Malayalam names and their starts`() {
        assertEquals(PassageReference("GEN", 1), parser.parse("ஆதி 1"))
        assertEquals(PassageReference("ROM", 8, 28), parser.parse("ரோமர் 8:28"))
        assertEquals(PassageReference("1CO", 13), parser.parse("൧. കൊരിന്ത്യർ 13"))
        assertEquals(PassageReference("JHN", 1), parser.parse("യോഹന്നാൻ"))
    }

    @Test fun `a shared start means the first book in order`() {
        assertEquals("JOS", parser.bookId("jo"))
        assertEquals("JHN", parser.bookId("joh"))
    }

    @Test fun `plain words are not references`() {
        assertNull(parser.parse("love one another"))
        assertNull(parser.parse("faith"))
        assertNull(parser.parse("j 3"))
        assertNull(parser.parse("John 0"))
    }
}

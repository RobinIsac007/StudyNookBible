package com.studynookbible.core.domain.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QueryTermsTest {
    @Test
    fun `english forms share a stem that matches each other`() {
        listOf("worry", "worries", "worried").forEach { assertEquals("worr", QueryTerms.stem(it)) }
        assertEquals("lov", QueryTerms.stem("loving"))
        assertEquals("lov", QueryTerms.stem("loved"))
        assertEquals("forgiv", QueryTerms.stem("forgives"))
        assertTrue("forgiveness".contains(QueryTerms.stem("forgiven")))
        assertEquals("bless", QueryTerms.stem("blessed"))
        assertEquals("righteousness", QueryTerms.stem("righteousness"))
    }

    @Test
    fun `short words and other scripts are kept as typed`() {
        assertEquals("love", QueryTerms.stem("Love"))
        assertEquals("அன்பு", QueryTerms.stem("அன்பு"))
    }

    @Test
    fun `related words are found from any form`() {
        assertEquals(listOf("anxious", "anxiety"), QueryTerms.related("Worried"))
        assertEquals(emptyList<String>(), QueryTerms.related("Moses"))
    }
}

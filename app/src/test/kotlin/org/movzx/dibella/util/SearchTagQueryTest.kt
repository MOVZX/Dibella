package org.movzx.dibella.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchTagQueryTest {
    private val names =
        listOf(
            "Woman",
            "Anime",
            "Dragon",
            "Fellatio",
            "Oral",
            "Cum",
            "Nudity",
            "Partial Nudity",
            "Explicit Female Nudity",
            "Sexual Acts",
            "Landscape",
        )
    private val ids = listOf(5133, 4, 5499, 2084, 231, 5195, 2013, 111942, 112683, 111991, 8363)

    private fun find(query: String): String? = SearchTagQuery.tagIdsFor(query, names, ids)

    @Test
    fun `a phrase that spells a tag name maps to its id`() {
        assertEquals("5499", find("dragon"))
        assertEquals("5133", find("Woman"))
        assertEquals("8363", find("landscape photography"))
    }

    @Test
    fun `a synonym maps to its closest tag only`() {
        assertEquals("2084", find("blowjob"))
        assertEquals("2013", find("nude"))
    }

    @Test
    fun `words the user typed are all kept`() {
        assertEquals("2084,231", find("fellatio oral"))
        assertEquals("2084", find("fellatio blowjob"))
    }

    @Test
    fun `an unknown phrase maps to no tags`() {
        assertNull(find("chromatic aberration"))
        assertNull(find("ab"))
        assertNull(find(""))
    }
}

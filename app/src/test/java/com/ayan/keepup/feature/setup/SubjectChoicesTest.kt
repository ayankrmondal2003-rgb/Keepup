package com.ayan.keepup.feature.setup

import com.ayan.keepup.feature.setup.SetupViewModel.Companion.DEFAULT_SUBJECTS
import com.ayan.keepup.feature.setup.SetupViewModel.Companion.cleanSubject
import com.ayan.keepup.feature.setup.SetupViewModel.Companion.subjectChoices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SubjectChoicesTest {

    @Test
    fun `new user sees the default subjects`() {
        assertEquals(DEFAULT_SUBJECTS, subjectChoices(recent = emptyList(), lastSubject = null, added = emptyList()))
    }

    @Test
    fun `a subject added by a new user goes first and defaults stay`() {
        assertEquals(listOf("physics") + DEFAULT_SUBJECTS, subjectChoices(emptyList(), null, listOf("physics")))
    }

    @Test
    fun `one subject of their own keeps the defaults as suggestions`() {
        assertEquals(listOf("physics") + DEFAULT_SUBJECTS, subjectChoices(emptyList(), lastSubject = "physics", added = emptyList()))
    }

    @Test
    fun `a default already used is not shown twice`() {
        assertEquals(listOf("Coding", "chemistry", "reading"), subjectChoices(listOf("Coding"), null, emptyList()))
    }

    @Test
    fun `history replaces the defaults, last used first, no duplicates ignoring case`() {
        val result = subjectChoices(recent = listOf("dsa", "Chem", "reading"), lastSubject = "chem", added = emptyList())
        assertEquals(listOf("chem", "dsa", "reading"), result)
    }

    @Test
    fun `at most eight chips`() {
        val recent = (1..20).map { "s$it" }
        assertEquals(SetupViewModel.MAX_SUBJECTS, subjectChoices(recent, null, emptyList()).size)
    }

    @Test
    fun `typed subjects are tidied`() {
        assertEquals("organic chem", cleanSubject("  organic    chem "))
        assertNull(cleanSubject("    "))
        assertEquals(SetupViewModel.MAX_SUBJECT_LENGTH, cleanSubject("x".repeat(100))!!.length)
    }
}

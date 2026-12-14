package com.ayan.keepup.feature.studio

import com.ayan.keepup.domain.model.ProductivitySession
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class StudioTextTest {
    private val zone = ZoneId.of("Asia/Kolkata")

    private fun session(id: Long, start: LocalDateTime, subject: String, credited: Long) = ProductivitySession(
        id = id,
        subject = subject,
        startTimeMillis = start.atZone(zone).toInstant().toEpochMilli(),
        creditedSeconds = credited,
    )

    @Test
    fun `rows are newest first with part of day, date, subject and credited time`() {
        val rows = studioRows(
            listOf(
                session(1, LocalDateTime.of(2026, 12, 13, 9, 0), "exam prep", 45 * 60),
                session(2, LocalDateTime.of(2026, 12, 14, 18, 30), "physics", 2 * 3600),
            ),
            zone,
        )
        assertEquals(
            listOf(
                StudioRow(2, "Evening session", "Dec 14 · physics", "2h 00m"),
                StudioRow(1, "Morning session", "Dec 13 · exam prep", "45m"),
            ),
            rows,
        )
    }

    @Test
    fun `blank subject leaves only the date`() {
        val row = studioRows(listOf(session(3, LocalDateTime.of(2026, 12, 14, 23, 10), " ", 39)), zone).single()
        assertEquals(StudioRow(3, "Night session", "Dec 14", "39s"), row)
    }

    @Test
    fun `part of day boundaries`() {
        assertEquals(listOf("Night", "Morning", "Afternoon", "Evening", "Night"), listOf(4, 5, 12, 17, 21).map(::partOfDay))
    }

    private fun millis(t: LocalDateTime) = t.atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `session label and subtitle follow Figma's "Evening study · May 24"`() {
        val start = millis(LocalDateTime.of(2026, 5, 24, 19, 0))
        assertEquals("Evening study", sessionLabel(start, "Study", zone))
        assertEquals("Evening deep work", sessionLabel(start, "Deep work", zone))
        assertEquals("Evening study", sessionLabel(start, "  ", zone))
        assertEquals("Evening study · May 24", studioSubtitle(start, "Study", zone))
    }

    @Test
    fun `template texts for a two-hour session`() {
        val start = millis(LocalDateTime.of(2026, 5, 24, 19, 0))
        assertEquals(
            com.ayan.keepup.domain.model.TemplateContent(
                sessionLabel = "Evening study", category = "Study", dateLabel = "24 May",
                focusShort = "2h 00m", focusClock = "02:00:00", flipHours = "02", flipMinutes = "00",
                pauses = 2, breakMinutes = 8,
            ),
            templateContent(start, 2 * 3600, "Study", pauses = 2, breakMinutes = 8, zone = zone),
        )
        val short = templateContent(start, 3 * 60 + 42, "Reading", 0, 0, zone)
        assertEquals("3m", short.focusShort)
        assertEquals("00:03:42", short.focusClock)
        assertEquals("00" to "03", short.flipHours to short.flipMinutes)
    }

    @Test
    fun `category chips keep the defaults first, then the user's own, each once`() {
        assertEquals(listOf("Study", "Deep work", "Reading", "Other", "physics"), categoryChoices("physics", listOf("Physics", "study")))
        assertEquals(listOf("Study", "Deep work", "Reading", "Other", "chem", "physics"), categoryChoices("Study", listOf("chem", "physics")))
    }
}

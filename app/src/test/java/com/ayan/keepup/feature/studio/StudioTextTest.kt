package com.ayan.keepup.feature.studio

import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.SessionMedia
import com.ayan.keepup.domain.model.TimelapseStatus
import java.time.LocalDate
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

    private fun media(status: TimelapseStatus, deleted: Boolean = false) = SessionMedia(
        timelapseStatus = status,
        timelapsePath = if (status == TimelapseStatus.DONE) "t.mp4" else null,
        timelapseSeconds = 30,
        fullVideoDeletedAtMillis = if (deleted) 1L else null,
    )

    @Test
    fun `sections split at this Monday, newest first, and leave out empty ones`() {
        val today = LocalDate.of(2026, 12, 22) // Tuesday; Monday is the 21st
        val sessions = listOf(
            session(1, LocalDateTime.of(2026, 12, 13, 9, 0), "exam prep", 2_700),
            session(2, LocalDateTime.of(2026, 12, 21, 0, 10), "physics", 7_200),
            session(3, LocalDateTime.of(2026, 12, 20, 23, 50), "Study", 600),
            session(4, LocalDateTime.of(2026, 12, 22, 18, 0), "Study", 60),
        )
        val sections = studioSections(sessions, emptyMap(), today, zone)
        assertEquals(listOf("This week", "Earlier"), sections.map { it.title })
        assertEquals(listOf(4L, 2L), sections[0].clips.map { it.sessionId })
        assertEquals(listOf(3L, 1L), sections[1].clips.map { it.sessionId })
        assertEquals(listOf("2 sessions", "2 sessions"), sections.map { it.caption })

        val onlyOld = studioSections(listOf(sessions[0]), emptyMap(), today, zone)
        assertEquals(listOf("Earlier"), onlyOld.map { it.title })
        assertEquals("1 session", onlyOld.single().caption)
        assertEquals(emptyList<StudioSection>(), studioSections(emptyList(), emptyMap(), today, zone))
    }

    @Test
    fun `a card has a title, date and category, and the focus time`() {
        val clip = studioClip(session(2, LocalDateTime.of(2026, 12, 14, 18, 30), "physics", 7_200), null, zone)
        assertEquals("Evening Physics", clip.title)
        val own = studioClip(session(4, LocalDateTime.of(2026, 12, 14, 18, 30), "physics", 60).copy(title = "Mock test #3"), null, zone)
        assertEquals("Mock test #3", own.title)
        assertEquals("Dec 14 · physics", clip.subtitle)
        assertEquals("2h 00m", clip.focusTime)
        val blank = studioClip(session(3, LocalDateTime.of(2026, 12, 14, 23, 10), " ", 39), null, zone)
        assertEquals("Dec 14", blank.subtitle)
        assertEquals("39s", blank.focusTime)
    }

    @Test
    fun `card states follow the time-lapse`() {
        fun state(status: TimelapseStatus, credited: Long = 7_200, making: Float? = null, deleted: Boolean = false) =
            studioClip(session(1, LocalDateTime.of(2026, 12, 14, 9, 0), "Study", credited).copy(media = media(status, deleted)), making, zone).state

        // 2 h of video at 30 s: the real length; 20 s of video isn't sped up.
        assertEquals(ClipState.Ready("30s clip"), state(TimelapseStatus.DONE))
        assertEquals(ClipState.Ready("20s clip"), state(TimelapseStatus.DONE, credited = 20))
        assertEquals(ClipState.Failed, state(TimelapseStatus.FAILED))
        assertEquals(ClipState.Making(42), state(TimelapseStatus.MAKING, making = 0.425f))
        assertEquals(ClipState.Making(null), state(TimelapseStatus.MAKING))
        assertEquals(ClipState.Making(99), state(TimelapseStatus.MAKING, making = 1f))
        assertEquals(ClipState.NotMade, state(TimelapseStatus.NONE))
        assertEquals(ClipState.NoVideo, state(TimelapseStatus.NONE, credited = 0))
        assertEquals(ClipState.NoVideo, state(TimelapseStatus.NONE, deleted = true))
        // A finished time-lapse stays shareable after the full video is cleaned up.
        assertEquals(ClipState.Ready("30s clip"), state(TimelapseStatus.DONE, deleted = true))
    }

    private fun millis(t: LocalDateTime) = t.atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `the subtitle is the title and the date, as Figma's "Evening study · May 24"`() {
        val start = millis(LocalDateTime.of(2026, 5, 24, 19, 0))
        assertEquals("Evening Study · May 24", studioSubtitle("Evening Study", start, zone))
    }

    @Test
    fun `template texts for a two-hour session`() {
        val start = millis(LocalDateTime.of(2026, 5, 24, 19, 0))
        assertEquals(
            com.ayan.keepup.domain.model.TemplateContent(
                title = "Evening Study", category = "Study", dateLabel = "24 May",
                focusShort = "2h 00m", focusClock = "02:00:00", flipHours = "02", flipMinutes = "00",
                pauses = 2, breakMinutes = 8, note = "Two past papers",
            ),
            templateContent("Evening Study", start, 2 * 3600, "Study", pauses = 2, breakMinutes = 8, zone = zone, note = " Two past papers "),
        )
        val short = templateContent("Evening Reading", start, 3 * 60 + 42, "Reading", 0, 0, zone, note = "  ")
        assertEquals(null, short.note)
        assertEquals("3m", short.focusShort)
        assertEquals("00:03:42", short.focusClock)
        assertEquals("00" to "03", short.flipHours to short.flipMinutes)
    }

    @Test
    fun `a session in a journey carries its day and countdown`() {
        val start = millis(LocalDateTime.of(2026, 12, 22, 19, 0))
        val stamp = com.ayan.keepup.domain.model.JourneyStamp("JEE prep", 47, 32)
        val content = templateContent("Evening Study", start, 3600, "Study", 0, 0, zone, journey = stamp)
        assertEquals("Day 47 of JEE prep", content.journey)
        assertEquals("32 days to go", content.countdown)
        assertEquals(null, templateContent("Evening Study", start, 3600, "Study", 0, 0, zone).journey)
    }

    @Test
    fun `category chips keep the defaults first, then the user's own, each once`() {
        assertEquals(listOf("Study", "Deep work", "Reading", "Other", "physics"), categoryChoices("physics", listOf("Physics", "study")))
        assertEquals(listOf("Study", "Deep work", "Reading", "Other", "chem", "physics"), categoryChoices("Study", listOf("chem", "physics")))
    }
}

/** Phase 4 T8: the studio's focus quality card. */
class TimelapseNoteTest {
    @Test
    fun `a 1080p session's 720p time-lapse says why, and only once it is done`() {
        assertEquals("Made in 720p to save space.", timelapseNote(TimelapseStatus.DONE, com.ayan.keepup.domain.usecase.MakeTimelapse.MADE_720_FOR_SPACE))
        assertEquals(
            "Made in 720p: this phone couldn't make it in 1080p.",
            timelapseNote(TimelapseStatus.DONE, com.ayan.keepup.domain.usecase.MakeTimelapse.MADE_720_AFTER_FAILURE),
        )
        assertEquals(null, timelapseNote(TimelapseStatus.DONE, null))
        // A failure's reason is shown with "Try again", never here.
        assertEquals(null, timelapseNote(TimelapseStatus.FAILED, "low storage"))
    }
}

class FocusQualityTextTest {
    @Test
    fun `facts only, never blame`() {
        assertEquals("On camera the whole time · no pauses", qualityDetail(100, 0, endedEarly = false))
        assertEquals("On camera the whole time · 3 pauses · the phone ended it early", qualityDetail(97, 3, endedEarly = true))
        assertEquals("On camera 84% of the time · 1 pause", qualityDetail(84, 1, endedEarly = false))
    }

    private fun clip(id: Long) = StudioClip(id, "Clip $id", "Dec 21 · Study", "1h 00m", null, ClipState.Ready("30s clip"))

    @Test
    fun `the newest clip becomes the big card and is not repeated in the grid`() {
        val sections = listOf(
            StudioSection("This week", "3 sessions", listOf(clip(5), clip(4), clip(3))),
            StudioSection("Earlier", "1 session", listOf(clip(1))),
        )
        val page = studioPage(sections)
        assertEquals(5L, page.latest?.sessionId)
        assertEquals(listOf(listOf(4L, 3L), listOf(1L)), page.sections.map { s -> s.clips.map { it.sessionId } })
        // The caption keeps counting every session of the week, the big card included.
        assertEquals("3 sessions", page.sections[0].caption)
    }

    @Test
    fun `a week with only the newest clip leaves no empty heading`() {
        val page = studioPage(
            listOf(
                StudioSection("This week", "1 session", listOf(clip(5))),
                StudioSection("Earlier", "2 sessions", listOf(clip(2), clip(1))),
            ),
        )
        assertEquals(5L, page.latest?.sessionId)
        assertEquals(listOf("Earlier"), page.sections.map { it.title })
        assertEquals(StudioPage(null, emptyList()), studioPage(emptyList()))
    }

    @Test
    fun `the carousel goes round and has no sides with a single choice`() {
        assertEquals(3, carouselNeighbour(0, 4, -1))
        assertEquals(1, carouselNeighbour(0, 4, +1))
        assertEquals(0, carouselNeighbour(3, 4, +1))
        assertEquals(1, carouselNeighbour(0, 2, -1))
        assertEquals(null, carouselNeighbour(0, 1, +1))
    }

    @Test
    fun `pauses label and score ring share`() {
        assertEquals("Pause", pausesLabel(1))
        assertEquals("Pauses", pausesLabel(0))
        assertEquals("Pauses", pausesLabel(3))
        assertEquals(0.92f, scoreFraction("92"), 0.0001f)
        assertEquals(1f, scoreFraction("100"), 0.0001f)
        assertEquals(0f, scoreFraction("–"), 0.0001f)
    }
}

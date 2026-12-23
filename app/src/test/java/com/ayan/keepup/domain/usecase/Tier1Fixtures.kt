package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.SessionStatus
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

/** Shared helpers for the Phase 4 Tier 1 calculator tests (UTC, so no DST surprises). */
internal object Tier1Fixtures {
    val zone: ZoneOffset = ZoneOffset.UTC

    fun millis(date: LocalDate, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(date, java.time.LocalTime.of(hour, 0)).toInstant(zone).toEpochMilli() + minute * 60_000L

    /** A saved session starting at [hour]:[minute] on [date], [minutes] long, all of it credited. */
    fun session(
        id: Long,
        date: LocalDate,
        hour: Int,
        minutes: Long,
        minute: Int = 0,
        subject: String = "Study",
        credited: Long = minutes * 60,
    ) = ProductivitySession(
        id = id,
        subject = subject,
        startTimeMillis = millis(date, hour, minute),
        endTimeMillis = millis(date, hour, minute) + minutes * 60_000,
        status = SessionStatus.SAVED,
        creditedSeconds = credited,
    )
}

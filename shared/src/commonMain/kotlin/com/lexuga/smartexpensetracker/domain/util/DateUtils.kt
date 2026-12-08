package com.lexuga.smartexpensetracker.domain.util

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** Parses "YYYY-MM-DD". Returns null for null, blank, or malformed input (e.g. "yesterday"). */
fun parseIsoDate(value: String?): LocalDate? =
    value?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

/** 00:00:00 of this date in [tz], as epoch millis. This is the inclusive start of the day. */
fun LocalDate.startOfDayMillis(tz: TimeZone): Long =
    atStartOfDayIn(tz).toEpochMilliseconds()

/** 00:00:00 of the FOLLOWING day in [tz]. Use as the exclusive upper bound of a range. */
fun LocalDate.startOfNextDayMillis(tz: TimeZone): Long =
    plus(1, DateTimeUnit.DAY).startOfDayMillis(tz)

/** The calendar date this epoch-millis instant falls on in [tz]. */
fun Long.toLocalDate(tz: TimeZone): LocalDate =
    Instant.fromEpochMilliseconds(this).toLocalDateTime(tz).date

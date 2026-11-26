package com.example.shiftalarm.utils

import com.example.shiftalarm.data.ShiftType
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object ShiftCalculator {

    private val ISO: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    /** Якорь — ПЕРВЫЙ день рабочего блока. */
    fun parseAnchor(raw: String?, fallback: LocalDate = LocalDate.now()): LocalDate =
        try {
            if (raw.isNullOrBlank()) fallback else LocalDate.parse(raw, ISO)
        } catch (e: Exception) {
            fallback
        }

    fun formatAnchor(date: LocalDate): String = date.format(ISO)

    fun isWorkDay(date: LocalDate, anchor: LocalDate, blockLength: Int): Boolean {
        val block = blockLength.coerceIn(1, 14)
        val cycle = block * 2L
        val offset = Math.floorMod(ChronoUnit.DAYS.between(anchor, date), cycle)
        return offset < block
    }

    fun matches(date: LocalDate, anchor: LocalDate, blockLength: Int, type: ShiftType): Boolean =
        when (type) {
            ShiftType.ALL -> true
            ShiftType.WORK_DAY -> isWorkDay(date, anchor, blockLength)
            ShiftType.OFF_DAY -> !isWorkDay(date, anchor, blockLength)
        }

    fun nextTrigger(
        anchor: LocalDate,
        blockLength: Int,
        type: ShiftType,
        hour: Int,
        minute: Int,
        now: ZonedDateTime = ZonedDateTime.now()
    ): ZonedDateTime {
        val zone = now.zone
        val time = LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        var day = now.toLocalDate()
        if (!ZonedDateTime.of(day, time, zone).isAfter(now)) day = day.plusDays(1)

        repeat(400) {
            if (matches(day, anchor, blockLength, type)) return ZonedDateTime.of(day, time, zone)
            day = day.plusDays(1)
        }
        return ZonedDateTime.of(day, time, zone)
    }

    fun upcoming(
        anchor: LocalDate,
        blockLength: Int,
        type: ShiftType,
        hour: Int,
        minute: Int,
        count: Int,
        now: ZonedDateTime = ZonedDateTime.now()
    ): List<ZonedDateTime> {
        val out = ArrayList<ZonedDateTime>(count)
        var cursor = now
        repeat(count) {
            val next = nextTrigger(anchor, blockLength, type, hour, minute, cursor)
            out.add(next)
            cursor = next
        }
        return out
    }
}
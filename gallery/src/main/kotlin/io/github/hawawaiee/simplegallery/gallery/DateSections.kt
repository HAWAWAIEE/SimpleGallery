package io.github.hawawaiee.simplegallery.gallery

import io.github.hawawaiee.simplegallery.media.PhotoList
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal enum class DateUnit {
    DAY,
    MONTH;

    fun startOf(date: LocalDate): LocalDate = if (this == DAY) date else date.withDayOfMonth(1)

    fun label(start: LocalDate, today: LocalDate): String = when {
        this == MONTH -> monthFormat
        start.year == today.year -> dayFormat
        else -> dayWithYearFormat
    }.format(start)

    private companion object {
        val dayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("M월 d일 (E)", Locale.KOREAN)
        val dayWithYearFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy년 M월 d일 (E)", Locale.KOREAN)
        val monthFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy년 M월", Locale.KOREAN)
    }
}

/**
 * 최신순 목록을 날짜별 구역으로 나눈다. 구역마다 머리글이 한 칸을 차지하는 격자의 칸 번호 계산도 맡는다.
 *
 * 구역의 경계 시각만 비교하므로 사진마다 날짜를 계산하지 않는다.
 */
internal class DateSections private constructor(
    private val dates: List<LocalDate>,
    private val starts: IntArray,
    private val photoCount: Int,
) {
    val count: Int get() = starts.size

    fun date(section: Int): LocalDate = dates[section]

    fun photos(section: Int): IntRange =
        starts[section] until (if (section + 1 < starts.size) starts[section + 1] else photoCount)

    /** 격자의 [cell]번째 칸이 속한 구역. 나누지 않은 목록이면 -1. */
    fun sectionAtCell(cell: Int): Int {
        var low = 0
        var high = starts.size - 1
        var found = -1
        while (low <= high) {
            val middle = (low + high) / 2
            if (starts[middle] + middle <= cell) {
                found = middle
                low = middle + 1
            } else {
                high = middle - 1
            }
        }
        return found
    }

    /** 격자의 [cell]번째 칸에 있는 사진의 번호. 머리글이면 null. */
    fun photoAtCell(cell: Int): Int? {
        if (starts.isEmpty()) return cell.takeIf { it in 0 until photoCount }
        val section = sectionAtCell(cell)
        if (section < 0) return null
        return (cell - section - 1).takeIf { it in photos(section) }
    }

    companion object {
        fun of(photos: PhotoList, unit: DateUnit, zone: ZoneId): DateSections {
            val dates = ArrayList<LocalDate>()
            val starts = ArrayList<Int>()
            var sectionBegins = Long.MAX_VALUE
            for (i in 0 until photos.size) {
                val takenAt = photos.takenAtMillis(i)
                if (takenAt < sectionBegins) {
                    val date = unit.startOf(Instant.ofEpochMilli(takenAt).atZone(zone).toLocalDate())
                    sectionBegins = date.atStartOfDay(zone).toInstant().toEpochMilli()
                    dates += date
                    starts += i
                }
            }
            return DateSections(dates, starts.toIntArray(), photos.size)
        }

        /** 시간순이 아닌 목록(사용자의 모음)은 나누지 않는다. */
        fun none(photos: PhotoList) = DateSections(emptyList(), IntArray(0), photos.size)
    }
}

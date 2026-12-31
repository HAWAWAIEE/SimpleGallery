package io.github.hawawaiee.simplegallery.gallery

import io.github.hawawaiee.simplegallery.media.PhotoList
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/**
 * 최신순 목록을 월별 구역으로 나눈다. 구역마다 머리글이 한 칸을 차지하는 격자의 칸 번호 계산도 맡는다.
 *
 * 달의 경계 시각만 비교하므로 사진마다 날짜를 계산하지 않는다.
 */
internal class MonthSections private constructor(
    private val months: List<YearMonth>,
    private val starts: IntArray,
    private val photoCount: Int,
) {
    val count: Int get() = starts.size

    fun month(section: Int): YearMonth = months[section]

    fun start(section: Int): Int = starts[section]

    fun end(section: Int): Int = if (section + 1 < starts.size) starts[section + 1] else photoCount

    /** 격자의 [cell]번째 칸에 있는 사진의 번호. 머리글이면 null. */
    fun photoAtCell(cell: Int): Int? {
        if (starts.isEmpty()) return cell.takeIf { it in 0 until photoCount }
        val section = (starts.indices).last { starts[it] + it <= cell }
        val photo = cell - section - 1
        return photo.takeIf { it >= starts[section] && it < photoCount }
    }

    companion object {
        fun of(photos: PhotoList, zone: ZoneId): MonthSections {
            val months = ArrayList<YearMonth>()
            val starts = ArrayList<Int>()
            var monthBegins = Long.MAX_VALUE
            for (i in 0 until photos.size) {
                val takenAt = photos.takenAtMillis(i)
                if (takenAt < monthBegins) {
                    val month = YearMonth.from(Instant.ofEpochMilli(takenAt).atZone(zone))
                    monthBegins = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
                    months += month
                    starts += i
                }
            }
            return MonthSections(months, starts.toIntArray(), photos.size)
        }

        /** 시간순이 아닌 목록(사용자의 모음)은 나누지 않는다. */
        fun none(photos: PhotoList) = MonthSections(emptyList(), IntArray(0), photos.size)
    }
}

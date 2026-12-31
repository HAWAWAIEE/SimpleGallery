package io.github.hawawaiee.simplegallery.media

import androidx.collection.MutableLongIntMap

public data class Album(
    val id: Long,
    val name: String,
    val count: Int,
    val cover: PhotoId,
    val folder: AlbumFolder,
)

internal class AlbumInfo(val name: String, val folder: AlbumFolder)

/**
 * 기기 사진 전체의 변경 불가능한 스냅숏. 최신 사진이 먼저 온다.
 *
 * 사진마다 객체를 만들지 않고 열(column)별 원시 배열로 저장한다. 수만 장이어도 메모리가 작고,
 * 스크롤 중에 가비지가 생기지 않는다. 목록에 필요 없는 파일 이름 등은 [MediaLibrary.details]로 따로 읽는다.
 */
public class PhotoTable internal constructor(
    internal val ids: LongArray,
    internal val takenAt: LongArray,
    internal val albumIds: LongArray,
    albumInfo: Map<Long, AlbumInfo>,
) {
    private val rowOf = MutableLongIntMap(ids.size).also { map ->
        for (row in ids.indices) map[ids[row]] = row
    }

    public val all: PhotoList = PhotoList(this, IntArray(ids.size) { it })

    /** 가장 최근 사진이 있는 앨범부터. */
    public val albums: List<Album>

    init {
        val counts = LinkedHashMap<Long, Int>()
        val covers = HashMap<Long, Int>()
        for (row in albumIds.indices) {
            val album = albumIds[row]
            counts[album] = (counts[album] ?: 0) + 1
            if (album !in covers) covers[album] = row
        }
        albums = counts.map { (id, count) ->
            val info = albumInfo.getValue(id)
            Album(id, info.name, count, PhotoId(ids[covers.getValue(id)]), info.folder)
        }
    }

    public fun album(albumId: Long): PhotoList {
        val rows = IntArray(albumIds.count { it == albumId })
        var n = 0
        for (row in albumIds.indices) if (albumIds[row] == albumId) rows[n++] = row
        return PhotoList(this, rows)
    }

    /** [photoIds] 가운데 지금 기기에 있는 사진만, 주어진 순서대로. 지워진 사진은 자연히 빠진다. */
    public fun pick(photoIds: LongArray): PhotoList {
        val rows = IntArray(photoIds.size)
        var n = 0
        for (id in photoIds) {
            val row = rowOf.getOrDefault(id, -1)
            if (row >= 0) rows[n++] = row
        }
        return PhotoList(this, rows.copyOf(n))
    }

    internal fun sameAs(other: PhotoTable): Boolean = ids.contentEquals(other.ids) &&
        takenAt.contentEquals(other.takenAt) &&
        albums == other.albums &&
        albumIds.contentEquals(other.albumIds)

    internal companion object {
        val EMPTY = PhotoTable(LongArray(0), LongArray(0), LongArray(0), emptyMap())
    }
}

/** [PhotoTable]의 일부 행을 가리키는 가벼운 보기. */
public class PhotoList internal constructor(
    private val table: PhotoTable,
    private val rows: IntArray,
) {
    public val size: Int get() = rows.size

    public operator fun get(index: Int): PhotoId = PhotoId(table.ids[rows[index]])

    public fun takenAtMillis(index: Int): Long = table.takenAt[rows[index]]

    public fun indexOf(id: PhotoId): Int = rows.indexOfFirst { table.ids[it] == id.value }

    public fun toIdArray(): LongArray = LongArray(rows.size) { table.ids[rows[it]] }
}

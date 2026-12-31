package io.github.hawawaiee.simplegallery.media

import android.content.ContentResolver
import android.database.Cursor
import android.os.Bundle
import android.provider.MediaStore
import android.provider.MediaStore.Images.Media

private val tableColumns = arrayOf(
    Media._ID,
    Media.DATE_TAKEN,
    Media.DATE_MODIFIED,
    Media.BUCKET_ID,
    Media.BUCKET_DISPLAY_NAME,
    Media.VOLUME_NAME,
    Media.RELATIVE_PATH,
)

internal fun readPhotoTable(resolver: ContentResolver): PhotoTable =
    resolver.query(Media.EXTERNAL_CONTENT_URI, tableColumns, null, null, null)?.use(::buildPhotoTable)
        ?: PhotoTable.EMPTY

internal fun readTrash(resolver: ContentResolver): PhotoTable {
    val onlyTrashed = Bundle().apply { putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY) }
    return resolver.query(Media.EXTERNAL_CONTENT_URI, tableColumns, onlyTrashed, null)?.use(::buildPhotoTable)
        ?: PhotoTable.EMPTY
}

internal fun buildPhotoTable(cursor: Cursor): PhotoTable {
    val idColumn = cursor.getColumnIndexOrThrow(Media._ID)
    val takenColumn = cursor.getColumnIndexOrThrow(Media.DATE_TAKEN)
    val modifiedColumn = cursor.getColumnIndexOrThrow(Media.DATE_MODIFIED)
    val albumColumn = cursor.getColumnIndexOrThrow(Media.BUCKET_ID)
    val albumNameColumn = cursor.getColumnIndexOrThrow(Media.BUCKET_DISPLAY_NAME)
    val volumeColumn = cursor.getColumnIndexOrThrow(Media.VOLUME_NAME)
    val pathColumn = cursor.getColumnIndexOrThrow(Media.RELATIVE_PATH)

    val capacity = cursor.count
    val ids = LongArray(capacity)
    val takenAt = LongArray(capacity)
    val albumIds = LongArray(capacity)
    val albumInfo = HashMap<Long, AlbumInfo>()
    var n = 0
    while (n < capacity && cursor.moveToNext()) {
        ids[n] = cursor.getLong(idColumn)
        takenAt[n] = cursor.takenAt(takenColumn, modifiedColumn)
        val album = cursor.getLong(albumColumn)
        albumIds[n] = album
        if (album !in albumInfo) {
            albumInfo[album] = AlbumInfo(
                name = cursor.getString(albumNameColumn).orEmpty(),
                folder = AlbumFolder(cursor.getString(volumeColumn).orEmpty(), cursor.getString(pathColumn).orEmpty()),
            )
        }
        n++
    }

    val order = (0 until n).sortedWith(compareByDescending<Int> { takenAt[it] }.thenByDescending { ids[it] })
    return PhotoTable(
        ids = LongArray(n) { ids[order[it]] },
        takenAt = LongArray(n) { takenAt[order[it]] },
        albumIds = LongArray(n) { albumIds[order[it]] },
        albumInfo = albumInfo,
    )
}

internal fun readDetails(resolver: ContentResolver, id: PhotoId): PhotoDetails? {
    val projection = arrayOf(
        Media.DISPLAY_NAME,
        Media.RELATIVE_PATH,
        Media.SIZE,
        Media.WIDTH,
        Media.HEIGHT,
        Media.DATE_TAKEN,
        Media.DATE_MODIFIED,
        Media.MIME_TYPE,
    )
    return resolver.query(id.uri, projection, null, null, null)?.use { cursor ->
        if (!cursor.moveToFirst()) return null
        PhotoDetails(
            fileName = cursor.getString(0).orEmpty(),
            folder = cursor.getString(1).orEmpty(),
            sizeBytes = cursor.getLong(2),
            width = cursor.getInt(3),
            height = cursor.getInt(4),
            takenAtMillis = cursor.takenAt(5, 6),
            mimeType = cursor.getString(7).orEmpty(),
        )
    }
}

/** 촬영 시각이 없는 사진(내려받은 이미지, 스크린숏 등)은 수정 시각을 쓴다. DATE_MODIFIED만 초 단위다. */
private fun Cursor.takenAt(takenColumn: Int, modifiedColumn: Int): Long =
    if (isNull(takenColumn) || getLong(takenColumn) <= 0L) getLong(modifiedColumn) * 1_000 else getLong(takenColumn)

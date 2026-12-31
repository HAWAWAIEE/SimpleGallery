package io.github.hawawaiee.simplegallery.playlist

import androidx.room.withTransaction
import io.github.hawawaiee.simplegallery.infra.Infra
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

internal class RoomPlaylistStore(
    private val db: PlaylistDatabase,
    infra: Infra,
) : PlaylistStore {
    private val dao = db.dao()

    override val playlists: Flow<List<Playlist>> =
        dao.observeEntries().map(::group).flowOn(infra.io)

    override suspend fun create(name: String, photoIds: LongArray): Long = insert(name, photoIds)

    override suspend fun rename(id: Long, name: String) = dao.rename(id, name)

    override suspend fun delete(id: Long) = dao.delete(id)

    override suspend fun addPhotos(id: Long, photoIds: LongArray) = db.withTransaction {
        if (dao.exists(id)) dao.insertPhotos(photoIds.map { PlaylistPhotoRow(playlistId = id, photoId = it) })
    }

    override suspend fun removePhotos(id: Long, photoIds: LongArray) = db.withTransaction {
        photoIds.asIterable().chunked(SQL_VARIABLE_CHUNK) { it.toLongArray() }
            .forEach { dao.deletePhotos(id, it) }
    }

    override suspend fun saveRecentSelection(photoIds: LongArray): Long = db.withTransaction {
        dao.deleteRecentSelection()
        insert(null, photoIds)
    }

    private suspend fun insert(name: String?, photoIds: LongArray): Long = db.withTransaction {
        val id = dao.insert(PlaylistRow(name = name))
        dao.insertPhotos(photoIds.map { PlaylistPhotoRow(playlistId = id, photoId = it) })
        id
    }

    private companion object {
        /** SQLite 문장 하나에 넣을 수 있는 변수 개수에는 한도가 있다. */
        const val SQL_VARIABLE_CHUNK = 900
    }
}

/** 같은 묶음의 줄이 이어서 나온다는 쿼리의 정렬 순서를 이용한다. */
private fun group(entries: List<PlaylistEntry>): List<Playlist> = buildList {
    var start = 0
    while (start < entries.size) {
        val head = entries[start]
        var end = start
        while (end < entries.size && entries[end].id == head.id) end++
        val photoIds = if (head.photoId == null) LongArray(0) else LongArray(end - start) { entries[start + it].photoId!! }
        add(Playlist(head.id, head.name, photoIds))
        start = end
    }
}

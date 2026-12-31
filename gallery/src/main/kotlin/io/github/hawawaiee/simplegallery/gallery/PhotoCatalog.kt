package io.github.hawawaiee.simplegallery.gallery

import android.content.Context
import io.github.hawawaiee.simplegallery.infra.Infra
import io.github.hawawaiee.simplegallery.media.AlbumFolder
import io.github.hawawaiee.simplegallery.media.LibraryState
import io.github.hawawaiee.simplegallery.media.MediaLibrary
import io.github.hawawaiee.simplegallery.media.PhotoFiles
import io.github.hawawaiee.simplegallery.media.PhotoList
import io.github.hawawaiee.simplegallery.playlist.Playlist
import io.github.hawawaiee.simplegallery.playlist.PlaylistStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** 사진 목록이 어디에서 왔는지 가리키는 작은 열쇠. 화면 사이에는 사진 대신 이것만 오간다. */
public data class PhotoSource(val kind: Kind, val id: Long = 0) {
    public enum class Kind { ALL, ALBUM, PLAYLIST }
}

/** [PhotoSource]가 가리키는 목록의 현재 내용. */
public class PhotoCollection internal constructor(
    public val photos: PhotoList,
    /** 앨범이나 모음의 이름. 이름이 없으면 빈 문자열. */
    internal val title: String,
    /** 앨범이 놓인 폴더. 앨범이 아니면 null. */
    internal val folder: AlbumFolder? = null,
)

internal class PlaylistWithPhotos(val playlist: Playlist, val photos: PhotoList)

/**
 * 갤러리 기능의 Facade. 기기 사진과 사용자의 모음을 합쳐 화면이 바로 쓸 수 있는 목록으로 내놓는다.
 *
 * 저장된 모음은 여기서 항상 현재 기기의 사진과 맞춰지므로 지워진 사진이 장수나 재생 목록에 남지 않는다.
 */
public class PhotoCatalog(
    context: Context,
    internal val library: MediaLibrary,
    internal val files: PhotoFiles,
    internal val playlistStore: PlaylistStore,
    private val infra: Infra,
) {
    internal val gridDensity = GridDensityStore(context, infra)

    /** 아직 불러오는 중이거나 권한이 없으면 null. */
    public fun collection(source: PhotoSource): Flow<PhotoCollection?> = when (source.kind) {
        PhotoSource.Kind.ALL -> library.state.map { it.ready?.let { r -> PhotoCollection(r.photos.all, "") } }
        PhotoSource.Kind.ALBUM -> library.state.map {
            it.ready?.photos?.let { table ->
                val album = table.albums.firstOrNull { album -> album.id == source.id }
                PhotoCollection(table.album(source.id), album?.name.orEmpty(), album?.folder)
            }
        }
        PhotoSource.Kind.PLAYLIST -> combine(library.state, playlistStore.playlists) { state, lists ->
            state.ready?.photos?.let { table ->
                val playlist = lists.firstOrNull { it.id == source.id }
                PhotoCollection(table.pick(playlist?.photoIds ?: LongArray(0)), playlist?.name.orEmpty())
            }
        }
    }.flowOn(infra.compute)

    /** 화면이 닫혀도 끝까지 해야 하는 저장. */
    internal fun launch(block: suspend () -> Unit) {
        infra.appScope.launch { block() }
    }

    internal val playlists: Flow<List<PlaylistWithPhotos>?> =
        combine(library.state, playlistStore.playlists) { state, lists ->
            state.ready?.photos?.let { table -> lists.map { PlaylistWithPhotos(it, table.pick(it.photoIds)) } }
        }.flowOn(infra.compute)
}

internal val LibraryState.ready: LibraryState.Ready? get() = this as? LibraryState.Ready

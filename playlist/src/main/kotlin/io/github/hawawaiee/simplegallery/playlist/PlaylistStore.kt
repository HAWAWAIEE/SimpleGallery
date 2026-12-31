package io.github.hawawaiee.simplegallery.playlist

import android.content.Context
import io.github.hawawaiee.simplegallery.infra.Infra
import kotlinx.coroutines.flow.Flow

/**
 * 슬라이드쇼로 돌리려고 사용자가 고른 사진 묶음. [photoIds]는 담은 순서다.
 *
 * 기기에서 지워진 사진의 id가 남아 있을 수 있다. 보여줄 때는 미디어 라이브러리와 맞춰 본다.
 */
public class Playlist(
    public val id: Long,
    /** null이면 이름 없는 "최근 선택"이다. */
    public val name: String?,
    public val photoIds: LongArray,
)

/** 사진 묶음 저장소의 유일한 창구. */
public interface PlaylistStore {
    /** 최근 선택이 있으면 맨 앞, 나머지는 최근에 만든 순서. */
    public val playlists: Flow<List<Playlist>>

    public suspend fun create(name: String, photoIds: LongArray): Long

    public suspend fun rename(id: Long, name: String)

    public suspend fun delete(id: Long)

    /** 이미 들어 있는 사진은 건너뛴다. */
    public suspend fun addPhotos(id: Long, photoIds: LongArray)

    public suspend fun removePhotos(id: Long, photoIds: LongArray)

    /**
     * 이름을 붙이지 않고 바로 재생할 선택을 저장한다. 이전 최근 선택은 대체된다.
     *
     * 수천 장의 선택을 화면 사이에 직접 넘기면 시스템 한도를 넘어 앱이 죽는다. 그래서 저장한 뒤 id만 넘긴다.
     */
    public suspend fun saveRecentSelection(photoIds: LongArray): Long

    public companion object {
        public fun create(context: Context, infra: Infra): PlaylistStore =
            RoomPlaylistStore(PlaylistDatabase.open(context.applicationContext), infra)
    }
}

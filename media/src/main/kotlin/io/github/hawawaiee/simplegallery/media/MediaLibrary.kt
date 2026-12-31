package io.github.hawawaiee.simplegallery.media

import android.content.Context
import io.github.hawawaiee.simplegallery.infra.Infra
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

public sealed interface LibraryState {
    public data object Loading : LibraryState

    public data object NoAccess : LibraryState

    public class Ready(public val photos: PhotoTable, public val access: MediaAccess) : LibraryState
}

public data class PhotoDetails(
    val fileName: String,
    val folder: String,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val takenAtMillis: Long,
    val mimeType: String,
)

/** 기기 사진을 읽는 유일한 창구. 파일을 바꾸는 일은 [PhotoFiles]가 맡는다. */
public interface MediaLibrary {
    /** 사진이 추가되거나 지워지면 스스로 갱신된다. */
    public val state: StateFlow<LibraryState>

    /** 휴지통에 있는 사진. 보는 동안 스스로 갱신된다. */
    public val trash: Flow<PhotoTable>

    /** 권한이 바뀌었을 수 있을 때 부른다. 여러 번 불러도 안전하다. */
    public fun refresh()

    public suspend fun details(id: PhotoId): PhotoDetails?

    public companion object {
        public fun create(context: Context, infra: Infra): MediaLibrary =
            MediaStoreLibrary(context.applicationContext, infra)
    }
}

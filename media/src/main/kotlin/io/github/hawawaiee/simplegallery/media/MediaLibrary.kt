package io.github.hawawaiee.simplegallery.media

import android.content.Context
import android.content.IntentSender
import io.github.hawawaiee.simplegallery.infra.Infra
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

/** 기기 사진에 대한 유일한 창구. 다른 모듈은 MediaStore를 직접 다루지 않는다. */
public interface MediaLibrary {
    /** 사진이 추가되거나 지워지면 스스로 갱신된다. */
    public val state: StateFlow<LibraryState>

    /** 권한이 바뀌었을 수 있을 때 부른다. 여러 번 불러도 안전하다. */
    public fun refresh()

    public suspend fun details(id: PhotoId): PhotoDetails?

    /** 사진을 휴지통으로 옮겨도 되는지 묻는 시스템 확인 창. 실제 이동은 사용자가 허락하면 시스템이 한다. */
    public fun trashRequest(photoIds: LongArray): IntentSender

    public companion object {
        /** 시스템 확인 창 하나로 옮길 수 있는 최대 장수. */
        public const val MAX_TRASH_BATCH: Int = 2_000

        public fun create(context: Context, infra: Infra): MediaLibrary =
            MediaStoreLibrary(context.applicationContext, infra)
    }
}

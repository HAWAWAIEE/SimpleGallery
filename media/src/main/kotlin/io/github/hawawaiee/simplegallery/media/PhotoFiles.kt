package io.github.hawawaiee.simplegallery.media

import android.content.Context
import android.content.IntentSender
import io.github.hawawaiee.simplegallery.infra.Infra
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

public enum class FileWorkKind { MOVE, COPY }

/** 진행 중인 이동이나 복사. */
public data class FileWork(val kind: FileWorkKind, val done: Int, val total: Int)

/** 끝난 이동이나 복사. 일부가 실패해도 나머지는 끝까지 처리한다. */
public data class FileWorkResult(val kind: FileWorkKind, val succeeded: Int, val failed: Int, val cancelled: Boolean)

/**
 * 기기의 사진 파일을 바꾸는 유일한 창구.
 *
 * 다른 앱이 만든 사진을 바꾸려면 시스템이 사용자에게 직접 확인받아야 한다. `~Request`가 그 확인 창이며,
 * 한 번에 [MAX_BATCH]장까지 물을 수 있다.
 */
public interface PhotoFiles {
    public val work: StateFlow<FileWork?>

    /** 끝난 작업마다 한 번씩 나온다. */
    public val results: Flow<FileWorkResult>

    /** 옮기기 전에 받아야 하는 확인. */
    public fun writeRequest(photoIds: LongArray): IntentSender

    /** 사용자가 허락하면 시스템이 휴지통으로 옮긴다. 30일 뒤 시스템이 지운다. */
    public fun trashRequest(photoIds: LongArray): IntentSender

    public fun restoreRequest(photoIds: LongArray): IntentSender

    /** 되돌릴 수 없다. */
    public fun deleteRequest(photoIds: LongArray): IntentSender

    /** 사진의 id는 그대로여서 모음에 담긴 사진도 유지된다. [writeRequest]로 허락받은 뒤에 부른다. */
    public fun move(photoIds: LongArray, to: AlbumFolder)

    public fun copy(photoIds: LongArray, to: AlbumFolder)

    /** 지금 처리 중인 한 장까지만 마치고 멈춘다. */
    public fun cancel()

    public companion object {
        public const val MAX_BATCH: Int = 2_000

        public fun create(context: Context, infra: Infra): PhotoFiles =
            MediaStoreFiles(context.applicationContext, infra)
    }
}

package io.github.hawawaiee.simplegallery.media

import android.content.Context
import android.content.IntentSender
import android.database.ContentObserver
import android.provider.MediaStore
import android.provider.MediaStore.Images.Media
import io.github.hawawaiee.simplegallery.infra.Infra
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class MediaStoreLibrary(
    private val context: Context,
    private val infra: Infra,
) : MediaLibrary {
    private val resolver = context.contentResolver
    private val _state = MutableStateFlow<LibraryState>(LibraryState.Loading)
    override val state: StateFlow<LibraryState> = _state

    /** 갱신 요청이 몰려도 진행 중인 것 다음에 한 번만 더 읽는다. */
    private val refreshRequests = Channel<Unit>(Channel.CONFLATED)

    init {
        resolver.registerContentObserver(
            Media.EXTERNAL_CONTENT_URI,
            true,
            object : ContentObserver(null) {
                override fun onChange(selfChange: Boolean) = refresh()
            },
        )
        infra.appScope.launch {
            for (request in refreshRequests) {
                reload()
                delay(REFRESH_GAP_MILLIS)
            }
        }
        refresh()
    }

    override fun refresh() {
        refreshRequests.trySend(Unit)
    }

    private suspend fun reload() {
        val access = MediaAccess.current(context)
        if (access == MediaAccess.NONE) {
            _state.value = LibraryState.NoAccess
            return
        }
        try {
            val fresh = withContext(infra.io) { readPhotoTable(resolver) }
            val shown = _state.value as? LibraryState.Ready
            // 바뀐 것이 없으면 그대로 둬서 화면을 다시 그리지 않는다.
            if (shown == null || shown.access != access || !shown.photos.sameAs(fresh)) {
                _state.value = LibraryState.Ready(fresh, access)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            infra.log.error("media", "사진 목록을 읽지 못함", e)
            // 이미 보여주던 목록이 있으면 유지한다. 처음부터 실패했다면 무한 로딩 대신 빈 목록을 보여준다.
            if (_state.value !is LibraryState.Ready) _state.value = LibraryState.Ready(PhotoTable.EMPTY, access)
        }
    }

    override suspend fun details(id: PhotoId): PhotoDetails? = withContext(infra.io) {
        try {
            readDetails(resolver, id)
        } catch (e: SecurityException) {
            infra.log.error("media", "사진 정보를 읽지 못함", e)
            null
        }
    }

    override fun trashRequest(photoIds: LongArray): IntentSender =
        MediaStore.createTrashRequest(resolver, photoIds.map { PhotoId(it).uri }, true).intentSender

    private companion object {
        const val REFRESH_GAP_MILLIS = 500L
    }
}

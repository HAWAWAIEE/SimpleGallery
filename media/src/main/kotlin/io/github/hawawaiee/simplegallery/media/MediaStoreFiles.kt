package io.github.hawawaiee.simplegallery.media

import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.provider.MediaStore
import android.provider.MediaStore.Images.Media
import io.github.hawawaiee.simplegallery.infra.Infra
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

internal class MediaStoreFiles(private val context: Context, private val infra: Infra) : PhotoFiles {
    private val resolver = context.contentResolver
    private val _work = MutableStateFlow<FileWork?>(null)
    override val work: StateFlow<FileWork?> = _work
    private val _results = Channel<FileWorkResult>(Channel.UNLIMITED)
    override val results: Flow<FileWorkResult> = _results.receiveAsFlow()
    private var job: Job? = null

    override fun writeRequest(photoIds: LongArray) = MediaStore.createWriteRequest(resolver, photoIds.uris()).sender

    override fun trashRequest(photoIds: LongArray) =
        MediaStore.createTrashRequest(resolver, photoIds.uris(), true).sender

    override fun restoreRequest(photoIds: LongArray) =
        MediaStore.createTrashRequest(resolver, photoIds.uris(), false).sender

    override fun deleteRequest(photoIds: LongArray) = MediaStore.createDeleteRequest(resolver, photoIds.uris()).sender

    override fun move(photoIds: LongArray, to: AlbumFolder) =
        start(FileWorkKind.MOVE, photoIds) { moveOne(it, to) }

    override fun copy(photoIds: LongArray, to: AlbumFolder) =
        start(FileWorkKind.COPY, photoIds) { copyOne(it, to) }

    override fun cancel() {
        job?.cancel()
    }

    /** 화면을 떠나도 끝까지 진행되도록 앱 수명의 스코프에서 한 장씩 처리한다. 작업은 요청한 순서대로 하나씩 돈다. */
    private fun start(kind: FileWorkKind, photoIds: LongArray, action: suspend (PhotoId) -> Unit) {
        val previous = job
        job = infra.appScope.launch {
            previous?.join()
            var succeeded = 0
            var failed = 0
            var cancelled = false
            try {
                photoIds.forEachIndexed { done, id ->
                    _work.value = FileWork(kind, done, photoIds.size)
                    try {
                        withContext(infra.io) { action(PhotoId(id)) }
                        succeeded++
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // 한 장의 실패(지워진 파일, 가득 찬 저장 공간 등)가 나머지를 막지 않게 한다.
                        infra.log.error("media", "$kind 실패: $id", e)
                        failed++
                    }
                }
            } catch (_: CancellationException) {
                cancelled = true
            } finally {
                _work.value = null
                _results.trySend(FileWorkResult(kind, succeeded, failed, cancelled))
            }
        }
    }

    private fun moveOne(id: PhotoId, to: AlbumFolder) {
        val volume = resolver.query(id.uri, arrayOf(Media.VOLUME_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
            ?: throw IOException("사진이 없음")
        // 폴더만 바꾸는 이동은 같은 저장 공간 안에서만 된다.
        if (volume != to.volume) throw IOException("다른 저장 공간으로는 옮길 수 없음: $volume -> ${to.volume}")
        val changed = resolver.update(id.uri, ContentValues().apply { put(Media.RELATIVE_PATH, to.path) }, null, null)
        if (changed != 1) throw IOException("옮긴 파일 수가 $changed")
    }

    private suspend fun copyOne(id: PhotoId, to: AlbumFolder) {
        val source = resolver.query(id.uri, arrayOf(Media.DISPLAY_NAME, Media.MIME_TYPE), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) to it.getString(1) else null }
            ?: throw IOException("사진이 없음")
        val target = resolver.insert(
            Media.getContentUri(to.volume),
            ContentValues().apply {
                put(Media.DISPLAY_NAME, source.first)
                put(Media.MIME_TYPE, source.second)
                put(Media.RELATIVE_PATH, to.path)
                // 다 쓸 때까지 다른 앱과 갤러리 목록에 보이지 않는다.
                put(Media.IS_PENDING, 1)
            },
        ) ?: throw IOException("새 파일을 만들 수 없음")
        var complete = false
        try {
            val input = resolver.openInputStream(id.original()) ?: throw IOException("사진을 열 수 없음")
            input.use {
                val output = resolver.openOutputStream(target) ?: throw IOException("새 파일에 쓸 수 없음")
                output.use { input.copyTo(output) }
            }
            currentCoroutineContext().ensureActive()
            resolver.update(target, ContentValues().apply { put(Media.IS_PENDING, 0) }, null, null)
            complete = true
        } finally {
            if (!complete) resolver.delete(target, null, null)
        }
    }

    /** 위치 권한이 없으면 시스템이 촬영 위치를 지운 사본을 준다. 권한이 있을 때는 원본 그대로를 요청한다. */
    private fun PhotoId.original(): Uri =
        if (MediaAccess.canReadLocation(context)) MediaStore.setRequireOriginal(uri) else uri

    private fun LongArray.uris(): List<Uri> = map { PhotoId(it).uri }

    private val PendingIntent.sender: IntentSender get() = intentSender
}

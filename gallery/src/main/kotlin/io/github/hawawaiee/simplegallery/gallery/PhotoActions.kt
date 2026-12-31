package io.github.hawawaiee.simplegallery.gallery

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.hawawaiee.simplegallery.media.AlbumFolder
import io.github.hawawaiee.simplegallery.media.MediaAccess
import io.github.hawawaiee.simplegallery.media.PhotoFiles
import io.github.hawawaiee.simplegallery.media.PhotoId

/** 시스템 확인 창의 답을 기다리는 일. ViewModel이라 확인 창이 떠 있는 동안 화면을 돌려도 유지된다. */
internal class PendingPhotoAction : ViewModel() {
    private var next: (() -> Unit)? = null

    fun hold(action: () -> Unit) {
        next = action
    }

    fun proceed() {
        val action = next
        next = null
        action?.invoke()
    }

    fun drop() {
        next = null
    }
}

/**
 * 고른 사진에 할 수 있는 파일 작업. 목록, 크게 보기, 휴지통이 같은 순서(한도 확인, 권한, 시스템 확인, 실행)를 쓴다.
 *
 * 각 함수의 `onDone`은 사용자가 확인한 뒤에만 불린다.
 */
internal class PhotoActions(
    private val context: Context,
    private val files: PhotoFiles,
    private val pending: PendingPhotoAction,
    private val confirm: ManagedActivityResultLauncher<IntentSenderRequest, ActivityResult>,
    private val askLocation: ManagedActivityResultLauncher<String, Boolean>,
) {
    fun move(ids: LongArray, to: AlbumFolder, onDone: () -> Unit) = withLocationAccess {
        confirmed(ids, files::writeRequest) {
            files.move(ids, to)
            onDone()
        }
    }

    fun copy(ids: LongArray, to: AlbumFolder, onDone: () -> Unit) = withLocationAccess {
        files.copy(ids, to)
        onDone()
    }

    fun trash(ids: LongArray, onDone: () -> Unit) = confirmed(ids, files::trashRequest, onDone)

    fun restore(ids: LongArray, onDone: () -> Unit) = confirmed(ids, files::restoreRequest, onDone)

    fun deleteForever(ids: LongArray, onDone: () -> Unit) = confirmed(ids, files::deleteRequest, onDone)

    fun share(ids: LongArray) {
        if (!withinLimit(ids, MAX_SHARE)) return
        val uris = ids.mapTo(ArrayList<Uri>(ids.size)) { PhotoId(it).uri }
        val send = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        }
        send.setType("image/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, null))
    }

    private fun confirmed(ids: LongArray, request: (LongArray) -> IntentSender, action: () -> Unit) {
        if (ids.isEmpty() || !withinLimit(ids, PhotoFiles.MAX_BATCH)) return
        pending.hold(action)
        confirm.launch(IntentSenderRequest.Builder(request(ids)).build())
    }

    /** 위치 권한을 거절해도 작업은 계속한다. 복사본에 촬영 위치가 빠질 뿐이다. */
    private fun withLocationAccess(action: () -> Unit) {
        if (MediaAccess.canReadLocation(context)) {
            action()
        } else {
            pending.hold(action)
            askLocation.launch(MediaAccess.LOCATION_PERMISSION)
        }
    }

    private fun withinLimit(ids: LongArray, limit: Int): Boolean {
        if (ids.size <= limit) return true
        Toast.makeText(context, context.getString(R.string.too_many, limit), Toast.LENGTH_LONG).show()
        return false
    }

    private companion object {
        /** 한 번에 넘길 수 있는 데이터 크기에 시스템 한도가 있다. */
        const val MAX_SHARE = 500
    }
}

@Composable
internal fun rememberPhotoActions(catalog: PhotoCatalog): PhotoActions {
    val context = LocalContext.current
    val pending = viewModel<PendingPhotoAction>()
    val confirm = rememberLauncherForActivityResult(StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) pending.proceed() else pending.drop()
    }
    val askLocation = rememberLauncherForActivityResult(RequestPermission()) { pending.proceed() }
    return remember(context, catalog) { PhotoActions(context, catalog.files, pending, confirm, askLocation) }
}

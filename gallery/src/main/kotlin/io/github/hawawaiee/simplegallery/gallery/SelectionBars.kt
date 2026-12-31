package io.github.hawawaiee.simplegallery.gallery

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.hawawaiee.simplegallery.media.AlbumFolder
import io.github.hawawaiee.simplegallery.media.PhotoList
import io.github.hawawaiee.simplegallery.ui.ActionIcon
import io.github.hawawaiee.simplegallery.ui.LabeledAction
import io.github.hawawaiee.simplegallery.ui.MenuEntry
import io.github.hawawaiee.simplegallery.ui.OverflowMenu
import kotlinx.coroutines.launch
import io.github.hawawaiee.simplegallery.ui.R as UiR

/** 고르는 중의 위쪽 막대: 전체 선택, 고른 장수, 끝내기. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SelectionTopBar(photos: PhotoList, selection: Selection) {
    val all = photos.size > 0 && selection.size == photos.size
    TopAppBar(
        navigationIcon = {
            ActionIcon(
                if (all) UiR.drawable.ic_check_circle else UiR.drawable.ic_circle,
                stringResource(if (all) R.string.select_none else R.string.select_all),
                { selection.toggleAll(photos, 0 until photos.size) },
            )
        },
        title = {
            Text(
                if (selection.size == 0) {
                    stringResource(R.string.nothing_selected)
                } else {
                    stringResource(R.string.selected_count, selection.size)
                },
            )
        },
        actions = { ActionIcon(UiR.drawable.ic_close, stringResource(R.string.clear_selection), selection::clear) },
    )
}

/** 고르는 중의 아래쪽 막대. 엄지가 닿는 곳에 동작을 이름과 함께 늘어놓는다. */
@Composable
internal fun SelectionBar(content: @Composable RowScope.() -> Unit) {
    Surface(tonalElevation = 3.dp) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp),
            content = content,
        )
    }
}

/** 사진 목록에서 고른 사진에 할 수 있는 모든 동작. */
@Composable
internal fun PhotoSelectionBar(
    source: PhotoSource,
    folder: AlbumFolder?,
    photos: PhotoList,
    selection: Selection,
    catalog: PhotoCatalog,
    navigator: GalleryNavigator,
) {
    val scope = rememberCoroutineScope()
    val actions = rememberPhotoActions(catalog)
    var sheet by rememberSaveable { mutableStateOf<PhotoSheet?>(null) }
    val enabled = selection.size > 0
    val inPlaylist = source.kind == PhotoSource.Kind.PLAYLIST

    fun play(random: Boolean) {
        val ids = selection.idsIn(photos)
        scope.launch {
            val id = catalog.playlistStore.saveRecentSelection(ids)
            navigator.playSlideshow(PhotoSource(PhotoSource.Kind.PLAYLIST, id), random)
        }
    }

    fun trash() = actions.trash(selection.idsIn(photos), selection::clear)

    SelectionBar {
        LabeledAction(
            UiR.drawable.ic_shuffle,
            stringResource(R.string.play_random),
            { play(random = true) },
            Modifier.weight(1f),
            enabled,
        )
        LabeledAction(
            UiR.drawable.ic_add,
            stringResource(R.string.add_to_playlist),
            { sheet = PhotoSheet.PLAYLIST },
            Modifier.weight(1f),
            enabled,
        )
        LabeledAction(
            UiR.drawable.ic_share,
            stringResource(R.string.share),
            { actions.share(selection.idsIn(photos)) },
            Modifier.weight(1f),
            enabled,
        )
        // 모음 안에서는 파일을 지우는 것과 헷갈리지 않게 '빼기'를 앞에 둔다.
        if (inPlaylist) {
            LabeledAction(
                UiR.drawable.ic_remove,
                stringResource(R.string.remove_from_playlist),
                {
                    val ids = selection.idsIn(photos)
                    selection.clear()
                    scope.launch { catalog.playlistStore.removePhotos(source.id, ids) }
                },
                Modifier.weight(1f),
                enabled,
            )
        } else {
            LabeledAction(UiR.drawable.ic_delete, stringResource(R.string.delete), ::trash, Modifier.weight(1f), enabled)
        }
        val more = buildList {
            add(MenuEntry(stringResource(R.string.move_to_album)) { sheet = PhotoSheet.MOVE })
            add(MenuEntry(stringResource(R.string.copy_to_album)) { sheet = PhotoSheet.COPY })
            add(MenuEntry(stringResource(R.string.play_in_order)) { play(random = false) })
            if (inPlaylist) add(MenuEntry(stringResource(R.string.delete), onClick = ::trash))
        }
        OverflowMenu(more, Modifier.weight(1f)) { open ->
            LabeledAction(UiR.drawable.ic_more, stringResource(R.string.more), open, Modifier.fillMaxWidth(), enabled)
        }
    }
    sheet?.let {
        PhotoSheetHost(it, { selection.idsIn(photos) }, folder, catalog, actions, selection::clear) { sheet = null }
    }
}

/** 사진을 어디에 넣을지 고르는 창의 종류. */
internal enum class PhotoSheet { PLAYLIST, MOVE, COPY }

/** 목록과 크게 보기가 함께 쓰는 '어디에 넣을까' 창. [onDone]은 실제로 실행했을 때만 불린다. */
@Composable
internal fun PhotoSheetHost(
    sheet: PhotoSheet,
    photoIds: () -> LongArray,
    currentFolder: AlbumFolder?,
    catalog: PhotoCatalog,
    actions: PhotoActions,
    onDone: () -> Unit,
    onClose: () -> Unit,
) {
    // 창이 닫혀도 저장이 끊기지 않도록 앱 수명으로 실행한다.
    fun save(block: suspend (LongArray) -> Unit) {
        val ids = photoIds()
        catalog.launch { block(ids) }
        onClose()
        onDone()
    }
    when (sheet) {
        PhotoSheet.PLAYLIST -> AddToPlaylistDialog(
            catalog,
            onPick = { id -> save { catalog.playlistStore.addPhotos(id, it) } },
            onCreate = { name -> save { catalog.playlistStore.create(name, it) } },
            onDismiss = onClose,
        )
        PhotoSheet.MOVE -> AlbumPicker(
            stringResource(R.string.move_to_album),
            catalog,
            currentFolder,
            onPick = { folder ->
                actions.move(photoIds(), folder, onDone)
                onClose()
            },
            onDismiss = onClose,
        )
        PhotoSheet.COPY -> AlbumPicker(
            stringResource(R.string.copy_to_album),
            catalog,
            currentFolder,
            onPick = { folder ->
                actions.copy(photoIds(), folder, onDone)
                onClose()
            },
            onDismiss = onClose,
        )
    }
}

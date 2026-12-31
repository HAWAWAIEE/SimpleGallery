package io.github.hawawaiee.simplegallery.gallery

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.hawawaiee.simplegallery.media.MediaAccess
import io.github.hawawaiee.simplegallery.ui.ActionIcon
import io.github.hawawaiee.simplegallery.ui.LabeledAction
import io.github.hawawaiee.simplegallery.ui.Notice
import io.github.hawawaiee.simplegallery.ui.R as UiR

/** 지운 사진을 되살리거나 완전히 지우는 화면. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun TrashScreen(catalog: PhotoCatalog, navigator: GalleryNavigator) {
    val table by catalog.library.trash.collectAsStateWithLifecycle(initialValue = null)
    val density by catalog.gridDensity.density.collectAsStateWithLifecycle(initialValue = GridDensity.MEDIUM)
    val photos = table?.all
    val selection = viewModel<Selection>(key = "selection-trash")
    val actions = rememberPhotoActions(catalog)
    val context = LocalContext.current
    var confirming by remember { mutableStateOf<LongArray?>(null) }

    fun deleteForever(ids: LongArray) {
        // 보통은 시스템이 한 번 더 묻는다. 확인 창을 생략하도록 설정했다면 되돌릴 수 없는 일이므로 앱이 직접 묻는다.
        if (MediaAccess.canSkipConfirmation(context)) confirming = ids else actions.deleteForever(ids, selection::clear)
    }

    BackHandler(selection.active) { selection.clear() }

    Scaffold(
        topBar = {
            if (selection.active && photos != null) {
                SelectionTopBar(photos, selection)
            } else {
                TopAppBar(
                    title = { Text(stringResource(R.string.trash)) },
                    navigationIcon = {
                        ActionIcon(UiR.drawable.ic_back, stringResource(UiR.string.ui_back), navigator::back)
                    },
                    actions = {
                        if (photos != null && photos.size > 0) {
                            TextButton({ deleteForever(photos.toIdArray()) }) { Text(stringResource(R.string.trash_clear)) }
                        }
                    },
                )
            }
        },
        bottomBar = {
            if (selection.active && photos != null) {
                val enabled = selection.size > 0
                SelectionBar {
                    LabeledAction(
                        UiR.drawable.ic_restore,
                        stringResource(R.string.restore),
                        { actions.restore(selection.idsIn(photos), selection::clear) },
                        Modifier.weight(1f),
                        enabled,
                    )
                    LabeledAction(
                        UiR.drawable.ic_delete,
                        stringResource(R.string.delete_forever),
                        { deleteForever(selection.idsIn(photos)) },
                        Modifier.weight(1f),
                        enabled,
                    )
                }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            when {
                photos == null -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
                photos.size == 0 -> Notice(stringResource(R.string.trash_empty))
                else -> {
                    Text(
                        stringResource(R.string.trash_note),
                        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    PhotoGrid(
                        photos,
                        selection,
                        byDate = false,
                        density,
                        catalog.gridDensity::set,
                        onOpen = selection::toggle,
                    )
                }
            }
        }
    }

    confirming?.let { ids ->
        AlertDialog(
            onDismissRequest = { confirming = null },
            title = { Text(stringResource(R.string.delete_forever_title, ids.size)) },
            text = { Text(stringResource(R.string.delete_forever_body)) },
            confirmButton = {
                TextButton({
                    confirming = null
                    actions.deleteForever(ids, selection::clear)
                }) { Text(stringResource(R.string.delete_forever)) }
            },
            dismissButton = { TextButton({ confirming = null }) { Text(stringResource(UiR.string.ui_cancel)) } },
        )
    }
}

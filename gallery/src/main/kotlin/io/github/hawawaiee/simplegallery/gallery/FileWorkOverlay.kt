package io.github.hawawaiee.simplegallery.gallery

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.hawawaiee.simplegallery.media.FileWorkKind
import io.github.hawawaiee.simplegallery.media.FileWorkResult
import io.github.hawawaiee.simplegallery.ui.R as UiR

/** 어느 화면에 있든 이동과 복사의 진행 상황과 결과를 보여준다. 앱의 맨 위에 한 번만 둔다. */
@Composable
public fun FileWorkOverlay(catalog: PhotoCatalog) {
    val context = LocalContext.current
    LaunchedEffect(catalog) {
        catalog.files.results.collect { Toast.makeText(context, context.describe(it), Toast.LENGTH_SHORT).show() }
    }
    val current by catalog.files.work.collectAsStateWithLifecycle()
    val work = current ?: return
    AlertDialog(
        onDismissRequest = {},
        title = {
            Text(stringResource(if (work.kind == FileWorkKind.MOVE) R.string.moving else R.string.copying))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                LinearProgressIndicator({ work.done / work.total.toFloat() }, Modifier.fillMaxWidth())
                Text(stringResource(R.string.progress, work.done, work.total))
            }
        },
        confirmButton = { TextButton(catalog.files::cancel) { Text(stringResource(UiR.string.ui_cancel)) } },
    )
}

private fun Context.describe(result: FileWorkResult): String {
    val move = result.kind == FileWorkKind.MOVE
    val lines = mutableListOf<String>()
    if (result.succeeded > 0 || result.failed == 0) {
        lines += getString(if (move) R.string.moved else R.string.copied, result.succeeded)
    }
    if (result.failed > 0) lines += getString(if (move) R.string.move_failed else R.string.copy_failed, result.failed)
    return lines.joinToString("\n")
}

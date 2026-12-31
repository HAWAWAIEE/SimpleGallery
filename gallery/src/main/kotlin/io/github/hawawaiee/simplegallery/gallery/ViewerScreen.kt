package io.github.hawawaiee.simplegallery.gallery

import android.content.Context
import android.content.Intent
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.hawawaiee.simplegallery.media.MediaLibrary
import io.github.hawawaiee.simplegallery.media.PhotoDetails
import io.github.hawawaiee.simplegallery.media.PhotoId
import io.github.hawawaiee.simplegallery.media.PhotoList
import io.github.hawawaiee.simplegallery.ui.ActionIcon
import io.github.hawawaiee.simplegallery.ui.PhotoFull
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import io.github.hawawaiee.simplegallery.ui.R as UiR

/** 사진 한 장을 크게 보는 화면. 옆으로 밀면 같은 목록의 다음 사진으로 넘어간다. */
@Composable
public fun ViewerScreen(
    source: PhotoSource,
    initialPhoto: PhotoId,
    catalog: PhotoCatalog,
    navigator: GalleryNavigator,
) {
    val collection by remember(source) { catalog.collection(source) }.collectAsStateWithLifecycle(initialValue = null)
    val photos = collection?.photos
    Surface(Modifier.fillMaxSize(), color = Color.Black, contentColor = Color.White) {
        when {
            photos == null -> Box(contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White) }
            // 마지막 사진까지 지웠다면 볼 것이 없으므로 돌아간다.
            photos.size == 0 -> LaunchedEffect(Unit) { navigator.back() }
            else -> Viewer(photos, initialPhoto, catalog, navigator)
        }
    }
}

@Composable
private fun Viewer(photos: PhotoList, initialPhoto: PhotoId, catalog: PhotoCatalog, navigator: GalleryNavigator) {
    val pager = rememberPagerState(photos.indexOf(initialPhoto).coerceAtLeast(0)) { photos.size }
    var chromeVisible by rememberSaveable { mutableStateOf(true) }
    var zoomed by remember { mutableStateOf(false) }
    val current = photos[pager.currentPage.coerceIn(0, photos.size - 1)]

    Box(Modifier.fillMaxSize()) {
        HorizontalPager(
            pager,
            key = { photos[it].value },
            userScrollEnabled = !zoomed,
            pageSpacing = 16.dp,
            beyondViewportPageCount = 1,
        ) { page ->
            val zoom = remember { ZoomState() }
            val settled = pager.settledPage == page
            LaunchedEffect(settled) { if (!settled) zoom.reset() }
            if (settled) LaunchedEffect(zoom.zoomed) { zoomed = zoom.zoomed }
            Box(Modifier.fillMaxSize().zoomable(zoom, onTap = { chromeVisible = !chromeVisible })) {
                PhotoFull(photos[page], stringResource(R.string.photo), sharp = zoom.zoomed, Modifier.fillMaxSize())
            }
        }
        AnimatedVisibility(chromeVisible, enter = fadeIn(), exit = fadeOut()) {
            ViewerChrome(current, catalog, navigator::back)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ViewerChrome(photo: PhotoId, catalog: PhotoCatalog, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var adding by rememberSaveable { mutableStateOf(false) }
    var showingDetails by rememberSaveable { mutableStateOf(false) }
    val trash = rememberLauncherForActivityResult(StartIntentSenderForResult()) {}
    val scrim = Color.Black.copy(alpha = 0.45f)

    Box(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().background(scrim)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(4.dp),
        ) {
            ActionIcon(UiR.drawable.ic_back, stringResource(UiR.string.ui_back), onBack)
        }
        Row(
            Modifier.fillMaxWidth().align(Alignment.BottomCenter).background(scrim)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .padding(8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            ActionIcon(UiR.drawable.ic_share, stringResource(R.string.share), { context.share(photo) })
            ActionIcon(UiR.drawable.ic_add, stringResource(R.string.add_to_playlist), { adding = true })
            ActionIcon(UiR.drawable.ic_info, stringResource(R.string.details), { showingDetails = true })
            ActionIcon(
                UiR.drawable.ic_delete,
                stringResource(R.string.move_to_trash),
                {
                    val request = catalog.library.trashRequest(longArrayOf(photo.value))
                    trash.launch(IntentSenderRequest.Builder(request).build())
                },
            )
        }
    }
    if (adding) {
        AddToPlaylistDialog(
            catalog,
            onPick = { id ->
                adding = false
                scope.launch { catalog.playlistStore.addPhotos(id, longArrayOf(photo.value)) }
            },
            onCreate = { name ->
                adding = false
                scope.launch { catalog.playlistStore.create(name, longArrayOf(photo.value)) }
            },
            onDismiss = { adding = false },
        )
    }
    if (showingDetails) {
        ModalBottomSheet({ showingDetails = false }) { DetailsContent(photo, catalog.library) }
    }
}

@Composable
private fun DetailsContent(photo: PhotoId, library: MediaLibrary) {
    val loaded by produceState<Result<PhotoDetails?>?>(null, photo) { value = Result.success(library.details(photo)) }
    val result = loaded ?: return
    Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 32.dp), Arrangement.spacedBy(12.dp)) {
        val details = result.getOrNull()
        if (details == null) {
            Text(stringResource(R.string.details_unavailable))
            return@Column
        }
        val date = DateFormat.getDateTimeInstance(DateFormat.LONG, DateFormat.SHORT).format(Date(details.takenAtMillis))
        val size = Formatter.formatShortFileSize(LocalContext.current, details.sizeBytes)
        DetailRow(stringResource(R.string.details_date), date)
        DetailRow(stringResource(R.string.details_name), details.fileName)
        DetailRow(stringResource(R.string.details_folder), details.folder)
        DetailRow(stringResource(R.string.details_size), "${details.width} × ${details.height}, $size")
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value)
    }
}

private fun Context.share(photo: PhotoId) {
    val send = Intent(Intent.ACTION_SEND)
        .setType("image/*")
        .putExtra(Intent.EXTRA_STREAM, photo.uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    startActivity(Intent.createChooser(send, null))
}

package io.github.hawawaiee.simplegallery.gallery

import android.text.format.Formatter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.hawawaiee.simplegallery.media.AlbumFolder
import io.github.hawawaiee.simplegallery.media.MediaLibrary
import io.github.hawawaiee.simplegallery.media.PhotoDetails
import io.github.hawawaiee.simplegallery.media.PhotoId
import io.github.hawawaiee.simplegallery.media.PhotoList
import io.github.hawawaiee.simplegallery.ui.ActionIcon
import io.github.hawawaiee.simplegallery.ui.LabeledAction
import io.github.hawawaiee.simplegallery.ui.MenuEntry
import io.github.hawawaiee.simplegallery.ui.OverflowMenu
import io.github.hawawaiee.simplegallery.ui.PhotoFull
import io.github.hawawaiee.simplegallery.ui.PhotoThumbnail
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
            else -> Viewer(photos, collection?.folder, initialPhoto, catalog, navigator)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Viewer(
    photos: PhotoList,
    folder: AlbumFolder?,
    initialPhoto: PhotoId,
    catalog: PhotoCatalog,
    navigator: GalleryNavigator,
) {
    val pager = rememberPagerState(photos.indexOf(initialPhoto).coerceAtLeast(0)) { photos.size }
    var chromeVisible by rememberSaveable { mutableStateOf(true) }
    var showingDetails by rememberSaveable { mutableStateOf(false) }
    var zoomed by remember { mutableStateOf(false) }
    val page = pager.currentPage.coerceIn(0, photos.size - 1)

    Box(Modifier.fillMaxSize()) {
        HorizontalPager(
            pager,
            Modifier.swipeVertically(
                enabled = !zoomed,
                onDown = navigator::back,
                onUp = { showingDetails = true },
            ),
            key = { photos[it].value },
            userScrollEnabled = !zoomed,
            pageSpacing = 16.dp,
            beyondViewportPageCount = 1,
        ) { index ->
            val zoom = remember { ZoomState() }
            val settled = pager.settledPage == index
            LaunchedEffect(settled) { if (!settled) zoom.reset() }
            if (settled) LaunchedEffect(zoom.zoomed) { zoomed = zoom.zoomed }
            Box(Modifier.fillMaxSize().zoomable(zoom, onTap = { chromeVisible = !chromeVisible })) {
                PhotoFull(photos[index], stringResource(R.string.photo), sharp = zoom.zoomed, Modifier.fillMaxSize())
            }
        }
        AnimatedVisibility(chromeVisible && !zoomed, enter = fadeIn(), exit = fadeOut()) {
            ViewerChrome(photos, page, pager, folder, catalog, navigator::back) { showingDetails = true }
        }
    }
    if (showingDetails) {
        ModalBottomSheet({ showingDetails = false }) { DetailsContent(photos[page], catalog.library) }
    }
}

@Composable
private fun ViewerChrome(
    photos: PhotoList,
    page: Int,
    pager: PagerState,
    folder: AlbumFolder?,
    catalog: PhotoCatalog,
    onBack: () -> Unit,
    onDetails: () -> Unit,
) {
    val actions = rememberPhotoActions(catalog)
    var sheet by rememberSaveable { mutableStateOf<PhotoSheet?>(null) }
    val ids = longArrayOf(photos[page].value)
    val scrim = Color.Black.copy(alpha = 0.45f)

    Box(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().background(scrim)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ActionIcon(UiR.drawable.ic_back, stringResource(UiR.string.ui_back), onBack)
            Text(
                DateFormat.getDateTimeInstance(DateFormat.LONG, DateFormat.SHORT).format(Date(photos.takenAtMillis(page))),
                style = MaterialTheme.typography.titleSmall,
            )
        }
        Column(
            Modifier.fillMaxWidth().align(Alignment.BottomCenter).background(scrim)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)),
        ) {
            if (photos.size > 1) Filmstrip(photos, page, pager)
            Row(Modifier.padding(4.dp)) {
                val item = Modifier.weight(1f)
                LabeledAction(
                    UiR.drawable.ic_add,
                    stringResource(R.string.add_to_playlist),
                    { sheet = PhotoSheet.PLAYLIST },
                    item,
                )
                LabeledAction(UiR.drawable.ic_share, stringResource(R.string.share), { actions.share(ids) }, item)
                LabeledAction(UiR.drawable.ic_info, stringResource(R.string.details), onDetails, item)
                LabeledAction(UiR.drawable.ic_delete, stringResource(R.string.delete), { actions.trash(ids) {} }, item)
                val more = listOf(
                    MenuEntry(stringResource(R.string.move_to_album)) { sheet = PhotoSheet.MOVE },
                    MenuEntry(stringResource(R.string.copy_to_album)) { sheet = PhotoSheet.COPY },
                )
                OverflowMenu(more, item) { open ->
                    LabeledAction(UiR.drawable.ic_more, stringResource(R.string.more), open, Modifier.fillMaxWidth())
                }
            }
        }
    }
    sheet?.let { PhotoSheetHost(it, { ids }, folder, catalog, actions, onDone = {}) { sheet = null } }
}

/** 앞뒤 사진을 작게 늘어놓은 줄. 누르면 그 사진으로 바로 간다. */
@Composable
private fun Filmstrip(photos: PhotoList, page: Int, pager: PagerState) {
    val strip = rememberLazyListState(page)
    val scope = rememberCoroutineScope()
    LaunchedEffect(page) { strip.animateScrollToItem(page) }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        LazyRow(
            state = strip,
            // 지금 보는 사진이 항상 가운데에 온다.
            contentPadding = PaddingValues(horizontal = (maxWidth - FILMSTRIP_CELL) / 2),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            items(photos.size, key = { photos[it].value }) { index ->
                val border = if (index == page) Modifier.border(2.dp, Color.White) else Modifier
                PhotoThumbnail(
                    photos[index],
                    null,
                    Modifier.size(FILMSTRIP_CELL).clickable { scope.launch { pager.scrollToPage(index) } }.then(border),
                )
            }
        }
    }
}

/** 위아래로 밀기. 옆으로 미는 손짓은 페이지 넘김에, 두 손가락은 확대에 맡긴다. */
private fun Modifier.swipeVertically(enabled: Boolean, onDown: () -> Unit, onUp: () -> Unit): Modifier =
    if (!enabled) {
        this
    } else {
        pointerInput(Unit) {
            var dragged = 0f
            detectVerticalDragGestures(
                onDragStart = { dragged = 0f },
                onDragEnd = {
                    when {
                        dragged > SWIPE_DISTANCE.toPx() -> onDown()
                        dragged < -SWIPE_DISTANCE.toPx() -> onUp()
                    }
                },
            ) { _, amount -> dragged += amount }
        }
    }

private val FILMSTRIP_CELL = 44.dp
private val SWIPE_DISTANCE = 80.dp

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

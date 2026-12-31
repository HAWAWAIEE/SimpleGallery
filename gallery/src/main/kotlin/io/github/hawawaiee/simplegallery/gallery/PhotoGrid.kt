package io.github.hawawaiee.simplegallery.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import io.github.hawawaiee.simplegallery.media.PhotoId
import io.github.hawawaiee.simplegallery.media.PhotoList
import io.github.hawawaiee.simplegallery.ui.GalleryIcon
import io.github.hawawaiee.simplegallery.ui.PhotoThumbnail
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import io.github.hawawaiee.simplegallery.ui.R as UiR

/** 사진 격자. 누르면 열고, 길게 누르면 고르기 시작하며, 그대로 끌면 지나간 범위를 한 번에 고른다. */
@Composable
internal fun PhotoGrid(
    photos: PhotoList,
    selection: Selection,
    byMonth: Boolean,
    onOpen: (PhotoId) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val grid = rememberLazyGridState()
    val sections = remember(photos, byMonth) {
        if (byMonth) MonthSections.of(photos, ZoneId.systemDefault()) else MonthSections.none(photos)
    }
    LaunchedEffect(photos) { selection.retain(photos) }

    fun click(id: PhotoId) = if (selection.active) selection.toggle(id) else onOpen(id)

    LazyVerticalGrid(
        columns = GridCells.Adaptive(108.dp),
        state = grid,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier.fillMaxSize().dragSelect(grid, photos, sections, selection),
    ) {
        if (sections.count == 0) {
            items(photos.size, key = { photos[it].value }, contentType = { PhotoId::class }) {
                PhotoCell(photos[it], selection, ::click)
            }
        }
        for (section in 0 until sections.count) {
            val start = sections.start(section)
            item(
                key = "month-${sections.month(section)}",
                span = { GridItemSpan(maxLineSpan) },
                contentType = "month",
            ) {
                val pattern = remember { DateTimeFormatter.ofPattern("yyyy년 M월") }
                Text(
                    sections.month(section).format(pattern),
                    Modifier.padding(start = 12.dp, top = 20.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            items(
                sections.end(section) - start,
                key = { photos[start + it].value },
                contentType = { PhotoId::class },
            ) { PhotoCell(photos[start + it], selection, ::click) }
        }
    }
}

@Composable
private fun PhotoCell(id: PhotoId, selection: Selection, onClick: (PhotoId) -> Unit) {
    val isSelected = id in selection
    Box(
        Modifier
            .aspectRatio(1f)
            .clickable { onClick(id) }
            .semantics {
                selected = isSelected
                // 길게 누르기는 격자가 직접 처리하므로 화면 읽기 프로그램에는 따로 알려 준다.
                onLongClick { selection.toggle(id); true }
            },
    ) {
        PhotoThumbnail(id, stringResource(R.string.photo), Modifier.fillMaxSize())
        if (selection.active) SelectionMark(isSelected)
    }
}

@Composable
private fun SelectionMark(isSelected: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    Box(Modifier.fillMaxSize().background(if (isSelected) primary.copy(alpha = 0.35f) else Color.Transparent)) {
        Box(
            Modifier
                .padding(6.dp)
                .size(24.dp)
                .align(Alignment.TopEnd)
                .background(if (isSelected) primary else Color.Black.copy(alpha = 0.3f), CircleShape)
                .border(1.5.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (isSelected) {
                GalleryIcon(UiR.drawable.ic_check, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimary)
            }
        }
    }
}

@Composable
private fun Modifier.dragSelect(
    grid: LazyGridState,
    photos: PhotoList,
    sections: MonthSections,
    selection: Selection,
): Modifier {
    val haptics = LocalHapticFeedback.current
    val currentPhotos by rememberUpdatedState(photos)
    val currentSections by rememberUpdatedState(sections)
    var finger by remember { mutableStateOf<Offset?>(null) }
    var anchor by remember { mutableStateOf<PhotoId?>(null) }

    fun photoAt(position: Offset): Int? {
        val layout = grid.layoutInfo
        val y = position.y.coerceIn(0f, layout.viewportSize.height - 1f)
        // 칸의 좌표는 위쪽 여백을 뺀 값이므로 손가락 위치도 같은 기준으로 옮긴다.
        val point = Offset(position.x, y + layout.viewportStartOffset).round()
        val cell = layout.visibleItemsInfo.firstOrNull {
            point.x in it.offset.x until it.offset.x + it.size.width &&
                point.y in it.offset.y until it.offset.y + it.size.height
        } ?: return null
        return currentSections.photoAtCell(cell.index)
    }

    fun extendTo(position: Offset) {
        val from = anchor?.let(currentPhotos::indexOf) ?: return
        val to = photoAt(position) ?: return
        if (from >= 0) selection.dragOver(currentPhotos, from, to)
    }

    // 손가락이 위아래 가장자리에 있으면 목록을 계속 넘기면서 범위를 넓힌다.
    val edge = with(LocalDensity.current) { 72.dp.toPx() }
    LaunchedEffect(finger != null) {
        while (finger != null) {
            withFrameNanos {}
            val position = finger ?: break
            val height = grid.layoutInfo.viewportSize.height
            val speed = when {
                position.y < edge -> (position.y - edge) / edge
                position.y > height - edge -> (position.y - (height - edge)) / edge
                else -> 0f
            }.coerceIn(-1.5f, 1.5f)
            if (speed != 0f && grid.scrollBy(speed * edge * 0.2f) != 0f) extendTo(position)
        }
    }

    return pointerInput(grid, selection) {
        awaitEachGesture {
            // 자식(사진 칸, 스크롤)보다 먼저 보는 Initial 단계에서 처리해야 길게 누른 뒤 손을 뗄 때 사진이 열리지 않는다.
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (!awaitLongPress(down)) return@awaitEachGesture
            val start = photoAt(down.position) ?: return@awaitEachGesture
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            anchor = currentPhotos[start]
            selection.beginDrag()
            selection.dragOver(currentPhotos, start, start)
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    event.changes.forEach { it.consume() }
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    // 살짝 떨린 정도로는 자동 스크롤이 시작되지 않게 한다.
                    if (finger != null || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                        finger = change.position
                        extendTo(change.position)
                    }
                }
            } finally {
                finger = null
                anchor = null
            }
        }
    }
}

/** 움직이지 않고 누르고 있으면 true. 그 전에 떼거나 움직이거나 다른 손가락이 닿으면 false. */
private suspend fun AwaitPointerEventScope.awaitLongPress(down: PointerInputChange): Boolean = try {
    withTimeout(viewConfiguration.longPressTimeoutMillis) {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.singleOrNull()
            if (change == null || !change.pressed) break
            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
        }
        false
    }
} catch (_: PointerEventTimeoutCancellationException) {
    true
}

package io.github.hawawaiee.simplegallery.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.draw.clip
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
import java.time.LocalDate
import java.time.ZoneId
import io.github.hawawaiee.simplegallery.ui.R as UiR

/**
 * 사진 격자.
 *
 * 누르면 열고, 길게 누르면 고르기 시작하며, 그대로 끌면 지나간 범위를 한 번에 고른다.
 * 두 손가락을 벌리거나 오므리면 사진 크기가 바뀐다.
 */
@Composable
internal fun PhotoGrid(
    photos: PhotoList,
    selection: Selection,
    byDate: Boolean,
    density: GridDensity,
    onDensityChange: (GridDensity) -> Unit,
    onOpen: (PhotoId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val grid = rememberLazyGridState()
    val today = remember(photos) { LocalDate.now() }
    val unit = density.unit
    val sections = remember(photos, byDate, unit) {
        if (byDate) DateSections.of(photos, unit, ZoneId.systemDefault()) else DateSections.none(photos)
    }
    LaunchedEffect(photos) { selection.retain(photos) }

    fun click(id: PhotoId) = if (selection.active) selection.toggle(id) else onOpen(id)

    Box(modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(density.minCell),
            state = grid,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .fillMaxSize()
                .pinchDensity(density, onDensityChange)
                .dragSelect(grid, photos, sections, selection),
        ) {
            if (sections.count == 0) {
                items(photos.size, key = { photos[it].value }, contentType = { PhotoId::class }) {
                    PhotoCell(photos[it], selection, ::click)
                }
            }
            for (section in 0 until sections.count) {
                val range = sections.photos(section)
                item(
                    key = "$unit-${sections.date(section)}",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "date",
                ) {
                    SectionHeader(unit.label(sections.date(section), today), photos, range, selection)
                }
                items(
                    range.last - range.first + 1,
                    key = { photos[range.first + it].value },
                    contentType = { PhotoId::class },
                ) { PhotoCell(photos[range.first + it], selection, ::click) }
            }
        }
        FastScroller(
            grid,
            labelAtCell = { cell ->
                val section = sections.sectionAtCell(cell)
                if (section < 0) null else unit.label(sections.date(section), today)
            },
            Modifier.align(Alignment.TopEnd),
        )
    }
}

/** 고르는 중에는 앞에 동그라미가 생겨 그 날짜의 사진을 한 번에 고를 수 있다. */
@Composable
private fun SectionHeader(label: String, photos: PhotoList, range: IntRange, selection: Selection) {
    Row(
        Modifier.padding(start = 12.dp, top = 16.dp, bottom = 6.dp).heightIn(min = 32.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (selection.active) {
            val all = selection.containsAll(photos, range)
            GalleryIcon(
                if (all) UiR.drawable.ic_check_circle else UiR.drawable.ic_circle,
                Modifier.clip(CircleShape).clickable { selection.toggleAll(photos, range) },
                contentDescription = stringResource(R.string.select_section, label),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Text(label, style = MaterialTheme.typography.titleSmall)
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
    sections: DateSections,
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

/** 두 손가락 벌리기로 사진을 크게, 오므리기로 작게. 한 번의 손짓으로 여러 단계를 넘길 수 있다. */
@Composable
private fun Modifier.pinchDensity(density: GridDensity, onChange: (GridDensity) -> Unit): Modifier {
    val currentDensity by rememberUpdatedState(density)
    val currentOnChange by rememberUpdatedState(onChange)
    return pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var zoom = 1f
            // 저장된 값은 늦게 돌아오므로, 한 손짓 안에서는 여기서 직접 단계를 센다.
            var target = currentDensity
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.count { it.pressed } > 1) {
                    zoom *= event.calculateZoom()
                    val next = when {
                        zoom > PINCH_STEP -> target.zoomedIn()
                        zoom < 1f / PINCH_STEP -> target.zoomedOut()
                        else -> null
                    }
                    if (next != null) {
                        zoom = 1f
                        target = next
                        currentOnChange(next)
                    }
                    event.changes.forEach { it.consume() }
                }
            } while (event.changes.any { it.pressed })
        }
    }
}

private const val PINCH_STEP = 1.35f

package io.github.hawawaiee.simplegallery.gallery

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** 목록이 길 때 오른쪽에 나타나는 손잡이. 끌면 그 자리의 날짜를 보여주며 단번에 넘어간다. */
@Composable
internal fun FastScroller(grid: LazyGridState, labelAtCell: (Int) -> String?, modifier: Modifier = Modifier) {
    val worthwhile by remember(grid) {
        derivedStateOf { grid.layoutInfo.run { totalItemsCount > visibleItemsInfo.size * MIN_PAGES } }
    }
    var dragging by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    val active = grid.isScrollInProgress || dragging
    LaunchedEffect(active) {
        if (active) {
            visible = true
        } else {
            delay(HIDE_DELAY_MILLIS)
            visible = false
        }
    }
    if (!worthwhile) return

    BoxWithConstraints(modifier.fillMaxHeight()) {
        val density = LocalDensity.current
        val track = constraints.maxHeight - with(density) { HANDLE_HEIGHT.toPx() }
        val currentTrack by rememberUpdatedState(track)
        val scope = rememberCoroutineScope()
        var dragTop by remember { mutableFloatStateOf(0f) }
        val restingTop by remember(grid) {
            derivedStateOf {
                val info = grid.layoutInfo
                val last = (info.totalItemsCount - info.visibleItemsInfo.size).coerceAtLeast(1)
                currentTrack * (grid.firstVisibleItemIndex / last.toFloat()).coerceIn(0f, 1f)
            }
        }
        val top = if (dragging) dragTop else restingTop

        AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) {
            Row(
                Modifier.offset { IntOffset(0, top.roundToInt()) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val label = if (dragging) labelAtCell(grid.firstVisibleItemIndex) else null
                if (label != null) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.inverseSurface) {
                        Text(label, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                    }
                }
                val description = stringResource(R.string.fast_scroll)
                Box(
                    Modifier
                        .semantics { contentDescription = description }
                        .pointerInput(grid) {
                            detectVerticalDragGestures(
                                onDragStart = {
                                    dragTop = restingTop
                                    dragging = true
                                },
                                onDragEnd = { dragging = false },
                                onDragCancel = { dragging = false },
                            ) { change, amount ->
                                change.consume()
                                dragTop = (dragTop + amount).coerceIn(0f, currentTrack)
                                val info = grid.layoutInfo
                                val last = (info.totalItemsCount - info.visibleItemsInfo.size).coerceAtLeast(0)
                                val target = (last * dragTop / currentTrack.coerceAtLeast(1f)).roundToInt()
                                scope.launch { grid.scrollToItem(target) }
                            }
                        }
                        // 보이는 손잡이보다 넓게 잡혀야 엄지로 쉽게 끌 수 있다.
                        .size(width = 36.dp, height = HANDLE_HEIGHT),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Box(
                        Modifier.padding(end = 4.dp).size(width = 6.dp, height = HANDLE_HEIGHT)
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(3.dp)),
                    )
                }
            }
        }
    }
}

private val HANDLE_HEIGHT = 56.dp
private const val MIN_PAGES = 3
private const val HIDE_DELAY_MILLIS = 1_500L

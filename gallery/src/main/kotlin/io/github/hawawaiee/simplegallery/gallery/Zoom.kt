package io.github.hawawaiee.simplegallery.gallery

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.toSize

@Stable
internal class ZoomState {
    var scale by mutableFloatStateOf(1f)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set
    val zoomed: Boolean get() = scale > 1f

    fun reset() {
        scale = 1f
        offset = Offset.Zero
    }

    /** [focus]에 있던 지점이 손가락 아래에 그대로 남도록 확대한다. 사진이 화면 밖으로 달아나지 않게 막는다. */
    fun transform(size: Size, focus: Offset, pan: Offset, zoom: Float) {
        val newScale = (scale * zoom).coerceIn(1f, MAX_SCALE)
        val fromCenter = focus - size.center
        val moved = fromCenter - (fromCenter - offset) * (newScale / scale) + pan
        val limitX = size.width * (newScale - 1f) / 2f
        val limitY = size.height * (newScale - 1f) / 2f
        scale = newScale
        offset = Offset(moved.x.coerceIn(-limitX, limitX), moved.y.coerceIn(-limitY, limitY))
    }

    fun toggle(size: Size, focus: Offset) {
        if (zoomed) reset() else transform(size, focus, Offset.Zero, DOUBLE_TAP_SCALE)
    }

    private companion object {
        const val MAX_SCALE = 8f
        const val DOUBLE_TAP_SCALE = 2.5f
    }
}

/** 두 손가락 확대, 확대한 채 끌기, 두 번 눌러 확대. 확대하지 않은 한 손가락 끌기는 페이지 넘김에 맡긴다. */
internal fun Modifier.zoomable(state: ZoomState, onTap: () -> Unit): Modifier = this
    .pointerInput(state) {
        detectTapGestures(onTap = { onTap() }, onDoubleTap = { state.toggle(size.toSize(), it) })
    }
    .pointerInput(state) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            do {
                val event = awaitPointerEvent()
                val fingers = event.changes.count { it.pressed }
                if (fingers > 1 || (fingers == 1 && state.zoomed)) {
                    val pan = event.calculatePan()
                    val zoom = event.calculateZoom()
                    if (pan != Offset.Zero || zoom != 1f) {
                        state.transform(size.toSize(), event.calculateCentroid(useCurrent = false), pan, zoom)
                        event.changes.forEach { it.consume() }
                    }
                }
            } while (event.changes.any { it.pressed })
        }
    }
    .graphicsLayer {
        scaleX = state.scale
        scaleY = state.scale
        translationX = state.offset.x
        translationY = state.offset.y
    }

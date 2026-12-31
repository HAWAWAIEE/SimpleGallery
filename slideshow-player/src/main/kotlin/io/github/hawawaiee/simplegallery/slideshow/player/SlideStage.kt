package io.github.hawawaiee.simplegallery.slideshow.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import io.github.hawawaiee.simplegallery.slideshow.core.LayerPose
import io.github.hawawaiee.simplegallery.slideshow.core.SlideFit
import io.github.hawawaiee.simplegallery.slideshow.core.Transition

/** 무대 위의 사진 한 장. */
@Stable
internal class Slide(val position: Long, painter: Painter, val effect: Transition) {
    /** 화면 크기가 바뀌면 새 크기로 다시 읽은 것으로 교체된다. */
    var painter by mutableStateOf(painter)

    /** 이 사진이 머문 시간의 비율(0..1). 진행 막대와 켄 번즈가 함께 쓴다. */
    var dwell by mutableFloatStateOf(0f)
}

/**
 * 전환 애니메이션의 실행기. 어떤 모양으로 움직일지는 [Transition]이 정하고 여기서는 시간만 흘린다.
 *
 * 모든 동작은 취소해도 안전하다. 전환 도중 [show]가 다시 불리면 그때 보이던 사진에서 새 전환을 시작하므로
 * 빠르게 넘겨도 멈추거나 빈 화면이 되지 않는다.
 */
@Stable
internal class SlideStage {
    var current by mutableStateOf<Slide?>(null)
        private set
    var leaving by mutableStateOf<Slide?>(null)
        private set
    private val transition = Animatable(1f)

    val transitionProgress: Float get() = transition.value

    suspend fun show(next: Slide) {
        leaving = current
        current = next
        if (leaving != null) {
            transition.snapTo(0f)
            transition.animateTo(1f, tween(next.effect.durationMillis, easing = FastOutSlowInEasing))
        }
        leaving = null
    }

    /** 전환이 도중에 끊긴 채 같은 사진에 머물게 되었을 때 전환을 끝낸다. */
    fun settle() {
        leaving = null
    }

    /**
     * 현재 사진을 [intervalMillis] 동안 보여준다. 일시정지했다 다시 부르면 남은 시간만 기다린다.
     *
     * 애니메이션 API를 쓰지 않고 시간을 직접 잰다. 시스템에서 애니메이션을 끄면(접근성 설정, 절전 모드)
     * 애니메이션은 즉시 끝나므로, 거기에 맡기면 사진이 쉴 새 없이 넘어가 버린다.
     */
    suspend fun dwell(slide: Slide, intervalMillis: Long) {
        var last = withFrameNanos { it }
        while (slide.dwell < 1f) {
            withFrameNanos { now ->
                slide.dwell = (slide.dwell + (now - last) / (intervalMillis * 1_000_000f)).coerceAtMost(1f)
                last = now
            }
        }
    }
}

@Composable
internal fun SlideStageView(stage: SlideStage, fit: SlideFit, description: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().clipToBounds()) {
        val effect = stage.current?.effect ?: return@Box
        stage.leaving?.let { slide ->
            key(slide.position) { SlideLayer(slide, fit, null) { effect.outgoing(stage.transitionProgress) } }
        }
        stage.current?.let { slide ->
            key(slide.position) {
                SlideLayer(slide, fit, description) {
                    if (stage.leaving == null) LayerPose() else effect.incoming(stage.transitionProgress)
                }
            }
        }
    }
}

@Composable
private fun SlideLayer(slide: Slide, fit: SlideFit, description: String?, pose: () -> LayerPose) {
    Image(
        painter = slide.painter,
        contentDescription = description,
        contentScale = if (fit == SlideFit.FILL) ContentScale.Crop else ContentScale.Fit,
        modifier = Modifier.fillMaxSize().graphicsLayer {
            val p = pose()
            val scale = p.scale * slide.effect.dwellScale(slide.dwell)
            alpha = p.alpha
            scaleX = scale
            scaleY = scale
            translationX = p.shiftX * size.width
            rotationZ = p.rotation
            rotationY = p.rotationY
            cameraDistance = 16f
            // 블러는 안드로이드 12부터 지원된다. 그 아래에서는 시스템이 무시해 페이드로 보인다.
            renderEffect = if (p.blur > 0f) BlurEffect(p.blur * MAX_BLUR_PX, p.blur * MAX_BLUR_PX) else null
        },
    )
}

private const val MAX_BLUR_PX = 60f

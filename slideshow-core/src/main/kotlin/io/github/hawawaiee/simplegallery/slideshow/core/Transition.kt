package io.github.hawawaiee.simplegallery.slideshow.core

import kotlin.random.Random

/** 화면에 그려지는 사진 한 장의 상태. 이동량은 화면 너비에 대한 비율이다. */
public data class LayerPose(
    val alpha: Float = 1f,
    val scale: Float = 1f,
    val shiftX: Float = 0f,
    val rotation: Float = 0f,
    val rotationY: Float = 0f,
    val blur: Float = 0f,
)

public enum class Transition {
    NONE, FADE, SLIDE_LEFT, SLIDE_RIGHT, ZOOM_IN, ZOOM_OUT, FLIP, KEN_BURNS, BLUR, ROTATE, RANDOM;

    /** [RANDOM]을 실제 효과로 바꾼다. 같은 위치에서는 항상 같은 효과가 나온다. */
    public fun resolve(seed: Long, position: Long): Transition =
        if (this == RANDOM) concrete[Random(mix(seed, position.inv())).nextInt(concrete.size)] else this

    public val durationMillis: Int
        get() = when (this) {
            NONE -> 0
            KEN_BURNS, BLUR -> 1_200
            else -> 800
        }

    /** 전환 진행도 [t](0..1)에서 새로 들어오는 사진의 상태. t=1이면 항상 기본 상태다. */
    public fun incoming(t: Float): LayerPose = when (this) {
        NONE -> LayerPose()
        FADE, KEN_BURNS, RANDOM -> LayerPose(alpha = t)
        SLIDE_LEFT -> LayerPose(shiftX = 1f - t)
        SLIDE_RIGHT -> LayerPose(shiftX = t - 1f)
        ZOOM_IN -> LayerPose(alpha = t, scale = lerp(0.6f, 1f, t))
        ZOOM_OUT -> LayerPose(alpha = t, scale = lerp(1.4f, 1f, t))
        FLIP -> if (t < 0.5f) LayerPose(alpha = 0f) else LayerPose(rotationY = lerp(-90f, 0f, t * 2f - 1f))
        BLUR -> LayerPose(alpha = t, blur = 1f - t)
        ROTATE -> LayerPose(alpha = t, scale = lerp(0.8f, 1f, t), rotation = lerp(-10f, 0f, t))
    }

    /** 전환 진행도 [t](0..1)에서 물러나는 사진의 상태. t=0이면 항상 기본 상태다. */
    public fun outgoing(t: Float): LayerPose = when (this) {
        NONE -> LayerPose(alpha = 0f)
        FADE, KEN_BURNS, RANDOM -> LayerPose(alpha = 1f - t)
        SLIDE_LEFT -> LayerPose(shiftX = -t)
        SLIDE_RIGHT -> LayerPose(shiftX = t)
        ZOOM_IN -> LayerPose(alpha = 1f - t, scale = lerp(1f, 1.4f, t))
        ZOOM_OUT -> LayerPose(alpha = 1f - t, scale = lerp(1f, 0.6f, t))
        FLIP -> if (t < 0.5f) LayerPose(rotationY = lerp(0f, 90f, t * 2f)) else LayerPose(alpha = 0f)
        BLUR -> LayerPose(alpha = 1f - t, blur = t)
        ROTATE -> LayerPose(alpha = 1f - t, scale = lerp(1f, 0.8f, t), rotation = lerp(0f, 10f, t))
    }

    /** 사진이 머무는 동안의 확대 비율. 켄 번즈만 천천히 확대된다. */
    public fun dwellScale(progress: Float): Float =
        if (this == KEN_BURNS) lerp(1f, 1.12f, progress) else 1f

    public companion object {
        private val concrete: List<Transition> = entries - setOf(NONE, RANDOM)
    }
}

private fun lerp(from: Float, to: Float, t: Float): Float = from + (to - from) * t

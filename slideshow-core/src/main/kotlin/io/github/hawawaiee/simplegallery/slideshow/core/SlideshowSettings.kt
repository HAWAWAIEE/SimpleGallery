package io.github.hawawaiee.simplegallery.slideshow.core

import kotlinx.serialization.Serializable

public enum class SlideFit { WHOLE, FILL }

/** 슬라이드쇼 설정의 스키마. 화면, 재생기, 저장소가 모두 이 형식만 주고받는다. */
@Serializable
public data class SlideshowSettings(
    val transition: Transition = Transition.FADE,
    val intervalMillis: Long = DEFAULT_INTERVAL_MILLIS,
    val fit: SlideFit = SlideFit.WHOLE,
    val showProgress: Boolean = true,
    val landscape: Boolean = false,
) {
    /** 저장된 값이 손상되었거나 범위를 벗어났어도 재생 가능한 값으로 되돌린다. */
    public fun sanitized(): SlideshowSettings =
        copy(intervalMillis = intervalMillis.coerceIn(MIN_INTERVAL_MILLIS, MAX_INTERVAL_MILLIS))

    public companion object {
        public const val MIN_INTERVAL_MILLIS: Long = 1_000
        public const val MAX_INTERVAL_MILLIS: Long = 60_000
        public const val DEFAULT_INTERVAL_MILLIS: Long = 4_000
    }
}

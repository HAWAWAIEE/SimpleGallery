package io.github.hawawaiee.simplegallery.slideshow.core

import kotlin.random.Random

public enum class SlideOrder { RANDOM, SEQUENTIAL }

/**
 * 사진 [size]장을 어떤 순서로 보여줄지 정하는 정책.
 *
 * 순서는 (seed, position)만으로 결정되므로 앞뒤로 얼마든지 이동할 수 있고, 위치만 저장해 두면
 * 화면 회전이나 프로세스 종료 뒤에도 같은 자리에서 이어진다.
 *
 * 랜덤 재생의 규칙
 * - 한 바퀴 안에서는 모든 사진이 정확히 한 번씩 나온다.
 * - 바퀴마다 새로 섞는다.
 * - 바퀴가 바뀌는 순간에도 같은 사진이 연달아 나오지 않는다.
 */
public class SlideDeck(
    public val size: Int,
    private val order: SlideOrder,
    private val seed: Long,
) {
    init {
        require(size > 0) { "빈 슬라이드쇼는 만들 수 없다" }
    }

    private var cachedRound = -1L
    private var cachedOrder = IntArray(0)

    /** [position]번째에 보여줄 사진의 인덱스. */
    public fun indexAt(position: Long): Int {
        require(position >= 0) { "position=$position" }
        val offset = (position % size).toInt()
        if (order == SlideOrder.SEQUENTIAL) return offset

        // 두 장뿐이면 번갈아 보여주는 것이 연속 중복을 피하는 유일한 순서다.
        val round = if (size <= 2) 0L else position / size
        if (round != cachedRound) {
            cachedOrder = shuffledRound(round)
            cachedRound = round
        }
        return cachedOrder[offset]
    }

    private fun shuffledRound(round: Long): IntArray {
        val current = rawShuffle(round)
        if (size > 2 && round > 0 && current[0] == rawShuffle(round - 1)[size - 1]) {
            // 0번과 1번만 바꾸므로 마지막 칸은 그대로다. 그래서 이전 바퀴는 보정 전 순서와 비교해도 된다.
            current[0] = current[1].also { current[1] = current[0] }
        }
        return current
    }

    private fun rawShuffle(round: Long): IntArray =
        IntArray(size) { it }.apply { shuffle(Random(mix(seed, round))) }
}

/** 이웃한 round 값이 서로 비슷한 난수열을 만들지 않도록 비트를 섞는다(SplitMix64). */
internal fun mix(seed: Long, salt: Long): Long {
    var z = seed + salt * -0x61c8864680b583ebL
    z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
    z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
    return z xor (z ushr 31)
}

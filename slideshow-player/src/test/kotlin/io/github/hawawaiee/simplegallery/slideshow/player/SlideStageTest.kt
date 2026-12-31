package io.github.hawawaiee.simplegallery.slideshow.player

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import io.github.hawawaiee.simplegallery.slideshow.core.Transition
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.CoroutineContext

@OptIn(ExperimentalCoroutinesApi::class)
class SlideStageTest {
    private val clock = BroadcastFrameClock()
    private val stage = SlideStage()
    private var now = 0L

    /** 접근성 설정이나 절전 모드로 시스템 애니메이션이 꺼진 상태. */
    private object AnimationsOff : MotionDurationScale {
        override val scaleFactor = 0f
    }

    private fun slide(position: Long) = Slide(position, ColorPainter(Color.Red), Transition.FADE)

    private fun TestScope.start(context: CoroutineContext = clock, block: suspend () -> Unit) =
        launch(UnconfinedTestDispatcher(testScheduler) + clock + context) { block() }

    private fun advance(millis: Long) = repeat((millis / 20).toInt()) {
        now += 20_000_000
        clock.sendFrame(now)
    }

    @Test
    fun `photo stays for the whole interval even when system animations are off`() = runTest {
        val slide = slide(0)
        val job = start(AnimationsOff) { stage.dwell(slide, 4_000) }
        advance(3_800)
        assertFalse(job.isCompleted)
        advance(400)
        assertTrue(job.isCompleted)
    }

    @Test
    fun `resuming after a pause waits only for the remaining time`() = runTest {
        val slide = slide(0)
        val first = start { stage.dwell(slide, 4_000) }
        advance(3_000)
        first.cancel()
        now += 60_000_000_000 // 1분 동안 멈춰 있어도 그 시간은 세지 않는다
        val second = start { stage.dwell(slide, 4_000) }
        advance(800)
        assertFalse(second.isCompleted)
        advance(400)
        assertTrue(second.isCompleted)
    }

    @Test
    fun `interrupting a transition never gets stuck`() = runTest {
        start { stage.show(slide(0)) }
        val interrupted = start { stage.show(slide(1)) }
        advance(300)
        interrupted.cancel()
        start { stage.show(slide(2)) }
        assertEquals(1L, stage.leaving?.position)
        advance(1_000)
        assertEquals(2L, stage.current?.position)
        assertNull(stage.leaving)
    }
}

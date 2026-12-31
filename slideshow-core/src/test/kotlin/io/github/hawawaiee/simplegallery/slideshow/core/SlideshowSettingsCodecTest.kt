package io.github.hawawaiee.simplegallery.slideshow.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SlideshowSettingsCodecTest {
    @Test
    fun `round trip`() {
        val settings = SlideshowSettings(Transition.ROTATE, 9_000, SlideFit.FILL, showProgress = false, landscape = true)
        assertEquals(settings, SlideshowSettingsCodec.decode(SlideshowSettingsCodec.encode(settings)))
    }

    @Test
    fun `unknown fields and values fall back to defaults`() {
        val decoded = SlideshowSettingsCodec.decode("""{"transition":"WARP","future":1,"showProgress":false}""")
        assertEquals(SlideshowSettings(showProgress = false), decoded)
    }

    @Test
    fun `interval is kept in range`() {
        assertEquals(
            SlideshowSettings.MIN_INTERVAL_MILLIS,
            SlideshowSettingsCodec.decode("""{"intervalMillis":-5}""")?.intervalMillis,
        )
    }

    @Test
    fun `broken text is reported`() {
        assertNull(SlideshowSettingsCodec.decode("{oops"))
        assertNull(SlideshowSettingsCodec.decode(""))
    }
}

package io.github.hawawaiee.simplegallery.slideshow.player

import android.content.Context
import io.github.hawawaiee.simplegallery.infra.Infra
import io.github.hawawaiee.simplegallery.infra.SettingsCodec
import io.github.hawawaiee.simplegallery.infra.SettingsFile
import io.github.hawawaiee.simplegallery.slideshow.core.SlideshowSettings
import io.github.hawawaiee.simplegallery.slideshow.core.SlideshowSettingsCodec
import kotlinx.coroutines.flow.Flow

/** 슬라이드쇼 설정의 유일한 저장소. 재생 중에 바꾼 설정도 여기에 남아 다음 재생에 그대로 쓰인다. */
public class SlideshowSettingsStore(context: Context, infra: Infra) {
    private val file = SettingsFile(context, infra, "slideshow_settings.json", Codec)

    public val settings: Flow<SlideshowSettings> = file.values

    public fun update(change: (SlideshowSettings) -> SlideshowSettings) {
        file.update { change(it).sanitized() }
    }

    private object Codec : SettingsCodec<SlideshowSettings> {
        override val default = SlideshowSettings()

        override fun encode(value: SlideshowSettings) = SlideshowSettingsCodec.encode(value)

        override fun decode(text: String) = SlideshowSettingsCodec.decode(text)
    }
}

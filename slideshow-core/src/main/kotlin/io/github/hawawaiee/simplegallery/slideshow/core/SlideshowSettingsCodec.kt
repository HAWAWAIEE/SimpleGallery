package io.github.hawawaiee.simplegallery.slideshow.core

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** [SlideshowSettings]의 저장 형식(JSON). 모르는 필드와 모르는 값은 기본값으로 읽어 버전이 달라도 깨지지 않는다. */
public object SlideshowSettingsCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
    }

    public fun encode(settings: SlideshowSettings): String =
        json.encodeToString(SlideshowSettings.serializer(), settings)

    /** 형식 자체가 깨져 읽을 수 없으면 null. */
    public fun decode(text: String): SlideshowSettings? = try {
        json.decodeFromString(SlideshowSettings.serializer(), text).sanitized()
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}

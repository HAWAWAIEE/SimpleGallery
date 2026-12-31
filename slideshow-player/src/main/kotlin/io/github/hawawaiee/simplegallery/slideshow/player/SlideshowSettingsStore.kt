package io.github.hawawaiee.simplegallery.slideshow.player

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import io.github.hawawaiee.simplegallery.infra.Infra
import io.github.hawawaiee.simplegallery.slideshow.core.SlideshowSettings
import io.github.hawawaiee.simplegallery.slideshow.core.SlideshowSettingsCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** 슬라이드쇼 설정의 유일한 저장소. 재생 중에 바꾼 설정도 여기에 남아 다음 재생에 그대로 쓰인다. */
public class SlideshowSettingsStore internal constructor(
    private val store: DataStore<SlideshowSettings>,
    private val infra: Infra,
) {
    public val settings: Flow<SlideshowSettings> = store.data.catch { e ->
        if (e !is IOException) throw e
        infra.log.error("slideshow", "설정을 읽지 못해 기본값을 쓴다", e)
        emit(SlideshowSettings())
    }

    public fun update(change: (SlideshowSettings) -> SlideshowSettings) {
        infra.appScope.launch { store.updateData { change(it).sanitized() } }
    }

    public companion object {
        /** 같은 파일을 두 번 열 수 없으므로 앱 전체에서 한 번만 만든다. */
        public fun create(context: Context, infra: Infra): SlideshowSettingsStore = SlideshowSettingsStore(
            DataStoreFactory.create(
                serializer = SettingsSerializer,
                corruptionHandler = ReplaceFileCorruptionHandler { SlideshowSettings() },
                produceFile = { context.applicationContext.dataStoreFile("slideshow_settings.json") },
            ),
            infra,
        )
    }
}

private object SettingsSerializer : Serializer<SlideshowSettings> {
    override val defaultValue = SlideshowSettings()

    override suspend fun readFrom(input: InputStream): SlideshowSettings =
        SlideshowSettingsCodec.decode(input.readBytes().decodeToString())
            ?: throw CorruptionException("슬라이드쇼 설정 형식이 잘못됨")

    override suspend fun writeTo(t: SlideshowSettings, output: OutputStream) =
        output.write(SlideshowSettingsCodec.encode(t).encodeToByteArray())
}

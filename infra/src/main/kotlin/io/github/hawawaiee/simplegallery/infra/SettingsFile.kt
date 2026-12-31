package io.github.hawawaiee.simplegallery.infra

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** 설정 값과 글자 사이의 변환. 설정의 형식은 그 설정을 쓰는 모듈이 정한다. */
public interface SettingsCodec<T> {
    public val default: T

    public fun encode(value: T): String

    /** 읽을 수 없는 형식이면 null. */
    public fun decode(text: String): T?
}

/**
 * 파일 하나에 저장되는 설정. 저장 시점, 손상 복구, 오류 처리 정책을 모든 모듈이 함께 쓴다.
 *
 * 같은 파일을 두 번 열 수 없으므로 파일마다 앱 전체에서 한 번만 만든다.
 */
public class SettingsFile<T>(context: Context, private val infra: Infra, fileName: String, codec: SettingsCodec<T>) {
    private val store: DataStore<T> = DataStoreFactory.create(
        serializer = TextSerializer(codec),
        corruptionHandler = ReplaceFileCorruptionHandler { codec.default },
        produceFile = { context.applicationContext.dataStoreFile(fileName) },
    )

    public val values: Flow<T> = store.data.catch { e ->
        if (e !is IOException) throw e
        infra.log.error("settings", "$fileName 을 읽지 못해 기본값을 쓴다", e)
        emit(codec.default)
    }

    /** 화면을 떠나도 저장은 끝까지 진행된다. */
    public fun update(change: (T) -> T) {
        infra.appScope.launch { store.updateData { change(it) } }
    }
}

private class TextSerializer<T>(private val codec: SettingsCodec<T>) : Serializer<T> {
    override val defaultValue: T = codec.default

    override suspend fun readFrom(input: InputStream): T =
        codec.decode(input.readBytes().decodeToString()) ?: throw CorruptionException("설정 형식이 잘못됨")

    override suspend fun writeTo(t: T, output: OutputStream) = output.write(codec.encode(t).encodeToByteArray())
}

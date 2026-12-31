package io.github.hawawaiee.simplegallery.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.compose.asPainter
import coil3.gif.AnimatedImageDecoder
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.crossfade
import coil3.size.Precision
import coil3.size.Size
import io.github.hawawaiee.simplegallery.media.PhotoId

/**
 * 사진 디코딩과 캐시 정책의 단일 관리 지점.
 *
 * 원본이 이미 기기에 있으므로 디스크 캐시는 두지 않는다. 화면에 필요한 크기로만 줄여 디코딩한다.
 */
public object PhotoImages {
    /** 앱 시작 때 한 번 부른다. */
    public fun install() {
        SingletonImageLoader.setSafe { context ->
            ImageLoader.Builder(context)
                .components { add(AnimatedImageDecoder.Factory()) }
                .diskCachePolicy(CachePolicy.DISABLED)
                .build()
        }
    }

    /** [width]x[height] 화면에 맞는 크기로 미리 디코딩한다. 읽을 수 없는 사진이면 null. */
    public suspend fun load(context: Context, id: PhotoId, width: Int, height: Int): Painter? {
        val request = ImageRequest.Builder(context)
            .data(id.uri)
            .size(width, height)
            .precision(Precision.INEXACT)
            .build()
        val result = SingletonImageLoader.get(context).execute(request)
        return (result as? SuccessResult)?.image?.asPainter(context)
    }
}

/** 목록용 정사각형 썸네일. */
@Composable
public fun PhotoThumbnail(id: PhotoId, contentDescription: String?, modifier: Modifier = Modifier) {
    AsyncImage(
        model = ImageRequest.Builder(LocalContext.current).data(id.uri).crossfade(120).build(),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
    )
}

/**
 * 잘리지 않게 화면에 맞춘 사진. 움직이는 GIF는 재생된다.
 *
 * [sharp]이면 확대해도 또렷하도록 원본 해상도를 읽어 그 위에 겹친다. 다 읽을 때까지는 기존 화질이 보인다.
 */
@Composable
public fun PhotoFull(id: PhotoId, contentDescription: String?, sharp: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Box(modifier) {
        AsyncImage(
            model = id.uri,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
        if (sharp) {
            AsyncImage(
                model = ImageRequest.Builder(context).data(id.uri).size(Size.ORIGINAL).build(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

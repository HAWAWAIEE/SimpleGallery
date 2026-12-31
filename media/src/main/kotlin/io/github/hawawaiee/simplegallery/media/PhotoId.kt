package io.github.hawawaiee.simplegallery.media

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore

/** 기기 미디어 저장소에서 사진 한 장을 가리키는 식별자. */
@JvmInline
public value class PhotoId(public val value: Long) {
    public val uri: Uri
        get() = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, value)
}

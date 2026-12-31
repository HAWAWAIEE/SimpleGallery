package io.github.hawawaiee.simplegallery.media

import android.Manifest.permission.READ_EXTERNAL_STORAGE
import android.Manifest.permission.READ_MEDIA_IMAGES
import android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.os.Build
import androidx.core.content.ContextCompat

/** 사진 접근 권한의 상태. 안드로이드 버전마다 다른 권한 규칙은 이 파일 밖으로 새어 나가지 않는다. */
public enum class MediaAccess {
    NONE,

    /** 안드로이드 14부터: 사용자가 고른 사진만 볼 수 있다. */
    PARTIAL,
    FULL;

    public companion object {
        /** 시스템 권한 창에 요청할 권한 목록. */
        public val permissions: Array<String> = when {
            Build.VERSION.SDK_INT >= 34 -> arrayOf(READ_MEDIA_IMAGES, READ_MEDIA_VISUAL_USER_SELECTED)
            Build.VERSION.SDK_INT >= 33 -> arrayOf(READ_MEDIA_IMAGES)
            else -> arrayOf(READ_EXTERNAL_STORAGE)
        }

        internal fun current(context: Context): MediaAccess {
            fun granted(permission: String) =
                ContextCompat.checkSelfPermission(context, permission) == PERMISSION_GRANTED
            return when {
                granted(permissions[0]) -> FULL
                Build.VERSION.SDK_INT >= 34 && granted(READ_MEDIA_VISUAL_USER_SELECTED) -> PARTIAL
                else -> NONE
            }
        }
    }
}

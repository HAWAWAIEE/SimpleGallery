package io.github.hawawaiee.simplegallery.media

import android.Manifest.permission.ACCESS_MEDIA_LOCATION
import android.Manifest.permission.READ_EXTERNAL_STORAGE
import android.Manifest.permission.READ_MEDIA_IMAGES
import android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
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
            Build.VERSION.SDK_INT >= 34 -> arrayOf(READ_MEDIA_IMAGES, READ_MEDIA_VISUAL_USER_SELECTED, ACCESS_MEDIA_LOCATION)
            Build.VERSION.SDK_INT >= 33 -> arrayOf(READ_MEDIA_IMAGES, ACCESS_MEDIA_LOCATION)
            else -> arrayOf(READ_EXTERNAL_STORAGE, ACCESS_MEDIA_LOCATION)
        }

        /** 촬영 위치를 읽는 권한. 없어도 앱은 동작하지만 복사본에서 위치 정보가 빠진다. */
        public const val LOCATION_PERMISSION: String = ACCESS_MEDIA_LOCATION

        public fun canReadLocation(context: Context): Boolean = granted(context, ACCESS_MEDIA_LOCATION)

        /** 이동이나 삭제할 때 시스템 확인 창이 생략되는지. */
        public fun canSkipConfirmation(context: Context): Boolean =
            Build.VERSION.SDK_INT >= 31 && MediaStore.canManageMedia(context)

        /** 확인 창을 생략하도록 허용하는 설정 화면. 이 기능이 없는 안드로이드 11에서는 null. */
        public fun skipConfirmationSettings(context: Context): Intent? =
            if (Build.VERSION.SDK_INT >= 31) {
                Intent(Settings.ACTION_REQUEST_MANAGE_MEDIA, Uri.fromParts("package", context.packageName, null))
            } else {
                null
            }

        internal fun current(context: Context): MediaAccess = when {
            granted(context, permissions[0]) -> FULL
            Build.VERSION.SDK_INT >= 34 && granted(context, READ_MEDIA_VISUAL_USER_SELECTED) -> PARTIAL
            else -> NONE
        }

        private fun granted(context: Context, permission: String) =
            ContextCompat.checkSelfPermission(context, permission) == PERMISSION_GRANTED
    }
}

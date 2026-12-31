package io.github.hawawaiee.simplegallery.media

import android.provider.MediaStore

/** 앨범이 실제로 놓인 저장 공간과 폴더. [path]는 "Pictures/여행/"처럼 /로 끝난다. */
public data class AlbumFolder(val volume: String, val path: String) {
    /** 안드로이드는 앱이 사진을 DCIM과 Pictures 아래에만 넣을 수 있게 한다. 내려받기 폴더 등으로는 옮길 수 없다. */
    public val acceptsPhotos: Boolean
        get() = path.startsWith("DCIM/") || path.startsWith("Pictures/")

    public companion object {
        /** [name]으로 새 앨범을 만들 자리. 이름으로 쓸 수 없으면 null. 폴더는 첫 사진이 들어갈 때 생긴다. */
        public fun forNewAlbum(name: String): AlbumFolder? {
            // 점으로 시작하는 폴더는 숨김 폴더가 되어 넣은 사진이 갤러리에서 사라진다.
            val safe = name.replace(FORBIDDEN, " ").trim().trimStart('.').trim().take(MAX_NAME_LENGTH).trim()
            return if (safe.isEmpty()) null else AlbumFolder(MediaStore.VOLUME_EXTERNAL_PRIMARY, "Pictures/$safe/")
        }

        private val FORBIDDEN = Regex("""[\\/:*?"<>|\p{Cntrl}]""")
        private const val MAX_NAME_LENGTH = 60
    }
}

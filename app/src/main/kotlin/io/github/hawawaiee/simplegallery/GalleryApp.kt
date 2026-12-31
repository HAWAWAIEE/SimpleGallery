package io.github.hawawaiee.simplegallery

import android.app.Application
import io.github.hawawaiee.simplegallery.gallery.PhotoCatalog
import io.github.hawawaiee.simplegallery.infra.Infra
import io.github.hawawaiee.simplegallery.media.MediaLibrary
import io.github.hawawaiee.simplegallery.media.PhotoFiles
import io.github.hawawaiee.simplegallery.playlist.PlaylistStore
import io.github.hawawaiee.simplegallery.slideshow.player.SlideshowSettingsStore
import io.github.hawawaiee.simplegallery.ui.PhotoImages

/** 모듈을 조립하는 유일한 곳. 각 모듈은 서로의 구현을 모르고 여기서 받은 인터페이스만 쓴다. */
class AppGraph(app: Application) {
    private val infra = Infra()
    val library = MediaLibrary.create(app, infra)
    val catalog = PhotoCatalog(app, library, PhotoFiles.create(app, infra), PlaylistStore.create(app, infra), infra)
    val slideshowSettings = SlideshowSettingsStore(app, infra)
}

class GalleryApp : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        PhotoImages.install()
        graph = AppGraph(this)
    }
}

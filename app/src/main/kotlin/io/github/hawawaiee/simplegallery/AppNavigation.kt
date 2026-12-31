package io.github.hawawaiee.simplegallery

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.hawawaiee.simplegallery.gallery.CollectionScreen
import io.github.hawawaiee.simplegallery.gallery.FileWorkOverlay
import io.github.hawawaiee.simplegallery.gallery.GalleryNavigator
import io.github.hawawaiee.simplegallery.gallery.HomeScreen
import io.github.hawawaiee.simplegallery.gallery.PhotoSource
import io.github.hawawaiee.simplegallery.gallery.TrashScreen
import io.github.hawawaiee.simplegallery.gallery.ViewerScreen
import io.github.hawawaiee.simplegallery.media.PhotoId
import io.github.hawawaiee.simplegallery.slideshow.core.SlideOrder
import io.github.hawawaiee.simplegallery.slideshow.player.SlideshowScreen
import kotlinx.serialization.Serializable

@Serializable
internal object HomeRoute

@Serializable
internal object TrashRoute

@Serializable
internal data class CollectionRoute(val kind: String, val id: Long)

@Serializable
internal data class ViewerRoute(val kind: String, val id: Long, val photo: Long)

@Serializable
internal data class SlideshowRoute(val kind: String, val id: Long, val random: Boolean)

private fun sourceOf(kind: String, id: Long) = PhotoSource(PhotoSource.Kind.valueOf(kind), id)

@Composable
fun AppNavigation(graph: AppGraph) {
    val nav = rememberNavController()
    val navigator = remember(nav) { RouteNavigator(nav) }
    NavHost(nav, startDestination = HomeRoute) {
        composable<HomeRoute> { HomeScreen(graph.catalog, navigator) }
        composable<CollectionRoute> { entry ->
            val route = entry.toRoute<CollectionRoute>()
            CollectionScreen(sourceOf(route.kind, route.id), graph.catalog, navigator)
        }
        composable<ViewerRoute> { entry ->
            val route = entry.toRoute<ViewerRoute>()
            ViewerScreen(sourceOf(route.kind, route.id), PhotoId(route.photo), graph.catalog, navigator)
        }
        composable<TrashRoute> { TrashScreen(graph.catalog, navigator) }
        composable<SlideshowRoute> { entry ->
            val route = entry.toRoute<SlideshowRoute>()
            val collection by remember(route) { graph.catalog.collection(sourceOf(route.kind, route.id)) }
                .collectAsStateWithLifecycle(initialValue = null)
            SlideshowScreen(
                photos = collection?.photos,
                order = if (route.random) SlideOrder.RANDOM else SlideOrder.SEQUENTIAL,
                settingsStore = graph.slideshowSettings,
                onClose = navigator::back,
            )
        }
    }
    FileWorkOverlay(graph.catalog)
}

private class RouteNavigator(private val nav: NavHostController) : GalleryNavigator {
    override fun openCollection(source: PhotoSource) = go(CollectionRoute(source.kind.name, source.id))

    override fun openPhoto(source: PhotoSource, photo: PhotoId) =
        go(ViewerRoute(source.kind.name, source.id, photo.value))

    override fun playSlideshow(source: PhotoSource, random: Boolean) =
        go(SlideshowRoute(source.kind.name, source.id, random))

    override fun openTrash() = go(TrashRoute)

    override fun back() {
        if (settled) nav.popBackStack()
    }

    private fun go(route: Any) {
        if (settled) nav.navigate(route)
    }

    /** 화면이 바뀌는 도중에 다시 눌러 같은 화면이 두 번 열리거나 첫 화면까지 닫히는 것을 막는다. */
    private val settled: Boolean
        get() = nav.currentBackStackEntry?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) == true
}

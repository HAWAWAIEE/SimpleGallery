package io.github.hawawaiee.simplegallery.gallery

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.hawawaiee.simplegallery.media.Album
import io.github.hawawaiee.simplegallery.media.MediaAccess
import io.github.hawawaiee.simplegallery.ui.ActionIcon
import io.github.hawawaiee.simplegallery.ui.GalleryIcon
import io.github.hawawaiee.simplegallery.ui.MenuEntry
import io.github.hawawaiee.simplegallery.ui.Notice
import io.github.hawawaiee.simplegallery.ui.OverflowMenu
import io.github.hawawaiee.simplegallery.ui.PhotoThumbnail
import io.github.hawawaiee.simplegallery.ui.R as UiR

private enum class Tab(@StringRes val label: Int, @DrawableRes val icon: Int) {
    PHOTOS(R.string.tab_photos, UiR.drawable.ic_photos),
    ALBUMS(R.string.tab_albums, UiR.drawable.ic_albums),
    PLAYLISTS(R.string.tab_playlists, UiR.drawable.ic_slideshow),
}

/** 갤러리의 첫 화면. 사진 접근 권한도 여기서 받는다. */
@Composable
public fun HomeScreen(catalog: PhotoCatalog, navigator: GalleryNavigator) {
    MediaAccessGate(catalog.library) { accessBanner ->
        var tab by rememberSaveable { mutableStateOf(Tab.PHOTOS) }
        val tabStates = rememberSaveableStateHolder()
        val bottomBar = @Composable {
            Column {
                accessBanner()
                NavigationBar {
                    Tab.entries.forEach {
                        NavigationBarItem(
                            selected = tab == it,
                            onClick = { tab = it },
                            icon = { GalleryIcon(it.icon) },
                            label = { Text(stringResource(it.label)) },
                        )
                    }
                }
            }
        }
        tabStates.SaveableStateProvider(tab) {
            when (tab) {
                Tab.PHOTOS ->
                    PhotoScreen(PhotoSource(PhotoSource.Kind.ALL), catalog, navigator, bottomBar = bottomBar)
                Tab.ALBUMS -> TabScaffold(tab, navigator, bottomBar) { AlbumGrid(catalog, navigator, it) }
                Tab.PLAYLISTS -> TabScaffold(tab, navigator, bottomBar) { PlaylistColumn(catalog, navigator, it) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TabScaffold(
    tab: Tab,
    navigator: GalleryNavigator,
    bottomBar: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(title = { Text(stringResource(tab.label)) }, actions = { GalleryMenu(emptyList(), navigator) })
        },
        bottomBar = bottomBar,
        content = content,
    )
}

@Composable
private fun AlbumGrid(catalog: PhotoCatalog, navigator: GalleryNavigator, padding: PaddingValues) {
    val state by catalog.library.state.collectAsStateWithLifecycle()
    val albums = state.ready?.photos?.albums ?: return
    if (albums.isEmpty()) {
        Notice(stringResource(R.string.empty_photos), Modifier.padding(padding))
        return
    }
    LazyVerticalGrid(
        GridCells.Adaptive(150.dp),
        Modifier.padding(padding).fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(albums, key = Album::id) { album ->
            Column(
                Modifier.clip(MaterialTheme.shapes.medium).clickable {
                    navigator.openCollection(PhotoSource(PhotoSource.Kind.ALBUM, album.id))
                },
            ) {
                PhotoThumbnail(album.cover, null, Modifier.aspectRatio(1f).clip(MaterialTheme.shapes.medium))
                NameAndCount(album.name.ifEmpty { stringResource(R.string.unnamed_album) }, album.count, Modifier.padding(6.dp))
            }
        }
    }
}

@Composable
private fun PlaylistColumn(catalog: PhotoCatalog, navigator: GalleryNavigator, padding: PaddingValues) {
    val loaded by catalog.playlists.collectAsStateWithLifecycle(initialValue = null)
    val lists = loaded ?: return
    if (lists.isEmpty()) {
        Notice(
            stringResource(R.string.empty_playlists),
            Modifier.padding(padding),
            stringResource(R.string.empty_playlists_body),
        )
        return
    }
    LazyColumn(Modifier.padding(padding).fillMaxSize()) {
        items(lists, key = { it.playlist.id }) {
            val source = PhotoSource(PhotoSource.Kind.PLAYLIST, it.playlist.id)
            Row(
                Modifier.fillMaxWidth().clickable { navigator.openCollection(source) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val cover = Modifier.size(72.dp).clip(MaterialTheme.shapes.medium)
                if (it.photos.size > 0) {
                    PhotoThumbnail(it.photos[0], null, cover)
                } else {
                    Surface(cover, color = MaterialTheme.colorScheme.surfaceVariant) {
                        Box(contentAlignment = Alignment.Center) { GalleryIcon(UiR.drawable.ic_photos) }
                    }
                }
                NameAndCount(
                    it.playlist.name ?: stringResource(R.string.recent_selection),
                    it.photos.size,
                    Modifier.weight(1f).padding(horizontal = 16.dp),
                )
                ActionIcon(
                    UiR.drawable.ic_shuffle,
                    stringResource(R.string.play_random),
                    { navigator.playSlideshow(source, random = true) },
                    enabled = it.photos.size > 0,
                )
            }
        }
    }
}

@Composable
internal fun NameAndCount(name: String, count: Int, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
        Text(
            stringResource(R.string.photo_count, count),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 첫 화면의 점 세 개 메뉴. [extra]는 그 탭에만 있는 항목이다. */
@Composable
internal fun GalleryMenu(extra: List<MenuEntry>, navigator: GalleryNavigator) {
    val context = LocalContext.current
    val skipConfirmation = MediaAccess.skipConfirmationSettings(context)
    val entries = buildList {
        addAll(extra)
        add(MenuEntry(stringResource(R.string.trash), onClick = navigator::openTrash))
        if (skipConfirmation != null && !MediaAccess.canSkipConfirmation(context)) {
            add(MenuEntry(stringResource(R.string.skip_confirmation)) { context.startActivity(skipConfirmation) })
        }
    }
    OverflowMenu(entries) { open -> ActionIcon(UiR.drawable.ic_more, stringResource(R.string.more), open) }
}

package io.github.hawawaiee.simplegallery.gallery

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.hawawaiee.simplegallery.media.AlbumFolder
import io.github.hawawaiee.simplegallery.ui.GalleryIcon
import io.github.hawawaiee.simplegallery.ui.PhotoThumbnail
import io.github.hawawaiee.simplegallery.ui.R as UiR

/** 사진을 옮기거나 복사할 앨범을 고른다. 사진을 넣을 수 없는 폴더와 지금 있는 앨범([exclude])은 보이지 않는다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AlbumPicker(
    title: String,
    catalog: PhotoCatalog,
    exclude: AlbumFolder?,
    onPick: (AlbumFolder) -> Unit,
    onDismiss: () -> Unit,
) {
    val state by catalog.library.state.collectAsStateWithLifecycle()
    val albums = state.ready?.photos?.albums.orEmpty().filter { it.folder.acceptsPhotos && it.folder != exclude }
    var naming by rememberSaveable { mutableStateOf(false) }
    if (naming) {
        NameDialog(
            stringResource(R.string.new_album),
            stringResource(R.string.album_name),
            "",
            onConfirm = { name -> AlbumFolder.forNewAlbum(name)?.let(onPick) },
            onDismiss,
        )
        return
    }
    ModalBottomSheet(onDismiss) {
        LazyVerticalGrid(
            GridCells.Adaptive(100.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { Text(title, style = MaterialTheme.typography.titleMedium) }
            item {
                Column(Modifier.clip(MaterialTheme.shapes.medium).clickable { naming = true }) {
                    Surface(
                        Modifier.aspectRatio(1f),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) { Box(contentAlignment = Alignment.Center) { GalleryIcon(UiR.drawable.ic_add) } }
                    Text(
                        stringResource(R.string.new_album),
                        Modifier.padding(6.dp),
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
            }
            items(albums, key = { it.id }) { album ->
                Column(Modifier.clip(MaterialTheme.shapes.medium).clickable { onPick(album.folder) }) {
                    PhotoThumbnail(album.cover, null, Modifier.aspectRatio(1f).clip(MaterialTheme.shapes.medium))
                    NameAndCount(
                        album.name.ifEmpty { stringResource(R.string.unnamed_album) },
                        album.count,
                        Modifier.padding(6.dp),
                    )
                }
            }
        }
    }
}

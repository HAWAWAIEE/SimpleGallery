package io.github.hawawaiee.simplegallery.media

import android.app.Application
import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.MediaStore.Images.Media
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.hawawaiee.simplegallery.infra.Infra
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import java.io.File

@RunWith(AndroidJUnit4::class)
class PhotoFilesTest {
    private val provider =
        Robolectric.buildContentProvider(FileProvider::class.java).create(MediaStore.AUTHORITY).get()
    private val files = MediaStoreFiles(
        ApplicationProvider.getApplicationContext<Application>(),
        Infra(main = Dispatchers.Unconfined),
    )
    private val trip = AlbumFolder("external_primary", "Pictures/여행/")

    @Test
    fun `move keeps going after a failure and reports it`() = runBlocking {
        provider.add(1, "a", volume = "external_primary")
        provider.add(2, "b", volume = "sd-card")
        provider.add(3, "c", volume = "external_primary")
        files.move(longArrayOf(1, 2, 99, 3), trip)
        assertEquals(FileWorkResult(FileWorkKind.MOVE, 2, 2, cancelled = false), files.results.first())
        assertEquals("Pictures/여행/", provider.rows.getValue(1)[Media.RELATIVE_PATH])
        assertEquals("DCIM/Camera/", provider.rows.getValue(2)[Media.RELATIVE_PATH])
        assertEquals("Pictures/여행/", provider.rows.getValue(3)[Media.RELATIVE_PATH])
        assertNull(files.work.value)
    }

    @Test
    fun `copy duplicates the content and leaves the original alone`() = runBlocking {
        provider.add(1, "내용")
        files.copy(longArrayOf(1), trip)
        assertEquals(FileWorkResult(FileWorkKind.COPY, 1, 0, cancelled = false), files.results.first())
        val copy = provider.rows.getValue(100)
        assertEquals("Pictures/여행/", copy[Media.RELATIVE_PATH])
        assertEquals("1.jpg", copy[Media.DISPLAY_NAME])
        assertEquals(0, copy[Media.IS_PENDING])
        assertEquals("내용", provider.file(100).readText())
        assertEquals("DCIM/Camera/", provider.rows.getValue(1)[Media.RELATIVE_PATH])
    }

    @Test
    fun `a failed copy leaves nothing behind`() = runBlocking {
        provider.add(1, "a")
        provider.file(1).delete()
        files.copy(longArrayOf(1), trip)
        assertEquals(1, files.results.first().failed)
        assertEquals(setOf(1L), provider.rows.keys)
    }

    @Test
    fun `new album names become safe folders`() {
        assertEquals("Pictures/제주 여행/", AlbumFolder.forNewAlbum(" 제주/여행 ")?.path)
        assertEquals("Pictures/숨김/", AlbumFolder.forNewAlbum("..숨김")?.path)
        assertNull(AlbumFolder.forNewAlbum(" ../ "))
        assertFalse(AlbumFolder("external_primary", "Download/").acceptsPhotos)
    }

    class FileProvider : ContentProvider() {
        val rows = sortedMapOf<Long, MutableMap<String, Any?>>()

        fun file(id: Long) = File(context!!.cacheDir, "$id.bin")

        fun add(id: Long, content: String, volume: String = "external_primary") {
            rows[id] = mutableMapOf(
                Media.DISPLAY_NAME to "$id.jpg",
                Media.MIME_TYPE to "image/jpeg",
                Media.VOLUME_NAME to volume,
                Media.RELATIVE_PATH to "DCIM/Camera/",
            )
            file(id).writeText(content)
        }

        override fun onCreate() = true

        override fun query(uri: Uri, columns: Array<String>?, s: String?, a: Array<String>?, o: String?): Cursor =
            MatrixCursor(columns!!).apply {
                rows[ContentUris.parseId(uri)]?.let { row -> addRow(columns.map(row::get)) }
            }

        override fun insert(uri: Uri, values: ContentValues?): Uri {
            rows[100] = values!!.keySet().associateWithTo(mutableMapOf()) { values.get(it) }
            return PhotoId(100).uri
        }

        override fun update(uri: Uri, values: ContentValues?, s: String?, a: Array<String>?): Int {
            val row = rows[ContentUris.parseId(uri)] ?: return 0
            values!!.keySet().forEach { row[it] = values.get(it) }
            return 1
        }

        override fun delete(uri: Uri, s: String?, a: Array<String>?) =
            if (rows.remove(ContentUris.parseId(uri)) != null) 1 else 0

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor =
            ParcelFileDescriptor.open(file(ContentUris.parseId(uri)), ParcelFileDescriptor.parseMode(mode))

        override fun getType(uri: Uri) = "image/jpeg"
    }
}

package io.github.hawawaiee.simplegallery.media

import android.database.MatrixCursor
import android.provider.MediaStore.Images.Media
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhotoTableTest {
    private fun table(vararg rows: Array<Any?>) = buildPhotoTable(
        MatrixCursor(
            arrayOf(Media._ID, Media.DATE_TAKEN, Media.DATE_MODIFIED, Media.BUCKET_ID, Media.BUCKET_DISPLAY_NAME),
        ).apply { rows.forEach(::addRow) },
    )

    private val table = table(
        arrayOf(1L, 1_000L, 9L, 10L, "Camera"),
        arrayOf(2L, null, 5L, 20L, "Download"),
        arrayOf(3L, 3_000L, 9L, 10L, "Camera"),
        arrayOf(4L, 0L, 2L, 30L, null),
    )

    @Test
    fun `newest first and missing capture time falls back to modified time`() {
        assertArrayEquals(longArrayOf(2, 3, 4, 1), table.all.toIdArray())
        assertEquals(5_000L, table.all.takenAtMillis(0))
    }

    @Test
    fun `albums are ordered by their newest photo`() {
        assertEquals(
            listOf(
                Album(20, "Download", 1, PhotoId(2)),
                Album(10, "Camera", 2, PhotoId(3)),
                Album(30, "", 1, PhotoId(4)),
            ),
            table.albums,
        )
        assertArrayEquals(longArrayOf(3, 1), table.album(10).toIdArray())
        assertEquals(0, table.album(99).size)
    }

    @Test
    fun `pick keeps the given order and drops deleted photos`() {
        val picked = table.pick(longArrayOf(1, 77, 2))
        assertArrayEquals(longArrayOf(1, 2), picked.toIdArray())
        assertEquals(1, picked.indexOf(PhotoId(2)))
        assertEquals(-1, picked.indexOf(PhotoId(3)))
    }

    @Test
    fun `handles a large library`() {
        val size = 100_000
        val big = PhotoTable(
            LongArray(size) { it.toLong() },
            LongArray(size),
            LongArray(size) { it % 50L },
            emptyMap(),
        )
        assertEquals(size, big.pick(LongArray(size) { it.toLong() }).size)
        assertEquals(size / 50, big.album(7).size)
    }
}

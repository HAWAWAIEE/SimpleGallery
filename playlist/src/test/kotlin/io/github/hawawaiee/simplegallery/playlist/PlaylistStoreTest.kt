package io.github.hawawaiee.simplegallery.playlist

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.hawawaiee.simplegallery.infra.Infra
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlaylistStoreTest {
    private val db = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext(),
        PlaylistDatabase::class.java,
    ).build()
    private val store: PlaylistStore = RoomPlaylistStore(db, Infra())

    @After
    fun close() = db.close()

    private suspend fun all() = store.playlists.first()

    @Test
    fun `keeps insertion order and ignores duplicates`() = runBlocking {
        val id = store.create("가족", longArrayOf(5, 1, 9))
        store.addPhotos(id, longArrayOf(1, 2))
        assertArrayEquals(longArrayOf(5, 1, 9, 2), all().single().photoIds)
    }

    @Test
    fun `removes photos beyond the sqlite variable limit`() = runBlocking {
        val id = store.create("많음", LongArray(40_000) { it.toLong() })
        store.removePhotos(id, LongArray(39_999) { it.toLong() })
        assertArrayEquals(longArrayOf(39_999), all().single().photoIds)
    }

    @Test
    fun `recent selection is replaced and listed first`() = runBlocking {
        store.saveRecentSelection(longArrayOf(1))
        store.create("여행", longArrayOf(3))
        store.create("빈 묶음", longArrayOf())
        store.saveRecentSelection(longArrayOf(2, 4))
        val lists = all()
        assertEquals(listOf(null, "빈 묶음", "여행"), lists.map { it.name })
        assertArrayEquals(longArrayOf(2, 4), lists[0].photoIds)
        assertEquals(0, lists[1].photoIds.size)
    }

    @Test
    fun `rename and delete`() = runBlocking {
        val id = store.create("a", longArrayOf(1))
        store.rename(id, "b")
        assertEquals("b", all().single().name)
        store.delete(id)
        assertEquals(0, all().size)
        store.addPhotos(id, longArrayOf(1)) // 지워진 묶음에 담아도 죽지 않는다
        assertEquals(0, all().size)
    }
}

package io.github.hawawaiee.simplegallery.playlist

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "playlist")
internal data class PlaylistRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** null은 "최근 선택" 한 개뿐이다. */
    val name: String?,
)

@Entity(
    tableName = "playlist_photo",
    foreignKeys = [
        ForeignKey(PlaylistRow::class, ["id"], ["playlist_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("playlist_id", "photo_id", unique = true)],
)
internal data class PlaylistPhotoRow(
    /** 담은 순서. */
    @PrimaryKey(autoGenerate = true) val seq: Long = 0,
    @ColumnInfo("playlist_id") val playlistId: Long,
    @ColumnInfo("photo_id") val photoId: Long,
)

/** 조인 결과 한 줄. 빈 묶음도 보이도록 [photoId]는 null일 수 있다. */
internal class PlaylistEntry(val id: Long, val name: String?, @ColumnInfo("photo_id") val photoId: Long?)

@Dao
internal interface PlaylistDao {
    @Query(
        """
        SELECT p.id, p.name, i.photo_id FROM playlist p
        LEFT JOIN playlist_photo i ON i.playlist_id = p.id
        ORDER BY p.name IS NOT NULL, p.id DESC, i.seq
        """,
    )
    fun observeEntries(): Flow<List<PlaylistEntry>>

    @Insert
    suspend fun insert(playlist: PlaylistRow): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPhotos(photos: List<PlaylistPhotoRow>)

    @Query("UPDATE playlist SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM playlist WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM playlist WHERE name IS NULL")
    suspend fun deleteRecentSelection()

    @Query("DELETE FROM playlist_photo WHERE playlist_id = :id AND photo_id IN (:photoIds)")
    suspend fun deletePhotos(id: Long, photoIds: LongArray)

    @Query("SELECT EXISTS(SELECT 1 FROM playlist WHERE id = :id)")
    suspend fun exists(id: Long): Boolean
}

@Database(entities = [PlaylistRow::class, PlaylistPhotoRow::class], version = 1)
internal abstract class PlaylistDatabase : RoomDatabase() {
    abstract fun dao(): PlaylistDao

    companion object {
        fun open(context: Context): PlaylistDatabase =
            Room.databaseBuilder(context, PlaylistDatabase::class.java, "playlists.db").build()
    }
}

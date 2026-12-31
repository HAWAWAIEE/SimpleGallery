package io.github.hawawaiee.simplegallery

import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.MediaStore.Images.Media
import java.io.File
import java.io.FileNotFoundException

/** 진짜 MediaStore 자리에 끼우는 가짜 저장소. 사진마다 번호가 적힌 색깔 그림을 내준다. */
class FakeMediaProvider : ContentProvider() {
    val broken = mutableSetOf<Long>()
    var photoCount = 24

    override fun onCreate() = true

    override fun query(uri: Uri, columns: Array<String>?, s: String?, a: Array<String>?, o: String?): Cursor {
        val single = uri.lastPathSegment?.toLongOrNull()
        return rows(columns!!, if (single != null) single..single else 1L..photoCount)
    }

    /** 휴지통만 달라는 조회. */
    override fun query(uri: Uri, columns: Array<String>?, args: Bundle?, signal: CancellationSignal?): Cursor =
        if (args?.getInt(MediaStore.QUERY_ARG_MATCH_TRASHED) == MediaStore.MATCH_ONLY) {
            rows(columns!!, 30L..33L)
        } else {
            query(uri, columns, null, null, null)
        }

    private fun rows(columns: Array<String>, ids: LongRange) = MatrixCursor(columns).apply {
        for (id in ids) addRow(columns.map { valueOf(it, id) })
    }

    private fun valueOf(column: String, id: Long): Any? = when (column) {
        Media._ID -> id
        Media.DATE_TAKEN -> 1_790_000_000_000 - (id - 1) / 4 * 10 * 86_400_000 - id * 1000 // 열흘마다 네 장
        Media.DATE_MODIFIED -> 1_790_000_000L
        Media.BUCKET_ID -> id % 3
        Media.BUCKET_DISPLAY_NAME -> listOf("Camera", "Download", "Screenshots")[(id % 3).toInt()]
        Media.DISPLAY_NAME -> "photo_$id.png"
        Media.VOLUME_NAME -> "external_primary"
        Media.RELATIVE_PATH -> listOf("DCIM/Camera/", "Download/", "DCIM/Screenshots/")[(id % 3).toInt()]
        Media.SIZE -> 1_234_567L
        Media.WIDTH -> 400
        Media.HEIGHT -> 300
        Media.MIME_TYPE -> "image/png"
        else -> null
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val id = ContentUris.parseId(uri)
        if (id in broken) throw FileNotFoundException("broken $id")
        val file = File(context!!.cacheDir, "photo_$id.png")
        if (!file.exists()) {
            val bitmap = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888)
            Canvas(bitmap).apply {
                drawColor(colorOf(id))
                drawText("$id", 140f, 200f, Paint().apply { textSize = 140f; color = Color.WHITE })
            }
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri) = "image/png"

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, s: String?, a: Array<String>?) = 0

    override fun update(uri: Uri, values: ContentValues?, s: String?, a: Array<String>?) = 0

    companion object {
        fun colorOf(id: Long): Int = Color.HSVToColor(floatArrayOf(id * 47f % 360, 0.55f, 0.85f))
    }
}

package io.github.hawawaiee.simplegallery.gallery

import androidx.collection.LongSet
import androidx.collection.MutableLongSet
import androidx.collection.emptyLongSet
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import io.github.hawawaiee.simplegallery.media.PhotoId
import io.github.hawawaiee.simplegallery.media.PhotoList

/**
 * 고른 사진들. ViewModel이라 화면을 돌려도 유지된다.
 *
 * 수만 장을 골라도 빠르도록 원시 long 집합을 쓰고, 바뀔 때마다 새 집합으로 교체한다.
 */
internal class Selection : ViewModel() {
    private var ids by mutableStateOf<LongSet>(emptyLongSet())
    private var beforeDrag: LongSet = emptyLongSet()

    val size: Int get() = ids.size
    val active: Boolean get() = ids.isNotEmpty()

    operator fun contains(id: PhotoId): Boolean = id.value in ids

    fun toggle(id: PhotoId) {
        ids = ids.copy().apply { if (!remove(id.value)) add(id.value) }
    }

    fun clear() {
        ids = emptyLongSet()
    }

    fun selectAll(photos: PhotoList) {
        ids = MutableLongSet(photos.size).apply { for (i in 0 until photos.size) add(photos[i].value) }
    }

    fun beginDrag() {
        beforeDrag = ids
    }

    /** 끌기 시작한 사진부터 지금 손가락이 있는 사진까지 고른다. 되돌아오면 그만큼 다시 풀린다. */
    fun dragOver(photos: PhotoList, from: Int, to: Int) {
        ids = beforeDrag.copy().apply {
            for (i in minOf(from, to)..maxOf(from, to)) add(photos[i].value)
        }
    }

    /** 목록에서 사라진 사진을 선택에서도 뺀다. */
    fun retain(photos: PhotoList) {
        if (!active) return
        val kept = idsIn(photos)
        if (kept.size != ids.size) ids = MutableLongSet(kept.size).apply { addAll(kept) }
    }

    /** 고른 사진을 [photos]에 놓인 순서대로. */
    fun idsIn(photos: PhotoList): LongArray {
        val result = LongArray(minOf(ids.size, photos.size))
        var n = 0
        for (i in 0 until photos.size) {
            val id = photos[i].value
            if (id in ids) result[n++] = id
        }
        return result.copyOf(n)
    }

    private fun LongSet.copy() = MutableLongSet(size + 1).also { it.addAll(this) }
}

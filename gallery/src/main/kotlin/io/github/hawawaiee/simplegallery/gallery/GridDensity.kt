package io.github.hawawaiee.simplegallery.gallery

import android.content.Context
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.hawawaiee.simplegallery.infra.Infra
import io.github.hawawaiee.simplegallery.infra.SettingsCodec
import io.github.hawawaiee.simplegallery.infra.SettingsFile
import kotlinx.coroutines.flow.Flow

/** 사진 목록의 확대 단계. 작게 볼수록 날짜도 크게 묶는다. */
internal enum class GridDensity(val minCell: Dp, val unit: DateUnit) {
    LARGE(170.dp, DateUnit.DAY),
    MEDIUM(108.dp, DateUnit.DAY),
    SMALL(76.dp, DateUnit.MONTH),
    TINY(52.dp, DateUnit.MONTH);

    fun zoomedIn(): GridDensity = entries[(ordinal - 1).coerceAtLeast(0)]

    fun zoomedOut(): GridDensity = entries[(ordinal + 1).coerceAtMost(entries.lastIndex)]
}

/** 마지막으로 고른 확대 단계를 기억한다. */
internal class GridDensityStore(context: Context, infra: Infra) {
    private val file = SettingsFile(context, infra, "grid_density.txt", Codec)
    val density: Flow<GridDensity> = file.values

    fun set(density: GridDensity) = file.update { density }

    private object Codec : SettingsCodec<GridDensity> {
        override val default = GridDensity.MEDIUM

        override fun encode(value: GridDensity) = value.name

        override fun decode(text: String) = GridDensity.entries.firstOrNull { it.name == text }
    }
}

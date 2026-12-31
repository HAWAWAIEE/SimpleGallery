package io.github.hawawaiee.simplegallery.slideshow.player

import android.content.pm.ActivityInfo
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.hawawaiee.simplegallery.media.PhotoList
import io.github.hawawaiee.simplegallery.slideshow.core.SlideDeck
import io.github.hawawaiee.simplegallery.slideshow.core.SlideOrder
import io.github.hawawaiee.simplegallery.slideshow.core.SlideshowSettings
import io.github.hawawaiee.simplegallery.ui.ActionIcon
import io.github.hawawaiee.simplegallery.ui.Notice
import io.github.hawawaiee.simplegallery.ui.PhotoImages
import io.github.hawawaiee.simplegallery.ui.findActivity
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.random.Random
import io.github.hawawaiee.simplegallery.ui.R as UiR

/**
 * 슬라이드쇼 재생기의 진입점.
 *
 * @param photos 재생할 사진. null이면 아직 불러오는 중이다.
 */
@Composable
public fun SlideshowScreen(
    photos: PhotoList?,
    order: SlideOrder,
    settingsStore: SlideshowSettingsStore,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings by settingsStore.settings.collectAsStateWithLifecycle(initialValue = null)
    val loadedSettings = settings
    Surface(modifier.fillMaxSize(), color = Color.Black, contentColor = Color.White) {
        FullScreenEffect(landscape = loadedSettings?.landscape == true)
        when {
            photos == null || loadedSettings == null -> Loading()
            photos.size == 0 -> CloseableNotice(
                stringResource(R.string.slideshow_empty),
                stringResource(R.string.slideshow_empty_body),
                onClose,
            )
            else -> Player(photos, order, loadedSettings, settingsStore, onClose)
        }
    }
}

@Composable
private fun Player(
    latestPhotos: PhotoList,
    order: SlideOrder,
    settings: SlideshowSettings,
    settingsStore: SlideshowSettingsStore,
    onClose: () -> Unit,
) {
    // 재생 도중 새 사진이 찍혀도 순서가 흔들리지 않도록 시작할 때의 목록으로 끝까지 재생한다.
    val photos = remember { latestPhotos }
    val seed = rememberSaveable { Random.nextLong() }
    var position by rememberSaveable { mutableLongStateOf(0L) }
    var playing by rememberSaveable { mutableStateOf(true) }
    var controlsVisible by rememberSaveable { mutableStateOf(true) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var unreadable by remember { mutableStateOf(false) }

    val deck = remember(photos, order, seed) { SlideDeck(photos.size, order, seed) }
    val stage = remember { SlideStage() }
    val currentSettings by rememberUpdatedState(settings)
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    fun move(step: Int) {
        position = (position + step).coerceAtLeast(0)
    }

    if (unreadable) {
        CloseableNotice(
            stringResource(R.string.slideshow_unreadable),
            stringResource(R.string.slideshow_unreadable_body),
            onClose,
        )
        return
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        var direction by remember { mutableStateOf(1) }

        suspend fun load(target: Long) = PhotoImages.load(context, photos[deck.indexAt(target)], width, height)

        // 1단계: 위치가 바뀌면 사진을 읽어 무대에 올린다. 다 읽을 때까지 이전 사진이 그대로 남아 있다.
        LaunchedEffect(position, width, height) {
            val target = position
            var candidate = target
            var painter = load(candidate)
            var failures = 0
            while (painter == null) {
                if (++failures >= photos.size) {
                    unreadable = true
                    return@LaunchedEffect
                }
                if (candidate == 0L) direction = 1
                candidate += direction
                painter = load(candidate)
            }
            if (candidate != target) {
                // 읽을 수 없는 사진은 건너뛴다. 위치를 옮기면 이 단계가 새 위치에서 다시 시작된다.
                position = candidate
                return@LaunchedEffect
            }
            val shown = stage.current
            if (shown?.position == target) {
                shown.painter = painter
                stage.settle()
            } else {
                stage.show(Slide(target, painter, currentSettings.transition.resolve(seed, target)))
            }
            load(target + 1) // 다음 사진을 메모리 캐시에 올려 둔다
        }

        // 2단계: 무대의 사진이 자리 잡으면 정해진 시간 동안 머문 뒤 넘긴다. 앱이 가려지면 멈춘다.
        val slide = stage.current
        LaunchedEffect(slide?.position, stage.leaving == null, playing, settingsOpen, settings.intervalMillis) {
            if (slide == null || stage.leaving != null || !playing || settingsOpen || photos.size < 2) return@LaunchedEffect
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                stage.dwell(slide, settings.intervalMillis)
                // 다음 사진을 읽는 사이 앱을 나갔다 와도 두 번 넘기지 않는다.
                if (position == slide.position) {
                    direction = 1
                    move(1)
                }
            }
        }

        SlideStageView(
            stage,
            settings.fit,
            stringResource(R.string.slideshow_photo),
            Modifier
                .pointerInput(Unit) { detectTapGestures { controlsVisible = !controlsVisible } }
                .pointerInput(Unit) {
                    var dragged = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragged = 0f },
                        onDragEnd = {
                            if (abs(dragged) > SWIPE_THRESHOLD.toPx()) {
                                direction = if (dragged < 0) 1 else -1
                                move(direction)
                            }
                        },
                    ) { _, amount -> dragged += amount }
                },
        )

        if (stage.current == null) Loading()

        if (settings.showProgress && photos.size > 1) {
            Box(
                Modifier.fillMaxWidth().height(3.dp).drawBehind {
                    drawRect(Color.White.copy(alpha = 0.2f))
                    drawRect(Color.White, size = size.copy(width = size.width * (stage.current?.dwell ?: 0f)))
                },
            )
        }

        LaunchedEffect(controlsVisible, playing, settingsOpen, position) {
            if (controlsVisible && playing && !settingsOpen) {
                delay(CONTROLS_TIMEOUT_MILLIS)
                controlsVisible = false
            }
        }
        AnimatedVisibility(controlsVisible, enter = fadeIn(), exit = fadeOut()) {
            Controls(
                count = photos.size,
                playing = playing,
                landscape = settings.landscape,
                canGoBack = position > 0,
                onClose = onClose,
                onTogglePlay = { playing = !playing },
                onPrevious = { direction = -1; move(-1) },
                onNext = { direction = 1; move(1) },
                onToggleLandscape = { settingsStore.update { it.copy(landscape = !it.landscape) } },
                onSettings = { settingsOpen = true },
            )
        }
    }

    if (settingsOpen) {
        SlideshowSettingsSheet(settings, settingsStore, onDismiss = { settingsOpen = false })
    }
}

@Composable
private fun Controls(
    count: Int,
    playing: Boolean,
    landscape: Boolean,
    canGoBack: Boolean,
    onClose: () -> Unit,
    onTogglePlay: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleLandscape: () -> Unit,
    onSettings: () -> Unit,
) {
    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp)) {
        Row(
            Modifier.fillMaxWidth().align(Alignment.TopCenter).background(ScrimColor, CircleShape).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ActionIcon(UiR.drawable.ic_close, stringResource(R.string.slideshow_close), onClose)
            Text(
                stringResource(R.string.slideshow_count, count),
                Modifier.weight(1f).padding(horizontal = 8.dp),
                style = MaterialTheme.typography.labelLarge,
            )
            ActionIcon(
                UiR.drawable.ic_rotate,
                stringResource(R.string.slideshow_rotate),
                onToggleLandscape,
                tint = if (landscape) MaterialTheme.colorScheme.inversePrimary else null,
            )
            ActionIcon(UiR.drawable.ic_settings, stringResource(R.string.slideshow_settings), onSettings)
        }
        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp).background(ScrimColor, CircleShape).padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ActionIcon(
                UiR.drawable.ic_previous,
                stringResource(R.string.slideshow_previous),
                onPrevious,
                enabled = canGoBack && count > 1,
            )
            ActionIcon(
                if (playing) UiR.drawable.ic_pause else UiR.drawable.ic_play,
                stringResource(if (playing) R.string.slideshow_pause else R.string.slideshow_play),
                onTogglePlay,
                Modifier.size(56.dp),
            )
            ActionIcon(UiR.drawable.ic_next, stringResource(R.string.slideshow_next), onNext, enabled = count > 1)
        }
    }
}

/** 재생하는 동안 시스템 막대를 숨기고 화면을 켜 둔다. 화면을 떠나면 모두 원래대로 돌린다. */
@Composable
private fun FullScreenEffect(landscape: Boolean) {
    val view = LocalView.current
    val activity = LocalContext.current.findActivity() ?: return
    DisposableEffect(view, activity) {
        val bars = WindowCompat.getInsetsController(activity.window, view)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = false
            bars.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    DisposableEffect(activity, landscape) {
        if (landscape) activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose { activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White) }
}

@Composable
private fun CloseableNotice(title: String, body: String, onClose: () -> Unit) {
    Notice(title, body = body) {
        TextButton(onClose) { Text(stringResource(R.string.slideshow_close), color = Color.White) }
    }
}

private val ScrimColor = Color.Black.copy(alpha = 0.55f)
private val SWIPE_THRESHOLD = 48.dp
private const val CONTROLS_TIMEOUT_MILLIS = 3_000L

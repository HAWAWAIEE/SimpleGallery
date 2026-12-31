package io.github.hawawaiee.simplegallery

import android.Manifest.permission.READ_MEDIA_IMAGES
import android.app.Application
import android.graphics.Bitmap
import android.os.Looper
import android.provider.MediaStore
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.decode.BitmapFactoryDecoder
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** 앱 전체를 가짜 사진 저장소 위에서 띄워 사용자가 하는 순서대로 눌러 본다. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class GalleryFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private lateinit var media: FakeMediaProvider
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun setUp() {
        // Robolectric의 네이티브 그래픽은 메인 스레드에서 먼저 불러와야 한다. 사진 읽기 스레드가 먼저 부르면 JVM이 죽는다.
        Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).copyPixelsToBuffer(java.nio.ByteBuffer.allocate(4))
        media = Robolectric.buildContentProvider(FakeMediaProvider::class.java).create(MediaStore.AUTHORITY).get()
        // Robolectric에는 앱이 쓰는 ImageDecoder의 파일 읽기가 구현되어 있지 않아 BitmapFactory로 바꿔 읽는다.
        SingletonImageLoader.setUnsafe { context ->
            ImageLoader.Builder(context).components { add(BitmapFactoryDecoder.Factory()) }.build()
        }
    }

    @After
    fun tearDown() {
        scenario?.close()
    }

    private fun launch(granted: Boolean = true) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        if (granted) shadowOf(app).grantPermissions(READ_MEDIA_IMAGES)
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun waitForPhotos(atLeast: Int = 6) = compose.waitUntil(10_000) {
        compose.onAllNodes(hasContentDescription("사진")).fetchSemanticsNodes().size >= atLeast
    }

    private fun waitForText(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun shot(name: String): Bitmap = save(compose.onRoot().captureToImage().asAndroidBitmap(), name)

    private fun shotOf(node: SemanticsMatcher, name: String) =
        save(compose.onNode(node).captureToImage().asAndroidBitmap(), name)

    private fun save(bitmap: Bitmap, name: String): Bitmap {
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return bitmap
    }

    private fun centerColor(name: String) = shot(name).run { getPixel(width / 2, height / 2 - height / 10) }

    private fun selectPhotos(vararg indexes: Int) {
        compose.onAllNodesWithContentDescription("사진")[indexes[0]].performTouchInput { longClick() }
        indexes.drop(1).forEach { compose.onAllNodesWithContentDescription("사진")[it].performClick() }
        compose.onNodeWithText("${indexes.size}장 선택").assertIsDisplayed()
    }

    @Test
    fun `asks for permission first`() {
        launch(granted = false)
        waitForText("권한 허용")
        shot("permission")
    }

    @Test
    fun `selected photos play as a slideshow that keeps advancing`() {
        launch()
        waitForPhotos()
        repeat(20) { step() } // 썸네일이 다 그려질 시간
        shot("photos")
        selectPhotos(0, 2, 4)
        shot("selection")

        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("랜덤 재생").performClick()
        repeat(40) { step() }
        waitForSlideManually()
        compose.onNodeWithText("3장").assertIsDisplayed()

        // 전환 중에 섞인 색은 건너뛰고, 자리 잡은 사진만 나온 순서대로 적는다.
        val chosen = listOf(1L, 3L, 5L).map(FakeMediaProvider::colorOf)
        val shown = mutableListOf<Int>()
        var polls = 0
        while (shown.size < 9 && polls++ < 200) {
            val color = centerColor("slideshow")
            if (color in chosen && color != shown.lastOrNull()) shown += color
            repeat(5) { step() }
        }
        assertEquals("계속 넘어가야 한다", 9, shown.size)
        shown.chunked(3).forEach { assertEquals("한 바퀴에 모두 한 번씩", chosen.toSet(), it.toSet()) }
    }

    /** 시계를 손으로 돌리는 동안에도 백그라운드 스레드의 사진 읽기가 끝날 시간을 준다. */
    private fun step() {
        Thread.sleep(15)
        shadowOf(Looper.getMainLooper()).idle() // 읽기가 끝나 메인 스레드로 돌아온 결과를 처리한다
        compose.mainClock.advanceTimeBy(50)
    }

    private fun waitForSlideManually() {
        repeat(200) {
            if (compose.onAllNodes(hasContentDescription("슬라이드쇼 사진")).fetchSemanticsNodes().isNotEmpty()) return
            step()
        }
        error("슬라이드쇼가 시작되지 않음")
    }

    @Test
    fun `unreadable photos are skipped and an all broken show says so`() {
        launch()
        waitForPhotos()
        media.broken += 1L..24L
        selectPhotos(0, 1)
        compose.onNodeWithText("랜덤 재생").performClick()
        waitForText("사진을 열 수 없습니다")
        shot("unreadable")
    }

    @Test
    fun `albums and viewer open`() {
        launch()
        waitForPhotos()
        compose.onNodeWithText("앨범").performClick()
        waitForText("Camera")
        repeat(20) { step() }
        shot("albums")
        compose.onNodeWithText("Camera").performClick()
        waitForPhotos(atLeast = 3)
        compose.onAllNodesWithContentDescription("사진")[0].performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText("정보")).fetchSemanticsNodes().isNotEmpty()
        }
        repeat(20) { step() }
        shot("viewer")
        compose.onNodeWithText("정보").performClick()
        waitForText("DCIM/Camera/")
    }

    @Test
    fun `slideshow settings can be changed while playing`() {
        launch()
        waitForPhotos()
        selectPhotos(0, 1, 2)
        // 재생 중에는 화면이 쉬지 않고 움직이므로 시계를 손으로 돌린다.
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("더보기").performClick()
        repeat(20) { step() }
        compose.onNodeWithText("순서대로").performClick()
        waitForSlideManually()
        compose.onNodeWithContentDescription("슬라이드쇼 설정").performClick()
        repeat(30) { step() }
        compose.onNodeWithText("켄 번즈").performClick()
        repeat(40) { step() }
        compose.onNodeWithText("10초").performClick()
        repeat(40) { step() }
        compose.onNodeWithText("켄 번즈").assertIsSelected()
        compose.onNodeWithText("10초").assertIsSelected()
        shotOf(isDialog(), "settings")
    }

    @Test
    fun `slideshow survives screen rotation`() {
        launch()
        waitForPhotos()
        selectPhotos(0, 1, 2)
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("더보기").performClick()
        repeat(20) { step() }
        compose.onNodeWithText("순서대로").performClick()
        waitForSlideManually()
        compose.onNodeWithContentDescription("일시정지").performClick()
        compose.onNodeWithContentDescription("다음 사진").performClick()
        repeat(30) { step() }
        assertEquals(FakeMediaProvider.colorOf(2), centerColor("before_rotation"))
        scenario!!.recreate()
        waitForSlideManually()
        repeat(10) { step() }
        assertEquals(FakeMediaProvider.colorOf(2), centerColor("after_rotation"))
        compose.onNodeWithContentDescription("재생").assertIsDisplayed()
    }

    @Test
    fun `date header selects the whole day and select all covers everything`() {
        launch()
        waitForPhotos()
        selectPhotos(0)
        compose.onAllNodes(hasContentDescription("사진 모두 선택", substring = true))[0].performClick()
        compose.onNodeWithText("4장 선택").assertIsDisplayed()
        compose.onNodeWithContentDescription("전체 선택").performClick()
        compose.onNodeWithText("24장 선택").assertIsDisplayed()
        compose.onNodeWithContentDescription("전체 해제").performClick()
        compose.onNodeWithContentDescription("선택 끝내기").performClick()
        compose.onNodeWithText("앨범").assertIsDisplayed()
    }

    @Test
    fun `dragging selects across days without counting date rows`() {
        launch()
        waitForPhotos()
        val centers = (0..5).map { compose.onAllNodesWithContentDescription("사진")[it].fetchSemanticsNode().boundsInRoot.center }
        compose.onRoot().performTouchInput {
            down(centers[1])
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            moveTo(centers[1] + Offset(2f, 0f))
            moveTo(centers[3])
            moveTo(centers[5])
            up()
        }
        compose.onNodeWithText("5장 선택").assertIsDisplayed() // 2번째부터 6번째까지
    }

    @Test
    fun `pinching changes the photo size`() {
        launch()
        waitForPhotos()
        fun width() = compose.onAllNodesWithContentDescription("사진")[0].fetchSemanticsNode().size.width
        val before = width()
        compose.onRoot().performTouchInput {
            pinch(center - Offset(100f, 0f), center - Offset(300f, 0f), center + Offset(100f, 0f), center + Offset(300f, 0f))
        }
        compose.waitUntil(10_000) { width() > before }
        val large = width()
        compose.onRoot().performTouchInput {
            pinch(center - Offset(400f, 0f), center - Offset(60f, 0f), center + Offset(400f, 0f), center + Offset(60f, 0f))
        }
        compose.waitUntil(10_000) { width() < before }
        assertTrue(large > before)
        repeat(20) { step() }
        shot("tiny")
    }

    @Test
    fun `move offers only albums that accept photos`() {
        launch()
        waitForPhotos()
        selectPhotos(0, 1)
        compose.onNodeWithText("더보기").performClick()
        shotOf(isPopup(), "more_menu")
        compose.onNodeWithText("앨범으로 이동").performClick()
        waitForText("새 앨범")
        compose.onNodeWithText("Camera").assertIsDisplayed()
        compose.onNodeWithText("Screenshots").assertIsDisplayed()
        compose.onNodeWithText("Download").assertDoesNotExist()
        repeat(20) { step() }
        shotOf(isDialog(), "album_picker")
    }

    @Test
    fun `trash lists deleted photos`() {
        launch()
        waitForPhotos()
        compose.onNodeWithContentDescription("더보기").performClick()
        compose.onNodeWithText("휴지통").performClick()
        waitForText("비우기")
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasContentDescription("사진")).fetchSemanticsNodes().size == 4
        }
        compose.onAllNodesWithContentDescription("사진")[1].performClick()
        compose.onNodeWithText("복원").assertIsEnabled()
        repeat(20) { step() }
        shot("trash")
    }
}

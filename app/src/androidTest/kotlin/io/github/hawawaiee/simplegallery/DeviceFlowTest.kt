package io.github.hawawaiee.simplegallery

import android.Manifest.permission.ACCESS_MEDIA_LOCATION
import android.Manifest.permission.READ_EXTERNAL_STORAGE
import android.Manifest.permission.READ_MEDIA_IMAGES
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.MediaStore.Images.Media
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 진짜 안드로이드의 MediaStore와 이미지 디코더로 핵심 흐름을 확인한다. */
@RunWith(AndroidJUnit4::class)
class DeviceFlowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val resolver = instrumentation.targetContext.contentResolver
    private val inserted = (1..PHOTOS).map(::insertPhoto)
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun launch() {
        val app = instrumentation.targetContext.packageName
        val read = if (Build.VERSION.SDK_INT >= 33) READ_MEDIA_IMAGES else READ_EXTERNAL_STORAGE
        listOf(read, ACCESS_MEDIA_LOCATION).forEach { instrumentation.uiAutomation.grantRuntimePermission(app, it) }
        // 시스템 확인 창은 앱 밖의 화면이라 누를 수 없다. 사용자가 '확인 창 없이'를 켠 상태로 실제 파일 작업을 확인한다.
        shell("appops set $app MANAGE_MEDIA allow")
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun cleanUp() {
        scenario.close()
        inserted.forEach { resolver.delete(it, null, null) }
        resolver.delete(Media.EXTERNAL_CONTENT_URI, "${Media.RELATIVE_PATH} = ?", arrayOf(NEW_ALBUM_PATH))
    }

    private fun insertPhoto(number: Int) = resolver.insert(
        Media.EXTERNAL_CONTENT_URI,
        ContentValues().apply {
            put(Media.DISPLAY_NAME, "device_test_$number.jpg")
            put(Media.MIME_TYPE, "image/jpeg")
            put(Media.RELATIVE_PATH, "Pictures/DeviceTest")
        },
    )!!.also { uri ->
        val bitmap = Bitmap.createBitmap(1600, 1200, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply {
            drawColor(Color.HSVToColor(floatArrayOf(number * 53f % 360, 0.6f, 0.8f)))
            drawText("$number", 650f, 780f, Paint().apply { textSize = 500f; color = Color.WHITE })
        }
        resolver.openOutputStream(uri)!!.use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }

    /** 공용 폴더에 저장하면 갤러리에 새 사진으로 나타나 목록이 밀리므로 임시 폴더에 둔다. */
    private fun shot(name: String) = shell("screencap -p /data/local/tmp/shot_$name.png")

    private fun shell(command: String) {
        val result = instrumentation.uiAutomation.executeShellCommand(command)
        ParcelFileDescriptor.AutoCloseInputStream(result).use { it.readBytes() }
    }

    /** 재생 중이거나 커서가 깜빡이면 화면이 쉬지 않는다. 그동안은 시계를 손으로 돌리며 기다린다. */
    private fun waitWithClock(timeoutMillis: Long = 20_000, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (!condition()) {
            if (System.currentTimeMillis() > deadline) {
                shot("failure")
                error("시간 안에 조건을 만족하지 못함. 화면의 글자: ${visibleTexts()}")
            }
            Thread.sleep(16)
            compose.mainClock.advanceTimeBy(16)
        }
    }

    /** 화면 전환과 썸네일 읽기가 끝날 시간을 준다. */
    private fun settle() = repeat(60) { Thread.sleep(16); compose.mainClock.advanceTimeBy(16) }

    private fun visibleTexts(): List<String> =
        compose.onAllNodes(SemanticsMatcher("전체") { true }).fetchSemanticsNodes().flatMap { node ->
            node.config.getOrElse(SemanticsProperties.Text) { emptyList() }.map { it.text } +
                node.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }.map { "[$it]" }
        }

    private fun exists(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    private fun described(label: String) =
        compose.onAllNodes(hasContentDescription(label)).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun chosenPhotosAreSavedAndPlayedAsARandomSlideshow() {
        compose.mainClock.autoAdvance = false
        waitWithClock { described("사진") }
        settle()
        shot("1_photos")

        compose.onAllNodesWithContentDescription("사진")[0].performTouchInput { longClick() }
        compose.onAllNodesWithContentDescription("사진")[2].performClick()
        compose.onAllNodesWithContentDescription("사진")[3].performClick()
        waitWithClock { exists("3장 선택") }
        shot("2_selection")

        compose.onNodeWithText("모음에 담기").performClick()
        waitWithClock { exists("새 모음 만들기") }
        compose.onNodeWithText("새 모음 만들기").performClick()
        waitWithClock { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasSetTextAction()).performTextInput("가족 사진")
        waitWithClock { exists("가족 사진") }
        compose.onNodeWithText("확인").performClick()
        waitWithClock { !exists("3장 선택") && exists("앨범") }

        compose.onNodeWithText("슬라이드쇼").performClick()
        waitWithClock { exists("가족 사진") && exists("3장") }
        shot("3_playlists")

        compose.onAllNodesWithContentDescription("랜덤 재생")[0].performClick()
        waitWithClock { described("슬라이드쇼 사진") }
        shot("4_slideshow")

        // 30초 넘게 돌려 여러 바퀴를 도는 동안 오류 화면으로 빠지지 않는지 본다.
        repeat(400) { Thread.sleep(8); compose.mainClock.advanceTimeBy(100) }
        assertTrue(described("슬라이드쇼 사진"))
        shot("5_slideshow_later")
    }

    /** 다른 앱(여기서는 셸)이 만든 사진. 우리 앱 소유가 아니라서 시스템의 허락을 받아야만 바꿀 수 있다. */
    private fun createForeignPhoto() {
        shell("mkdir -p /sdcard/Pictures/Foreign")
        shell("screencap -p /sdcard/Pictures/Foreign/foreign.png")
        waitWithClock { paths("foreign").isNotEmpty() }
    }

    private fun paths(namePart: String): List<String> = resolver.query(
        Media.EXTERNAL_CONTENT_URI,
        arrayOf(Media.RELATIVE_PATH),
        "${Media.DISPLAY_NAME} LIKE ?",
        arrayOf("%$namePart%"),
        null,
    )!!.use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(0)) } }

    private fun openAlbumPicker(menu: String) {
        compose.onNodeWithText("더보기").performClick()
        waitWithClock { exists(menu) }
        compose.onNodeWithText(menu).performClick()
        waitWithClock { exists("새 앨범") }
    }

    @Test
    fun photosOfOtherAppsCanBeMovedCopiedTrashedAndRestored() {
        compose.mainClock.autoAdvance = false
        createForeignPhoto()
        waitWithClock { compose.onAllNodes(hasContentDescription("사진")).fetchSemanticsNodes().size == PHOTOS + 1 }

        // 가장 최근 사진이 맨 앞에 온다. 새 앨범을 만들어 옮긴다.
        compose.onAllNodesWithContentDescription("사진")[0].performTouchInput { longClick() }
        waitWithClock { exists("1장 선택") }
        openAlbumPicker("앨범으로 이동")
        shot("6_album_picker")
        compose.onNodeWithText("새 앨범").performClick()
        waitWithClock { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasSetTextAction()).performTextInput(NEW_ALBUM)
        waitWithClock { exists(NEW_ALBUM) }
        compose.onNodeWithText("확인").performClick()
        waitWithClock { paths("foreign") == listOf(NEW_ALBUM_PATH) }
        waitWithClock { exists("앨범") && !exists("1장 선택") }

        // 다른 사진 한 장을 그 앨범으로 복사한다. 원본은 그대로 남는다.
        compose.onAllNodesWithContentDescription("사진")[1].performTouchInput { longClick() }
        waitWithClock { exists("1장 선택") }
        openAlbumPicker("앨범으로 복사")
        waitWithClock { exists(NEW_ALBUM) }
        compose.onNodeWithText(NEW_ALBUM).performClick()
        waitWithClock { paths("device_test").count { it == NEW_ALBUM_PATH } == 1 }
        assertEquals(PHOTOS + 1, paths("device_test").size)

        // 옮긴 사진을 지웠다가 휴지통에서 되살린다.
        waitWithClock { exists("앨범") && !exists("1장 선택") }
        compose.onNodeWithText("앨범").performClick()
        waitWithClock { exists(NEW_ALBUM) }
        compose.onNodeWithText(NEW_ALBUM).performClick()
        waitWithClock { compose.onAllNodes(hasContentDescription("사진")).fetchSemanticsNodes().size == 2 }
        compose.onAllNodesWithContentDescription("사진")[0].performTouchInput { longClick() }
        waitWithClock { exists("1장 선택") }
        compose.onNodeWithContentDescription("전체 선택").performClick()
        waitWithClock { exists("2장 선택") }
        compose.onNodeWithText("삭제").performClick()
        waitWithClock { paths("foreign").isEmpty() && exists("사진이 없습니다") }
        compose.onNodeWithContentDescription("뒤로").performClick()
        waitWithClock { described("더보기") && !exists("사진이 없습니다") }
        settle() // 화면이 넘어가는 동안의 터치는 무시된다
        compose.onNodeWithContentDescription("더보기").performClick()
        waitWithClock { exists("휴지통") }
        compose.onNodeWithText("휴지통").performClick()
        waitWithClock { compose.onAllNodes(hasContentDescription("사진")).fetchSemanticsNodes().size == 2 }
        settle()
        shot("7_trash")
        compose.onAllNodesWithContentDescription("사진")[0].performClick()
        compose.onAllNodesWithContentDescription("사진")[1].performClick()
        waitWithClock { exists("2장 선택") }
        compose.onNodeWithText("복원").performClick()
        waitWithClock { paths("foreign") == listOf(NEW_ALBUM_PATH) && exists("휴지통이 비어 있습니다") }
    }

    private companion object {
        const val PHOTOS = 6
        const val NEW_ALBUM = "옮긴 사진"
        const val NEW_ALBUM_PATH = "Pictures/옮긴 사진/"
    }
}

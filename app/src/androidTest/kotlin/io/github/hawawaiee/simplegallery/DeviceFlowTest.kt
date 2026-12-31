package io.github.hawawaiee.simplegallery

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
        instrumentation.uiAutomation.grantRuntimePermission(
            instrumentation.targetContext.packageName,
            if (Build.VERSION.SDK_INT >= 33) READ_MEDIA_IMAGES else READ_EXTERNAL_STORAGE,
        )
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun cleanUp() {
        scenario.close()
        inserted.forEach { resolver.delete(it, null, null) }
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
    private fun shot(name: String) {
        val result = instrumentation.uiAutomation.executeShellCommand("screencap -p /data/local/tmp/shot_$name.png")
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
        repeat(60) { Thread.sleep(16); compose.mainClock.advanceTimeBy(16) }
        shot("1_photos")

        compose.onAllNodesWithContentDescription("사진")[0].performTouchInput { longClick() }
        compose.onAllNodesWithContentDescription("사진")[2].performClick()
        compose.onAllNodesWithContentDescription("사진")[3].performClick()
        waitWithClock { exists("3장 선택") }
        shot("2_selection")

        compose.onNodeWithContentDescription("모음에 담기").performClick()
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

    private companion object {
        const val PHOTOS = 6
    }
}

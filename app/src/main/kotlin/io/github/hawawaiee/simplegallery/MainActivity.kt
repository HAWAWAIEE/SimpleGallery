package io.github.hawawaiee.simplegallery

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.hawawaiee.simplegallery.ui.GalleryTheme

class MainActivity : ComponentActivity() {
    private val graph get() = (application as GalleryApp).graph

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { GalleryTheme { AppNavigation(graph) } }
    }

    override fun onStart() {
        super.onStart()
        // 설정 앱에서 권한을 바꾸고 돌아왔을 수 있다.
        graph.library.refresh()
    }
}

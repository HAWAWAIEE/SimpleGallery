package io.github.hawawaiee.simplegallery.gallery

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.hawawaiee.simplegallery.media.LibraryState
import io.github.hawawaiee.simplegallery.media.MediaAccess
import io.github.hawawaiee.simplegallery.media.MediaLibrary
import io.github.hawawaiee.simplegallery.ui.Notice

/** 권한이 있을 때만 [content]를 보여준다. 일부 사진만 허용했다면 바꿀 수 있는 안내 띠를 함께 넘긴다. */
@Composable
internal fun MediaAccessGate(library: MediaLibrary, content: @Composable (banner: @Composable () -> Unit) -> Unit) {
    val state by library.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var asked by rememberSaveable { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(RequestMultiplePermissions()) {
        asked = true
        library.refresh()
    }
    when (val current = state) {
        LibraryState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }

        LibraryState.NoAccess -> Surface {
            Notice(stringResource(R.string.access_title), body = stringResource(R.string.access_body)) {
                Button({ request.launch(MediaAccess.permissions) }) { Text(stringResource(R.string.access_grant)) }
                // 두 번 거절하면 시스템이 권한 창을 더 띄우지 않으므로 설정으로 가는 길을 남긴다.
                if (asked) {
                    TextButton(
                        {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null),
                                ),
                            )
                        },
                    ) { Text(stringResource(R.string.access_settings)) }
                }
            }
        }

        is LibraryState.Ready -> content {
            if (current.access == MediaAccess.PARTIAL) {
                Surface(color = MaterialTheme.colorScheme.secondaryContainer) {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.access_partial),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        TextButton({ request.launch(MediaAccess.permissions) }) {
                            Text(stringResource(R.string.access_change))
                        }
                    }
                }
            }
        }
    }
}

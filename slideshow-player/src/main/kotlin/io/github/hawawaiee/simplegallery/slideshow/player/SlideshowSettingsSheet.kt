package io.github.hawawaiee.simplegallery.slideshow.player

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.hawawaiee.simplegallery.slideshow.core.SlideFit
import io.github.hawawaiee.simplegallery.slideshow.core.SlideshowSettings
import io.github.hawawaiee.simplegallery.slideshow.core.Transition

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SlideshowSettingsSheet(
    settings: SlideshowSettings,
    store: SlideshowSettingsStore,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismiss, sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))) {
        SettingsForm(settings, store::update)
    }
}

@Composable
private fun SettingsForm(settings: SlideshowSettings, update: ((SlideshowSettings) -> SlideshowSettings) -> Unit) {
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.slideshow_interval), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            INTERVAL_SECONDS.forEach { seconds ->
                val millis = seconds * 1_000L
                FilterChip(
                    selected = settings.intervalMillis == millis,
                    onClick = { update { it.copy(intervalMillis = millis) } },
                    label = { Text(stringResource(R.string.slideshow_seconds, seconds)) },
                )
            }
        }
        Text(stringResource(R.string.slideshow_transition), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Transition.entries.forEach { transition ->
                FilterChip(
                    selected = settings.transition == transition,
                    onClick = { update { it.copy(transition = transition) } },
                    label = { Text(stringResource(transition.label)) },
                )
            }
        }
        SwitchRow(R.string.slideshow_fill, settings.fit == SlideFit.FILL, R.string.slideshow_fill_body) { on ->
            update { it.copy(fit = if (on) SlideFit.FILL else SlideFit.WHOLE) }
        }
        SwitchRow(R.string.slideshow_progress, settings.showProgress) { on -> update { it.copy(showProgress = on) } }
        SwitchRow(R.string.slideshow_landscape, settings.landscape) { on -> update { it.copy(landscape = on) } }
    }
}

@Composable
private fun SwitchRow(
    @StringRes title: Int,
    checked: Boolean,
    @StringRes body: Int? = null,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title))
            if (body != null) {
                Text(
                    stringResource(body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked, onCheckedChange = null)
    }
}

private val INTERVAL_SECONDS = listOf(2, 3, 4, 6, 10, 20, 30)

private val Transition.label: Int
    @StringRes get() = when (this) {
        Transition.NONE -> R.string.transition_none
        Transition.FADE -> R.string.transition_fade
        Transition.SLIDE_LEFT -> R.string.transition_slide_left
        Transition.SLIDE_RIGHT -> R.string.transition_slide_right
        Transition.ZOOM_IN -> R.string.transition_zoom_in
        Transition.ZOOM_OUT -> R.string.transition_zoom_out
        Transition.FLIP -> R.string.transition_flip
        Transition.KEN_BURNS -> R.string.transition_ken_burns
        Transition.BLUR -> R.string.transition_blur
        Transition.ROTATE -> R.string.transition_rotate
        Transition.RANDOM -> R.string.transition_random
    }

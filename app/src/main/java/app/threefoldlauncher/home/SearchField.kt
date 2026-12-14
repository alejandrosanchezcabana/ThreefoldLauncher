package app.threefoldlauncher.home

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.threefoldlauncher.R
import app.threefoldlauncher.ui.LookTextField
import app.threefoldlauncher.ui.PILL_ALPHA
import app.threefoldlauncher.ui.TestTags
import app.threefoldlauncher.ui.theme.LocalLightWallpaper

/**
 * Search input in the current look's style: a pill, an underline, or an underline with end ticks.
 * [onWallpaper] for the home screen's field: its pill is a tint against the wallpaper, with no
 * outline, and its line stays ink when focused, since the field takes focus each time the launcher
 * opens.
 */
@Composable
fun SearchField(
    state: TextFieldState,
    onGo: () -> Unit,
    modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Go,
    onWallpaper: Boolean = false,
) {
    // On the wallpaper, a tint that sets the text off it: dark behind light text, light behind dark text.
    val pill = when {
        !onWallpaper -> LocalContentColor.current.copy(alpha = PILL_ALPHA)
        LocalLightWallpaper.current -> Color.White.copy(alpha = 0.45f)
        else -> Color.Black.copy(alpha = 0.35f)
    }
    LookTextField(
        state = state,
        onSubmit = onGo,
        hint = stringResource(R.string.search_hint),
        imeAction = imeAction,
        pillColor = pill,
        accentOnFocus = !onWallpaper,
        outlinePill = !onWallpaper,
        modifier = modifier.padding(horizontal = 16.dp).testTag(TestTags.SEARCH_FIELD),
    )
}

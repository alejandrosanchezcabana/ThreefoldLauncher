package app.threefoldlauncher.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import app.threefoldlauncher.style.LocalLook
import app.threefoldlauncher.style.cased

/** The name at the top of a page beside Main: News, Widgets. */
@Composable
fun PageTitle(text: String, modifier: Modifier = Modifier) {
    Text(cased(text), fontSize = 28.sp, letterSpacing = LocalLook.current.letterSpacing, modifier = modifier)
}

package app.threefoldlauncher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.threefoldlauncher.R
import app.threefoldlauncher.clock.TickRule
import app.threefoldlauncher.style.LocalLook
import app.threefoldlauncher.style.cased
import app.threefoldlauncher.ui.theme.Brand
import app.threefoldlauncher.ui.theme.LocalLightWallpaper
import kotlinx.coroutines.launch

/**
 * Every bottom sheet in the launcher (#181): a brand surface (navy under light text, warm paper under dark),
 * the [SheetHandle] hairline instead of Material's pill, and no half-height stop, so one Back or one drag
 * down closes it. Put a [SheetTitle] at its top when it has a title.
 *
 * It follows the predictive back gesture itself ([BackShrink]). Material's sheet does too, but in 1.5.0 it
 * stays shrunk when the gesture is called off: it grows back in a coroutine that was just cancelled.
 *
 * A caller that passes its own [sheetState] keeps the same rule by leaving out the partially expanded state.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrandSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit,
) {
    val back = remember { BackShrink() }
    val scope = rememberCoroutineScope()
    val growBack = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    // A finger can stop a close that the back gesture started. Once the sheet heads open again, it grows back.
    LaunchedEffect(sheetState) {
        var wasClosing = false
        snapshotFlow { sheetState.targetValue == SheetValue.Hidden }.collect { closing ->
            // In a coroutine of its own, so a new gesture interrupting it doesn't end this watch.
            if (wasClosing && !closing) launch { back.growBack(growBack) }
            wasClosing = closing
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = Modifier.graphicsLayer {
            val scale = back.scale
            if (scale == 1f) return@graphicsLayer
            scaleX = scale
            scaleY = scale
            // Towards the sheet's bottom edge. This layer doesn't move with the sheet, so add how far down it sits.
            transformOrigin = TransformOrigin(.5f, (sheetState.requireOffset() + size.height) / size.height)
        },
        sheetState = sheetState,
        containerColor = Brand.sheet(LocalLightWallpaper.current),
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        dragHandle = { SheetHandle() },
        // Turns off Material's own back handling, for the one below.
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
    ) {
        val closing = { sheetState.targetValue == SheetValue.Hidden }
        back.Follow(follows = { !closing() }) {
            // Already closing: a second Back would stop that close only to start the same one again.
            if (closing()) return@Follow
            scope.launch { sheetState.hide() }.invokeOnCompletion { if (!sheetState.isVisible) onDismissRequest() }
        }
        content()
    }
}

/**
 * The window is too short (a phone on its side) to share between two things, such as a sheet and the home
 * screen above it, or a picture and the choices under it.
 */
@Composable
fun isShortWindow(): Boolean = windowHeight() < 480.dp

@Composable
fun windowHeight(): Dp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }

@Composable
fun windowWidth(): Dp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }

/** The height of the [SheetHandle], above a sheet's content. */
val SHEET_HANDLE_HEIGHT = 48.dp

/**
 * The drag handle: a 32dp hairline in ink at 50%, with end ticks like a short [TickRule] in looks with
 * rules (Industrial), centred in a 48dp square, since Material gives it the sheet's Dismiss action.
 */
@Composable
fun SheetHandle(modifier: Modifier = Modifier) {
    val color = LocalContentColor.current.copy(alpha = 0.5f)
    val ticks = LocalLook.current.rules
    val description = stringResource(R.string.sheet_handle)
    Box(
        modifier
            .size(SHEET_HANDLE_HEIGHT)
            .semantics { contentDescription = description }
            .testTag(TestTags.SHEET_HANDLE),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.width(32.dp).height(8.dp)) {
            val stroke = 1.dp.toPx()
            val mid = size.height / 2
            drawLine(color, Offset(0f, mid), Offset(size.width, mid), stroke)
            if (ticks) {
                drawLine(color, Offset(stroke / 2, 0f), Offset(stroke / 2, size.height), stroke)
                drawLine(color, Offset(size.width - stroke / 2, 0f), Offset(size.width - stroke / 2, size.height), stroke)
            }
        }
    }
}

/**
 * A sheet's title, cased like a label, with a [TickRule] under it in looks with rules (Industrial). It wraps
 * rather than truncate at large font sizes.
 */
@Composable
fun SheetTitle(text: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 8.dp)) {
        Text(
            text = cased(text),
            style = MaterialTheme.typography.titleMedium,
            letterSpacing = LocalLook.current.letterSpacing,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        if (LocalLook.current.rules) TickRule()
    }
}

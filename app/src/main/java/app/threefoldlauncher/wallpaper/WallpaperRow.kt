package app.threefoldlauncher.wallpaper

import android.content.ActivityNotFoundException
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.threefoldlauncher.R
import app.threefoldlauncher.style.LocalLook
import app.threefoldlauncher.style.cased
import app.threefoldlauncher.ui.MIN_TARGET
import app.threefoldlauncher.ui.QuietButton
import app.threefoldlauncher.ui.TestTags
import app.threefoldlauncher.ui.isShortWindow

/** What the wallpaper row can do; the work happens in the view model. */
class WallpaperActions(
    val thumbnail: suspend (DesignWallpaper, widthPx: Int, night: Boolean) -> ImageBitmap,
    /** The screen's width / height held its natural way, the shape of every tile (and of the thumbnails drawn for it). */
    val screenAspect: Float,
    val onDesign: (DesignWallpaper, WallpaperTarget) -> Unit,
    val onFollowTheme: (DesignWallpaper) -> Unit,
    /** Keeps a daily design on the lock screen as a still picture redrawn each day. */
    val onDailyLock: (DesignWallpaper) -> Unit,
    val onPhoto: (Uri, WallpaperTarget) -> Unit,
    val onMore: () -> Unit,
)

/**
 * A row of wallpaper tiles: a photo of your own, the bundled designs, then the system picker.
 * Tapping a tile asks where it goes (home, lock or both). A design can also follow the theme
 * on the home screen, switching between its dark and light versions. The bold designs come
 * after a hairline, and follow the theme only: they need the live wallpaper to know where the
 * favorites end. A daily one (Yōbi) can also go on the lock screen, redrawn each day.
 */
@Composable
fun WallpaperRow(actions: WallpaperActions, modifier: Modifier = Modifier) {
    // The target chosen before the photo picker opens. Saved, with the sheet's open state in HomeScreen,
    // so a result that arrives after the activity was recreated still lands.
    var photoTarget by rememberSaveable { mutableStateOf(WallpaperTarget.Both) }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) actions.onPhoto(uri, photoTarget)
    }

    LazyRow(
        modifier = modifier.testTag(TestTags.WALLPAPER_ROW),
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "photo") {
            TargetTile(label = R.string.wallpaper_photo, aspect = actions.screenAspect, onTarget = { target ->
                photoTarget = target
                try {
                    pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                } catch (e: ActivityNotFoundException) {
                    Log.w(TAG, "No photo picker", e)
                } catch (e: SecurityException) {
                    Log.w(TAG, "Photo picker not allowed", e)
                }
            }) { TileMark("+") }
        }
        val (quiet, bold) = DesignWallpaper.entries.partition { !it.bold }
        items(quiet, key = { it.name }) { design ->
            TargetTile(
                label = design.label,
                aspect = actions.screenAspect,
                onTarget = { actions.onDesign(design, it) },
                onFollowTheme = { actions.onFollowTheme(design) },
                preview = { DesignThumbnail(design, actions, it) },
            ) {
                DesignThumbnail(design, actions, tileWidth())
            }
        }
        item(key = "bold") { GroupRule(actions.screenAspect) }
        items(bold, key = { it.name }) { design ->
            TargetTile(
                label = design.label,
                aspect = actions.screenAspect,
                onTarget = null,
                onFollowTheme = { actions.onFollowTheme(design) },
                onDailyLock = if (design.daily) ({ actions.onDailyLock(design) }) else null,
                preview = { DesignThumbnail(design, actions, it) },
            ) {
                DesignThumbnail(design, actions, tileWidth())
            }
        }
        item(key = "more") {
            Tile(label = R.string.wallpaper_system, aspect = actions.screenAspect, onClick = actions.onMore) { TileMark("→") }
        }
    }
}

/**
 * A tile whose tap asks where the wallpaper goes, in a dialog: "follow theme" when [onFollowTheme] is given,
 * "lock screen, changes daily" when [onDailyLock] is, then home / lock / both when [onTarget] is.
 */
@Composable
private fun TargetTile(
    label: Int,
    aspect: Float,
    onTarget: ((WallpaperTarget) -> Unit)?,
    onFollowTheme: (() -> Unit)? = null,
    onDailyLock: (() -> Unit)? = null,
    /** The picture at the width given, for the dialog; null when there is none yet (a photo still to pick). */
    preview: (@Composable (Dp) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    var asking by remember { mutableStateOf(false) }
    Tile(label = label, aspect = aspect, onClick = { asking = true }, content = content)
    if (asking) {
        val choices = buildList<Pair<Int, () -> Unit>> {
            if (onFollowTheme != null) add(R.string.wallpaper_follow_theme to onFollowTheme)
            if (onDailyLock != null) add(R.string.wallpaper_daily_lock to onDailyLock)
            if (onTarget != null) for ((target, text) in TARGETS) add(text to { onTarget(target) })
        }
        // On a short window the picture would push every choice out of view.
        TargetDialog(label, aspect, choices, preview.takeUnless { isShortWindow() }, onDismiss = { asking = false })
    }
}

/** Where to put the wallpaper named [label]: its picture, then one row per choice. Picking one closes it. */
@Composable
private fun TargetDialog(
    label: Int,
    aspect: Float,
    choices: List<Pair<Int, () -> Unit>>,
    preview: (@Composable (Dp) -> Unit)?,
    onDismiss: () -> Unit,
) {
    val spacing = LocalLook.current.letterSpacing
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(cased(stringResource(label)), style = MaterialTheme.typography.titleMedium, letterSpacing = spacing)
        },
        text = {
            // Scrolls on a short window or at a large font size.
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (preview != null) {
                    Picture(Modifier.width(PREVIEW_WIDTH).padding(bottom = 8.dp), aspect) { preview(PREVIEW_WIDTH) }
                }
                for ((text, onPick) in choices) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = MIN_TARGET)
                            .clickable(role = Role.Button) {
                                onDismiss()
                                onPick()
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(cased(stringResource(text)), color = MaterialTheme.colorScheme.onSurface, letterSpacing = spacing)
                    }
                }
            }
        },
        confirmButton = {
            QuietButton(onClick = onDismiss) { Text(cased(stringResource(R.string.wallpaper_cancel)), letterSpacing = spacing) }
        },
    )
}

@Composable
private fun Tile(label: Int, aspect: Float, onClick: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.width(tileWidth()).clickable(onClick = onClick)) {
        Picture(Modifier, aspect, content)
        Text(
            text = cased(stringResource(label)),
            fontSize = 11.sp,
            letterSpacing = LocalLook.current.letterSpacing,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

/** A frame of the screen's shape with a hairline edge. */
@Composable
private fun Picture(modifier: Modifier, aspect: Float, content: @Composable () -> Unit) {
    Box(
        modifier
            .aspectRatio(aspect)
            .clip(TILE_SHAPE)
            .border(1.dp, LocalContentColor.current.copy(alpha = 0.3f), TILE_SHAPE),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** A hairline between groups of tiles, as tall as a tile's picture. */
@Composable
private fun GroupRule(aspect: Float) {
    Box(
        Modifier
            .width(1.dp)
            .height(tileWidth() / aspect)
            .background(LocalContentColor.current.copy(alpha = 0.3f)),
    )
}

/** A single glyph inside a tile that has no picture; the label underneath says what it is. */
@Composable
private fun TileMark(mark: String) {
    Text(text = mark, fontSize = 20.sp, color = LocalContentColor.current.copy(alpha = 0.7f))
}

@Composable
private fun DesignThumbnail(design: DesignWallpaper, actions: WallpaperActions, width: Dp) {
    val widthPx = with(LocalDensity.current) { width.roundToPx() }
    // The version a still wallpaper would get now, so the picture matches what tapping it sets.
    val night = isSystemInDarkTheme()
    val thumbnail by produceState<ImageBitmap?>(null, design, widthPx, night) {
        value = actions.thumbnail(design, widthPx, night)
    }
    thumbnail?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
}

private val TARGETS = listOf(
    WallpaperTarget.Home to R.string.wallpaper_target_home,
    WallpaperTarget.Lock to R.string.wallpaper_target_lock,
    WallpaperTarget.Both to R.string.wallpaper_target_both,
)

/** Wide enough for every name in full; it grows with the font size, so names keep fitting. */
@Composable
private fun tileWidth(): Dp = TILE_WIDTH * LocalDensity.current.fontScale.coerceIn(1f, MAX_TILE_SCALE)

private val TILE_WIDTH = 80.dp
private const val MAX_TILE_SCALE = 1.5f

/** The picture in the target dialog. */
private val PREVIEW_WIDTH = 120.dp

/** Near-square, like menus and sheets (docs/DESIGN.md). */
private val TILE_SHAPE = RoundedCornerShape(2.dp)

private const val TAG = "WallpaperRow"

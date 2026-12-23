package app.threefoldlauncher.about

import android.content.ActivityNotFoundException
import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.threefoldlauncher.BuildConfig
import app.threefoldlauncher.R
import app.threefoldlauncher.clock.TickRule
import app.threefoldlauncher.data.BackupRead
import app.threefoldlauncher.data.SettingsBackup
import app.threefoldlauncher.style.LocalLook
import app.threefoldlauncher.style.Look
import app.threefoldlauncher.style.cased
import app.threefoldlauncher.ui.BrandSheet
import app.threefoldlauncher.ui.DestructiveButton
import app.threefoldlauncher.ui.MIN_TARGET
import app.threefoldlauncher.ui.Note
import app.threefoldlauncher.ui.PrimaryButton
import app.threefoldlauncher.ui.QuietButton
import app.threefoldlauncher.ui.SheetTitle
import app.threefoldlauncher.ui.TestTags
import app.threefoldlauncher.ui.theme.Brand
import app.threefoldlauncher.ui.theme.BrandMark
import app.threefoldlauncher.wallpaper.ShownWallpaper
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val REPO_URL = "https://github.com/alejandrosanchezcabana/ThreefoldLauncher"
private const val SPONSOR_URL = "https://github.com/sponsors/alejandrosanchezcabana"
private const val OPEN_METEO_URL = "https://open-meteo.com/"
private const val PRIVACY_URL = "$REPO_URL/blob/main/PRIVACY.md"

/** Libraries in the app, all Apache License 2.0. */
private val LIBRARIES = listOf(
    "AndroidX and Jetpack Compose (The Android Open Source Project)",
    "Kotlin, kotlinx.coroutines and JetBrains annotations (JetBrains)",
    "Coil (Coil Contributors)",
    "OkHttp and Okio (Square)",
    "Guava ListenableFuture and Error Prone annotations (Google)",
    "JSpecify (The JSpecify Authors)",
)

/**
 * Which build is installed, whether the launcher is the default home and when news and weather last
 * loaded, plus credits and open-source licenses (a second view in the same sheet).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutSheet(
    newsLoadedAt: Long?,
    weatherLoadedAt: Long?,
    isDefaultHome: Boolean,
    onSetDefaultHome: () -> Unit,
    onHomeSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    var showLicenses by rememberSaveable { mutableStateOf(false) }
    BrandSheet(onDismissRequest = onDismiss) {
        // Each view starts at its top: the licenses link sits at the bottom of the overview.
        val scroll = key(showLicenses) { rememberScrollState() }
        Column(
            Modifier
                .verticalScroll(scroll)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            if (showLicenses) {
                Licenses(onBack = { showLicenses = false })
            } else {
                Overview(newsLoadedAt, weatherLoadedAt, isDefaultHome, onSetDefaultHome, onHomeSettings) {
                    showLicenses = true
                }
            }
        }
    }
}

@Composable
private fun Overview(
    newsLoadedAt: Long?,
    weatherLoadedAt: Long?,
    isDefaultHome: Boolean,
    onSetDefaultHome: () -> Unit,
    onHomeSettings: () -> Unit,
    onLicenses: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val openUrl = { url: String ->
        // AndroidUriHandler turns a missing browser into IllegalArgumentException.
        try {
            uriHandler.openUri(url)
        } catch (_: IllegalArgumentException) {
        }
    }
    BrandHeader()
    Value(
        stringResource(R.string.about_built_from),
        stringResource(R.string.about_built_from_value, BuildConfig.GIT_COMMIT, commitDate(BuildConfig.GIT_COMMIT_TIME)),
    )

    Header(stringResource(R.string.about_status))
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Label(stringResource(R.string.about_default_home))
            Body(cased(stringResource(if (isDefaultHome) R.string.about_yes else R.string.about_no)))
        }
        PrimaryButton(onClick = if (isDefaultHome) onHomeSettings else onSetDefaultHome) {
            Text(
                cased(stringResource(if (isDefaultHome) R.string.about_change else R.string.about_set)),
                letterSpacing = LocalLook.current.letterSpacing,
            )
        }
    }
    Value(stringResource(R.string.about_news_loaded), ago(newsLoadedAt, stringResource(R.string.about_never)))
    Value(
        stringResource(R.string.about_weather_loaded),
        ago(weatherLoadedAt, stringResource(R.string.about_not_since_start)),
    )

    Backup()

    Header(stringResource(R.string.about_credits))
    Link(stringResource(R.string.about_weather_credit)) { openUrl(OPEN_METEO_URL) }
    Note(stringResource(R.string.about_news_credit))
    Link(stringResource(R.string.about_privacy)) { openUrl(PRIVACY_URL) }
    Link(stringResource(R.string.about_source)) { openUrl(REPO_URL) }
    Link(stringResource(R.string.about_sponsor)) { openUrl(SPONSOR_URL) }
    Link(stringResource(R.string.about_licenses), onClick = onLicenses)
}

/** The mark, the name and the version, in place of a title: the one screen about the app itself (#193). */
@Composable
internal fun BrandHeader() {
    Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 8.dp)) {
        // On a narrow screen with large text the text moves under the mark, so the name never breaks inside the word.
        FlowRow(
            modifier = Modifier.padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Mark()
            Column {
                Text(
                    text = cased(stringResource(R.string.app_name)),
                    style = MaterialTheme.typography.headlineSmall,
                    letterSpacing = LocalLook.current.letterSpacing,
                    modifier = Modifier.semantics { heading() },
                )
                Label(stringResource(R.string.about_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE.toString()))
            }
        }
        if (LocalLook.current.rules) TickRule()
    }
}

/** [BrandMark] in the sheet's ink, at the app icon's size, growing with the name beside it. */
@Composable
private fun Mark() {
    val ink = LocalContentColor.current
    val scale = Look.iconScale(LocalDensity.current.fontScale)
    Canvas(Modifier.size((BrandMark.WIDTH * scale).dp, (BrandMark.HEIGHT * scale).dp).testTag(TestTags.BRAND_MARK)) {
        val mark = BrandMark.layout(center.x, center.y, size.height / BrandMark.HEIGHT)
        fun panel(box: BrandMark.Box, alpha: Float) = drawRoundRect(
            color = ink,
            topLeft = Offset(box.left, box.top),
            size = Size(box.right - box.left, box.bottom - box.top),
            cornerRadius = CornerRadius(mark.corner),
            alpha = alpha,
        )
        panel(mark.centre, 1f)
        mark.sides.forEach { panel(it, BrandMark.SIDE_ALPHA) }
        drawCircle(Brand.Red, mark.dotRadius, Offset(mark.dotX, mark.dotY))
    }
}

/** Export the settings to a file, or replace them with a file's (after a confirmation). */
@Composable
private fun Backup() {
    val context = LocalContext.current
    val backup = remember(context) { SettingsBackup(context) }
    val scope = rememberCoroutineScope()
    var message by rememberSaveable { mutableStateOf<Int?>(null) }
    var pending by remember { mutableStateOf<BackupRead.Ok?>(null) }
    val spacing = LocalLook.current.letterSpacing

    val exportTo = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(MIME_JSON)) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            message = try {
                // Read the settings first: opening the file for writing empties it, so from then on
                // the write runs to the end even if the sheet closes, and off the main thread.
                val text = backup.exportText()
                withContext(Dispatchers.IO + NonCancellable) {
                    val out = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("No stream")
                    out.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                }
                R.string.backup_exported
            } catch (_: IOException) {
                R.string.backup_export_failed
            } catch (e: RuntimeException) {
                // Document providers can also throw SecurityException, IllegalArgumentException and others.
                if (e is CancellationException) throw e
                R.string.backup_export_failed
            }
        }
    }
    val importFrom = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val read = try {
                withContext(Dispatchers.IO) {
                    val input = context.contentResolver.openInputStream(uri) ?: throw IOException("No stream")
                    input.use { backup.read(it) }
                }
            } catch (_: IOException) {
                null
            } catch (e: RuntimeException) {
                if (e is CancellationException) throw e
                null
            }
            message = when (read) {
                is BackupRead.Ok -> null.also { pending = read }
                BackupRead.NotABackup -> R.string.backup_not_a_backup
                BackupRead.TooNew -> R.string.backup_too_new
                null -> R.string.backup_import_failed
            }
        }
    }

    Header(stringResource(R.string.backup_header))
    Link(stringResource(R.string.backup_export)) {
        try {
            exportTo.launch("threefold-settings-${LocalDate.now()}.json")
        } catch (_: ActivityNotFoundException) {
            message = R.string.backup_no_picker
        }
    }
    Link(stringResource(R.string.backup_import)) {
        try {
            // Some file apps label .json files as plain text or as unknown binary.
            importFrom.launch(arrayOf(MIME_JSON, "text/plain", "application/octet-stream"))
        } catch (_: ActivityNotFoundException) {
            message = R.string.backup_no_picker
        }
    }
    Note(stringResource(R.string.backup_note))
    message?.let { Note(stringResource(it), status = it == R.string.backup_exported || it == R.string.backup_imported) }

    pending?.let { read ->
        AlertDialog(
            onDismissRequest = { pending = null },
            text = {
                // One made with a photo has no wallpaper, and an older file no widgets and only the Follow theme design.
                val parts = listOfNotNull(
                    R.string.backup_confirm,
                    R.string.backup_confirm_widgets.takeIf { read.widgets != null },
                    R.string.backup_confirm_wallpaper.takeIf { read.shownWallpaper != ShownWallpaper() },
                    R.string.backup_confirm_design.takeIf { !read.saysWhatWasShown && "wallpaper" in read.stores },
                )
                Text(parts.map { stringResource(it) }.joinToString(" "), fontFamily = LocalLook.current.proseFamily)
            },
            confirmButton = {
                DestructiveButton(onClick = {
                    pending = null
                    scope.launch {
                        message = try {
                            if (backup.restore(read)) R.string.backup_imported else R.string.backup_wallpaper_failed
                        } catch (_: IOException) {
                            R.string.backup_apply_failed
                        } catch (e: RuntimeException) {
                            // The widget and wallpaper services can throw these too.
                            if (e is CancellationException) throw e
                            R.string.backup_apply_failed
                        }
                    }
                }) { Text(cased(stringResource(R.string.backup_replace)), letterSpacing = spacing) }
            },
            dismissButton = {
                QuietButton(onClick = { pending = null }) {
                    Text(cased(stringResource(R.string.backup_cancel)), letterSpacing = spacing)
                }
            },
        )
    }
}

private const val MIME_JSON = "application/json"

@Composable
private fun Licenses(onBack: () -> Unit) {
    val resources = LocalResources.current
    val licenseTexts by produceState<Pair<String, String>?>(null, resources) {
        value = withContext(Dispatchers.IO) {
            fun read(id: Int) = resources.openRawResource(id).bufferedReader().use { it.readText() }
            read(R.raw.apache_license_2_0) to read(R.raw.ofl_1_1)
        }
    }
    QuietButton(onClick = onBack, modifier = Modifier.padding(horizontal = 12.dp)) {
        Text("‹ " + cased(stringResource(R.string.about_title)), letterSpacing = LocalLook.current.letterSpacing)
    }
    SheetTitle(stringResource(R.string.about_licenses))
    Note(stringResource(R.string.about_licenses_intro))
    LIBRARIES.forEach { Note("• $it") }
    Note(stringResource(R.string.about_mpl_note))
    licenseTexts?.let { (apache, ofl) ->
        LicenseText(apache)
        Note(stringResource(R.string.about_ofl_note))
        LicenseText(ofl)
    }
}

@Composable
private fun LicenseText(text: String) {
    Text(
        text = text.trimIndent().trim(),
        style = MaterialTheme.typography.bodySmall,
        fontFamily = LocalLook.current.proseFamily,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
    )
}

/** "5 minutes ago" style ("Just now" under a minute, not "0 minutes ago"), or [none] when it hasn't happened. */
@Composable
private fun ago(time: Long?, none: String): String {
    if (time == null) return none
    val now = System.currentTimeMillis()
    if (now - time < DateUtils.MINUTE_IN_MILLIS) return stringResource(R.string.about_just_now)
    return DateUtils.getRelativeTimeSpanString(time, now, DateUtils.MINUTE_IN_MILLIS).toString()
}

@Composable
private fun commitDate(epochSeconds: Long): String {
    if (epochSeconds <= 0) return "?"
    val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(LocalConfiguration.current.locales[0])
    return Instant.ofEpochSecond(epochSeconds).atZone(ZoneId.systemDefault()).format(formatter)
}

@Composable
private fun Header(text: String) {
    Text(
        text = cased(text),
        style = MaterialTheme.typography.labelLarge,
        letterSpacing = LocalLook.current.letterSpacing,
        color = LocalContentColor.current.copy(alpha = 0.6f),
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun Label(text: String) {
    Text(
        text = cased(text),
        style = MaterialTheme.typography.bodySmall,
        letterSpacing = LocalLook.current.letterSpacing,
        color = LocalContentColor.current.copy(alpha = 0.6f),
    )
}

@Composable
private fun Body(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyLarge, letterSpacing = LocalLook.current.letterSpacing)
}

/** A label with its value under it. */
@Composable
private fun Value(label: String, value: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp)) {
        Label(label)
        Body(cased(value))
    }
}

/** A › row that opens a link or another screen, at least [MIN_TARGET] tall at any font size. */
@Composable
internal fun Link(text: String, onClick: () -> Unit) {
    Text(
        text = cased(text) + "  ›",
        style = MaterialTheme.typography.bodyLarge,
        letterSpacing = LocalLook.current.letterSpacing,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MIN_TARGET)
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
    )
}

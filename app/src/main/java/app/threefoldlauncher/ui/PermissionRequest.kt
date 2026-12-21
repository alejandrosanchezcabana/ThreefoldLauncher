package app.threefoldlauncher.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/**
 * Asks for [permission], together with any [others], and calls [onResult] once it's answered. When
 * Android won't show its dialog any more (denied twice), it opens the app's page in system settings
 * instead, so the control that asks never does nothing.
 */
@Composable
fun rememberPermissionRequest(permission: String, vararg others: String, onResult: () -> Unit): () -> Unit {
    val activity = LocalActivity.current
    val context = LocalContext.current
    var askedAt by remember { mutableLongStateOf(0L) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        // Cancelled, or a second tap while the dialog was already on its way: not an answer.
        if (results.isEmpty()) return@rememberLauncherForActivityResult
        onResult()
        val granted = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
        val rationale = activity?.shouldShowRequestPermissionRationale(permission) == true
        // Denied before any dialog could be seen: Android won't ask any more.
        if (!granted && !rationale && SystemClock.elapsedRealtime() - askedAt < NO_DIALOG_MS) {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val _ = runCatching { context.startActivity(intent) }
        }
    }
    return {
        askedAt = SystemClock.elapsedRealtime()
        request.launch(arrayOf(permission, *others))
    }
}

/** A request answered faster than this was answered by Android, not by a person. */
private const val NO_DIALOG_MS = 400L

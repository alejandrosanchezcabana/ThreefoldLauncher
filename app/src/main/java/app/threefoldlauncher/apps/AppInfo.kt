package app.threefoldlauncher.apps

import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.UserHandle

/** Something [IconCache] can draw an icon for. */
interface IconSource {
    /** Stable id: "<user serial>/<package>/…". */
    val key: String
    val label: String
    val user: UserHandle

    fun icon(packageManager: PackageManager, densityDpi: Int): Drawable

    /** [icon] with the work-profile (or Private Space) badge, if [user] has one. */
    fun badgedIcon(packageManager: PackageManager, densityDpi: Int): Drawable
}

/** One launchable activity, for one user profile. */
data class AppInfo(
    /** Stable id: "<user serial>/<flattened component>". Used to persist favorites. */
    override val key: String,
    override val label: String,
    val info: LauncherActivityInfo,
) : IconSource {
    val packageName: String get() = info.componentName.packageName
    override val user: UserHandle get() = info.user

    override fun icon(packageManager: PackageManager, densityDpi: Int): Drawable = info.getIcon(densityDpi)
    override fun badgedIcon(packageManager: PackageManager, densityDpi: Int): Drawable = info.getBadgedIcon(densityDpi)
}

/** An app as a whole, for one user profile; unlike [AppInfo], it may have nothing to launch. */
class InstalledApp(serial: Long, override val label: String, private val info: ApplicationInfo, override val user: UserHandle) : IconSource {
    override val key: String = "$serial/${info.packageName}/"

    override fun icon(packageManager: PackageManager, densityDpi: Int): Drawable = info.loadUnbadgedIcon(packageManager)
    override fun badgedIcon(packageManager: PackageManager, densityDpi: Int): Drawable =
        packageManager.getUserBadgedIcon(icon(packageManager, densityDpi), user)
}

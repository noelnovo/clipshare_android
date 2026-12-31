package dev.noelnovo.plusboard.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/** Opens pages of Android's own settings. */
object AndroidSettings {

    fun openAccessibility(context: Context) =
        open(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))

    fun openAppDetails(context: Context) = open(
        context,
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        ),
    )

    /**
     * Uses a separate task. In Plusboard's own task, the settings page would stay on top of the
     * app, and Plusboard's icon would open that page. Clearing the task makes Back return here
     * instead of to an older settings page.
     */
    private fun open(context: Context, intent: Intent) = context.startActivity(
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
    )
}

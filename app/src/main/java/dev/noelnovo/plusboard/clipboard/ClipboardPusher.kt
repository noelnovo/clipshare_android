package dev.noelnovo.plusboard.clipboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import dev.noelnovo.plusboard.logs.Log
import dev.noelnovo.plusboard.settings.Prefs
import dev.noelnovo.plusboard.state.AppState
import dev.noelnovo.plusboard.util.Constants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground *send* path: watches the local clipboard while the app is in the
 * foreground and pushes changes to the connected daemon. Android 10+ blocks
 * background clipboard reads, so this is started/stopped with the activity's
 * onResume/onPause. (The background equivalent is the accessibility service.)
 *
 * Capturing logic (dedup, loop protection, compression, sending) lives in
 * [ClipboardSender] / [ClipboardDedup] and is shared with the background
 * accessibility service, so the same copy is never sent twice even when the app
 * moves between foreground and background. Writing received content back into
 * the clipboard is the job of [ClipboardWriter].
 *
 * Android 12+ tells the user each time an app reads a clip that comes from
 * another app. So the content is only read when there is a device to send it to;
 * whether the clip is new is known from its description, which Android allows
 * without a notice.
 */
object ClipboardPusher {

    private var listener: ClipboardManager.OnPrimaryClipChangedListener? = null
    private var scope: CoroutineScope? = null

    /** When the last clip handled was copied, so that each one is read once. */
    @Volatile
    private var lastSeenAt: Long? = null

    fun start(context: Context) {
        if (scope != null) return
        val cm = ClipboardWriter.manager(context)
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        scope = s
        Log.i("ClipboardPusher", "started")

        listener = ClipboardManager.OnPrimaryClipChangedListener {
            s.launch { handleChange(context, cm.primaryClipDescription, cm::getPrimaryClip) }
        }
        cm.addPrimaryClipChangedListener(listener)

        s.launch {
            while (isActive) {
                handleChange(context, cm.primaryClipDescription, cm::getPrimaryClip)
                delay(Prefs.clipboardPollMs(context))
            }
        }
    }

    fun stop(context: Context) {
        val cm = ClipboardWriter.manager(context)
        listener?.let { cm.removePrimaryClipChangedListener(it) }
        listener = null
        scope?.cancel()
        scope = null
        Log.i("ClipboardPusher", "stopped")
    }

    @Synchronized
    internal fun handleChange(context: Context, description: ClipDescription?, read: () -> ClipData?) {
        if (description == null) return
        if (description.timestamp == lastSeenAt) return
        // Also without a device: a clip copied before connecting is not sent later.
        lastSeenAt = description.timestamp
        if (description.label?.toString() == Constants.Clipboard.INTERNAL_CLIP_LABEL) return
        if (!AppState.hasActivePeers) return
        ClipboardSender.payloadOf(context, read())?.send(context)
    }
}

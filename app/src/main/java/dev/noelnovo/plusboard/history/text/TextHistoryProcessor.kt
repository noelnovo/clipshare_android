package dev.noelnovo.plusboard.history.text

import android.content.Context
import dev.noelnovo.plusboard.clipboard.ClipboardWriter
import dev.noelnovo.plusboard.history.ClipItem
import dev.noelnovo.plusboard.history.HistoryEntry
import dev.noelnovo.plusboard.history.HistoryEntryProcessor
import dev.noelnovo.plusboard.util.Constants

/**
 * Copies the text payload of a history entry back to the clipboard.
 */
object TextHistoryProcessor : HistoryEntryProcessor {

    override fun copyToClipboard(context: Context, entry: HistoryEntry): Boolean {
        val clip = entry.clip as? ClipItem.Text ?: return false
        // Use the internal label so clipboard listeners do not push this copy
        // back to peers or append a duplicate history entry.
        ClipboardWriter.writeText(context, Constants.Clipboard.INTERNAL_CLIP_LABEL, clip.text)
        return true
    }
}

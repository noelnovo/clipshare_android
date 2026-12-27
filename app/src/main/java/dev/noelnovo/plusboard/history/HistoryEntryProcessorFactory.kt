package dev.noelnovo.plusboard.history

import android.content.Context
import dev.noelnovo.plusboard.history.image.DiskImageHistoryProvider
import dev.noelnovo.plusboard.history.image.ImageHistoryProcessor
import dev.noelnovo.plusboard.history.text.TextHistoryProcessor

/**
 * Returns the right [HistoryEntryProcessor] for a given history entry.
 *
 * Text entries are handled by [TextHistoryProcessor]; image entries are handled
 * by [ImageHistoryProcessor], which knows how to load the stored full image.
 */
object HistoryEntryProcessorFactory {

    fun get(context: Context, entry: HistoryEntry): HistoryEntryProcessor {
        return when (entry.clip) {
            is ClipItem.Text -> TextHistoryProcessor
            is ClipItem.Image -> ImageHistoryProcessor(DiskImageHistoryProvider(context.applicationContext))
        }
    }
}

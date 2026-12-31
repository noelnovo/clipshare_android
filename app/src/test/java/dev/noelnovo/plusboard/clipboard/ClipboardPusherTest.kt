package dev.noelnovo.plusboard.clipboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.Context
import dev.noelnovo.plusboard.state.AppState
import dev.noelnovo.plusboard.util.Constants
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter

/** Android tells the user about each read, so the app must not read without a reason. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ClipboardPusherTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private var reads = 0

    @Before
    @After
    fun reset() = AppState.resetForTesting()

    private fun clipCopiedAt(time: Long, label: String = "other app") {
        val description = ClipDescription(label, arrayOf(ClipDescription.MIMETYPE_TEXT_PLAIN))
        ReflectionHelpers.callInstanceMethod<Unit>(
            description, "setTimestamp", ClassParameter.from(Long::class.javaPrimitiveType, time),
        )
        ClipboardPusher.handleChange(context, description) {
            reads++
            ClipData.newPlainText(label, "text $time")
        }
    }

    @Test
    fun nothingIsReadWithoutADevice() {
        clipCopiedAt(1)
        assertEquals(0, reads)
        AppState.onConnected("PC", "10.0.0.2")
        clipCopiedAt(1)
        assertEquals("a clip from before connecting is not sent", 0, reads)
    }

    @Test
    fun eachClipIsReadOnce() {
        AppState.onConnected("PC", "10.0.0.2")
        clipCopiedAt(10)
        clipCopiedAt(10)
        assertEquals(1, reads)
        clipCopiedAt(11)
        assertEquals(2, reads)
        clipCopiedAt(12, Constants.Clipboard.INTERNAL_CLIP_LABEL)
        assertEquals("the app wrote it itself", 2, reads)
    }
}

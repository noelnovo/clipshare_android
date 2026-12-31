package dev.noelnovo.plusboard.util

import android.app.Activity
import android.content.Intent
import android.provider.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Android's settings must not stay in Plusboard's task, or its icon opens them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AndroidSettingsTest {

    private val activity = Robolectric.buildActivity(Activity::class.java).setup().get()

    @Test
    fun accessibilitySettingsOpenInTheirOwnTask() {
        AndroidSettings.openAccessibility(activity)
        assertOwnTask(Settings.ACTION_ACCESSIBILITY_SETTINGS)
    }

    @Test
    fun appDetailsOpenInTheirOwnTask() {
        AndroidSettings.openAppDetails(activity)
        val intent = assertOwnTask(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        assertEquals(activity.packageName, intent.data?.schemeSpecificPart)
    }

    private fun assertOwnTask(action: String): Intent {
        val intent = shadowOf(activity).nextStartedActivity
        assertEquals(action, intent.action)
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_CLEAR_TASK != 0)
        return intent
    }
}

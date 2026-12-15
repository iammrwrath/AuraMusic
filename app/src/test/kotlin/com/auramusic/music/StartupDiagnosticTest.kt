package com.auramusic.music

import android.view.View
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = App::class)
class StartupDiagnosticTest {
    @Test
    fun mainActivityStartsAndRendersFirstFrameCleanly() {
        val activityController = Robolectric.buildActivity(MainActivity::class.java)
            .create()
            .start()
            .resume()
            .visible()

        ShadowLooper.idleMainLooper()

        val activity = activityController.get()
        assertNotNull(activity)
        val decorView = activity.window.decorView
        assertNotNull(decorView)

        val widthSpec = View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY)
        val heightSpec = View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY)
        decorView.measure(widthSpec, heightSpec)
        decorView.layout(0, 0, 1080, 2400)
        ShadowLooper.idleMainLooper()

        assertTrue("DecorView should have positive width", decorView.width > 0)
        assertTrue("DecorView should have positive height", decorView.height > 0)

        activityController.pause().stop().destroy()
    }
}

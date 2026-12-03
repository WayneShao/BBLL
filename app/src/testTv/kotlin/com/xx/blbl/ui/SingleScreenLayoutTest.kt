package com.xx.blbl.ui

import android.app.Activity
import android.app.Application
import android.view.View
import android.view.ViewGroup
import androidx.constraintlayout.widget.ConstraintLayout
import com.xx.blbl.session.SessionState
import com.xx.blbl.R
import com.xx.blbl.platform.Presentation
import com.xx.blbl.ui.view.TabBarView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SingleScreenLayoutTest {
    @Test @Config(sdk = [28], qualifiers = "w1280dp-h720dp-land-mdpi")
    fun tvAt720p() = checkContentBounds(1280, 720, 160)

    @Test @Config(sdk = [34], qualifiers = "w960dp-h540dp-land-xhdpi")
    fun tvAt1080p() = checkContentBounds(1920, 1080, 320)

    private fun checkContentBounds(width: Int, height: Int, densityDpi: Int) {
        val app = RuntimeEnvironment.getApplication()
        startKoin { modules(module { single { SessionState(app) } }) }
        try {
            Robolectric.buildActivity(Activity::class.java).use { controller ->
                val activity = controller.get()
                activity.setTheme(R.style.Theme_Blbl_NoActionBar)
                controller.setup()
                activity.setContentView(R.layout.activity_main)
                Presentation.attach(activity)
                val content = activity.findViewById<ViewGroup>(android.R.id.content)
                content.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
                content.layout(0, 0, width, height)

                assertEquals(1, content.childCount)
                val root = content.getChildAt(0) as ConstraintLayout
                assertEquals(width, root.width)
                assertEquals(height, root.height)
                val rail = root.findViewById<TabBarView>(R.id.myTabView)
                val page = root.findViewById<View>(R.id.container)
                assertEquals(densityDpi, page.resources.displayMetrics.densityDpi)
                assertSame(root, page.parent)
                assertEquals(activity.resources.getDimensionPixelSize(R.dimen.px100), rail.width)
                assertEquals(0, rail.left)
                assertTrue(page.left >= rail.right)
                assertTrue(page.width > width / 2)
                assertEquals(width, page.right)
                assertEquals(height, page.height)
                Presentation.destroy(activity)
            }
        } finally {
            stopKoin()
        }
    }
}

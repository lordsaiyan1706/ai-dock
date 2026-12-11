package com.aidock

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import com.aidock.ui.MainActivity
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders the companion app's home screen (opt-in, see [ScreenshotTest]). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class AppScreenshotTest {

    private fun capture(name: String) {
        assumeTrue(System.getProperty("aidock.screenshots") == "true")
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        repeat(30) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(50) }
        val decor = controller.get().window.decorView
        val bmp = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
        decor.draw(Canvas(bmp))
        val out = File(System.getProperty("user.dir"), "build/screenshots").apply { mkdirs() }
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test @Config(qualifiers = "w411dp-h891dp-notnight-xxhdpi") fun homeLight() = capture("app_home_light")

    @Test @Config(qualifiers = "w411dp-h891dp-night-xxhdpi") fun homeDark() = capture("app_home_dark")
}

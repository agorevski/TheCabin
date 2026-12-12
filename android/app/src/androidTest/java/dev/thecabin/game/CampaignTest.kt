package dev.thecabin.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CampaignTest {
    @Test fun rescueThroughActivityControlsAndResumeMidDial() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("cabin", Context.MODE_PRIVATE)
        val original = listOf("save", "feedback").associateWith { prefs.getString(it, null) }
        try {
            prefs.edit().remove("save").remove("feedback").commit()
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                fun press(label: String) = scenario.onActivity { activity ->
                    val button = activity.window.decorView.tree().filterIsInstance<Button>()
                        .single { it.text.toString() == label }
                    assertTrue(button.isEnabled && button.performClick())
                }
                fun expect(text: String) = scenario.onActivity { activity ->
                    val views = activity.window.decorView.tree()
                    assertTrue("Missing: $text", views.filterIsInstance<TextView>().any { text in it.text })
                    val scene = views.filterIsInstance<SceneView>().single()
                    assertTrue(scene.width > 0 && scene.height > 0)
                    val bitmap = Bitmap.createBitmap(scene.width, scene.height, Bitmap.Config.ARGB_8888)
                    try {
                        scene.draw(Canvas(bitmap))
                        val colors = (1..9).flatMap { x -> (1..9).map { y ->
                            bitmap.getPixel(scene.width * x / 10, scene.height * y / 10)
                        } }.distinct()
                        assertTrue("Scene not painted", colors.size > 3)
                    } finally {
                        bitmap.recycle()
                    }
                }
                expect("The Hearth")
                for (action in listOf("Lay birch bark", "Lay split kindling", "Lay oak log", "Open the damper", "Strike a match")) press(action)
                expect("The Radio")
                repeat(6) { press("Dial up 0.10") }
                scenario.recreate()
                expect("7.10 MHz")
                repeat(4) { press("Fine up 0.01") }
                press("Key the microphone")
                expect("The Lookout Beacon")
                for (lever in 1..3) press("Pull lever $lever")
                press("Light the lamp")
                expect("Rescued at dawn   ·   20 moves")
            }
        } finally {
            prefs.edit().apply { original.forEach { (key, value) -> putString(key, value) } }.commit()
        }
    }

    private fun View.tree(): Sequence<View> = sequence {
        yield(this@tree)
        if (this@tree is ViewGroup) for (i in 0 until childCount) yieldAll(getChildAt(i).tree())
    }
}

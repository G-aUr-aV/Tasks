package dev.gaurav.tasks

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rUS-w412dp-h892dp-notnight-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SceneLegibilityTest : WorkspaceFixture() {
    // Measure the actual painting, crop and scrim without anti-aliased glyphs on top.
    // A new illustration may have a bright highlight right behind the progress count.
    @Test
    fun labelsStayReadableOverTheIllustration() {
        ready()
        val active = mutableStateOf(Palette(World.SKYWAY, false))
        val sizes = listOf(412 to 192, 328 to 156)
        ui.runOnIdle {
            ui.activity.setContent {
                Column {
                    for ((width, height) in sizes) {
                        Panorama(active.value, Modifier.size(width.dp, height.dp), labelSpace(1f))
                    }
                }
            }
        }
        val failures = mutableListOf<String>()
        val background = Bitmap.createBitmap(412, 348, Bitmap.Config.ARGB_8888)
        for (world in World.entries) for (mode in DisplayMode.entries.drop(1)) {
            val palette = Preferences(world = world.id, theme = mode).palette(false)
            ui.runOnIdle { active.value = palette }
            ui.waitForIdle()
            ui.waitUntil(10_000) {
                ui.onAllNodesWithTag("loading-scene", useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .isEmpty()
            }
            ui.runOnIdle { ui.activity.window.decorView.draw(Canvas(background)) }
            var top = 0
            for ((width, height) in sizes) {
                fun check(
                    label: String,
                    foreground: Color,
                    xRange: IntRange,
                    yRange: IntRange,
                    threshold: Float,
                ) {
                    val ink = foreground.luminance() + .05f
                    var minimum = Float.MAX_VALUE
                    for (y in yRange) for (x in xRange) {
                        val paper = Color(background.getPixel(x, top + y)).luminance() + .05f
                        minimum = minOf(minimum, maxOf(ink, paper) / minOf(ink, paper))
                    }
                    if (minimum < threshold) failures += "$world $mode $width $label $minimum"
                }
                check("title", palette.ink, 22..142, 20..68, 3f)
                check("date", palette.ink, 22..139, 70..104, 4.5f)
                check("progress", palette.primary, 22..150, 110..140, 4.5f)
                top += height
            }
        }
        background.recycle()
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }
}

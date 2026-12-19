package dev.gaurav.tasks

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test

class ThemeTest {
    @Test fun everyIdRoundTripsAndLegacyPreferencesResolve() {
        assertEquals(World.entries.size, World.entries.map { it.id }.toSet().size)
        val old = codec.decodeFromString<Book>("""{"prefs":{"theme":"Dark"},"projects":[{"id":"p","name":"Home","color":1}]}""").validate()
        assertTrue(old.prefs.palette(false).dark)
        assertEquals(World.SKYWAY,old.prefs.palette(false).world)
        assertEquals(ProjectSymbol.HOUSE,ProjectSymbol.forProject(old.projects.single()))
        assertEquals(World.SKYWAY, Preferences(world="retired").palette(false).world)
        for (world in World.entries) {
            assertTrue(world.id.matches(Regex("[a-z0-9-]+")))
            assertTrue(world.title.isNotBlank())
            for (mode in displayModes) {
                val book = old.copy(prefs=Preferences(world=world.id,theme=mode,scenery=false))
                val restored=codec.decodeFromString<Book>(codec.encodeToString(book)).validate()
                assertEquals(book, restored)
                for (systemDark in listOf(false,true)) {
                    val palette=restored.prefs.palette(systemDark)
                    assertSame(world,palette.world)
                    assertEquals(mode=="Pure black" || mode=="Dark" || mode=="System" && systemDark,palette.dark)
                    assertEquals(if(palette.dark) world.scene.night else world.scene.day, palette.art)
                    if(mode=="Pure black") assertEquals(Color.Black,palette.base)
                }
            }
        }
    }

    @Test fun foregroundAndSurfacePairsMeetContrastThresholds() {
        val failures = mutableListOf<String>()
        for (world in World.entries) for (mode in displayModes.drop(1)) {
            val p=Preferences(world=world.id,theme=mode).palette(false)
            fun contrast(name:String, text:Color, surface:Color, threshold:Float=4.5f) {
                val a=text.luminance()+.05f
                val b=surface.luminance()+.05f
                val ratio=maxOf(a,b)/minOf(a,b)
                if(ratio<threshold) failures += "$world $mode $name $ratio"
            }
            with(p) {
                listOf(base,panel,sheet).forEach { surface ->
                    contrast("title",ink,surface)
                    contrast("secondary",mut,surface)
                    contrast("link",action,surface)
                    contrast("accent",accent,surface)
                    contrast("progress",btn,surface)
                    contrast("success",success,surface)
                    contrast("warning",warn,surface)
                    contrast("error",danger,surface)
                    projects.forEachIndexed { i,color -> contrast("project $i",color,surface) }
                }
                contrast("button", on,btn)
                contrast("destructive",onDanger,danger)
                contrast("secondary button",action,soft)
                contrast("selected text",ink,selected)
                contrast("selected icon",btn,selected,3f)
                contrast("surface",action,strong)
                contrast("undo",inverseAction,inverse)
                contrast("notice",base,inverse)
            }
        }
        assertTrue(failures.distinct().joinToString("\n"),failures.isEmpty())
    }

    @Test fun chooseTheSmallestSceneThatCoversTheCrop() {
        assertEquals(4, sceneSample(89,68))
        assertEquals(4, sceneSample(309,143))
        assertEquals(2, sceneSample(310,143))
        assertEquals(2, sceneSample(280,144))
        assertEquals(2, sceneSample(618,287))
        assertEquals(1, sceneSample(619,270))
        assertEquals(1, sceneSample(720,336))
        assertEquals(1, sceneSample(500,360))
    }
}

package dev.gaurav.tasks

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import dev.gaurav.tasks.R.drawable as Art
import java.time.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Persist the ids, never the order. The existing theme field stores the display mode.
val projectColors = listOf("Amber", "Green", "Purple", "Pink", "Blue", "Olive")

// Keep the serialized names compatible with existing files even if display copy changes.
@Serializable
enum class DisplayMode(val title: String) {
    @SerialName("System") SYSTEM("System"),
    @SerialName("Light") LIGHT("Light"),
    @SerialName("Dark") DARK("Dark"),
    @SerialName("Pure black") BLACK("Pure black");

    fun isDark(systemDark: Boolean) =
        when (this) {
            SYSTEM -> systemDark
            LIGHT -> false
            DARK,
            BLACK -> true
        }
}

data class Inks(
    val canvas: Int,
    val ink: Int,
    val panel: Int,
    val primary: Int,
    val link: Int,
    val accent: Int,
)

enum class Effect {
    STARS,
    SNOW,
    FIREFLIES,
    BUBBLES,
    PETALS,
    EMBERS,
}

data class Scene(
    @DrawableRes val day: Int,
    @DrawableRes val night: Int,
    val effect: Effect = Effect.STARS,
)

enum class World(
    val id: String,
    val title: String,
    val scene: Scene,
    val light: Inks,
    val dark: Inks,
) {
    SKYWAY(
        "skyway",
        "Skyway",
        Scene(Art.sky_day, Art.sky_night),
        Inks(0xF5F7FF, 0x142448, 0xFFFFFF, 0x3147AA, 0x27439D, 0x8B4106),
        Inks(0x101329, 0xF8F8FF, 0x1D2340, 0xFFCA79, 0xADC8FF, 0xC3AAFF),
    ),
    CHRISTMAS(
        "christmas",
        "Christmas",
        Scene(Art.christmas_day, Art.christmas_night, Effect.SNOW),
        Inks(0xF3F9F5, 0x142F30, 0xFFFFFF, 0xA61937, 0x00624D, 0x8F4007),
        Inks(0x091F22, 0xFFF9EB, 0x143136, 0xFF9C96, 0x7CE5C0, 0xFFCD76),
    ),
    CANOPY(
        "canopy",
        "Canopy",
        Scene(Art.canopy_day, Art.canopy_night, Effect.FIREFLIES),
        Inks(0xF7F8E9, 0x20331C, 0xFFFFF9, 0x355F14, 0x8C390F, 0x145E46),
        Inks(0x0C201C, 0xF5FAE7, 0x18332C, 0xC9EA76, 0xFFB774, 0x93E6C9),
    ),
    REEF(
        "reef",
        "Reef",
        Scene(Art.reef_day, Art.reef_night, Effect.BUBBLES),
        Inks(0xEFFBFA, 0x042F44, 0xFFFFFF, 0x005D74, 0x135596, 0xA12A32),
        Inks(0x061D2F, 0xEDFEFF, 0x103247, 0x79EFE0, 0x90CAFF, 0xFFA5A1),
    ),
    FESTIVAL(
        "festival",
        "Lanterns",
        Scene(Art.festival_day, Art.festival_night, Effect.PETALS),
        Inks(0xFFF4FA, 0x381A3E, 0xFFFCFE, 0x9C1658, 0x6F3294, 0x903E0D),
        Inks(0x220F2C, 0xFFF1FB, 0x391F49, 0xFFACD6, 0xD4B9FF, 0xFFCE84),
    ),
    DUNES(
        "dunes",
        "Dunes",
        Scene(Art.dunes_day, Art.dunes_night, Effect.EMBERS),
        Inks(0xFFF6E9, 0x412519, 0xFFFDF9, 0x9B3417, 0x824218, 0x00605C),
        Inks(0x251612, 0xFFF5E3, 0x3C251F, 0xFFAE68, 0xFFD591, 0x82DCCD),
    );

    companion object {
        fun resolve(id: String) = entries.firstOrNull { it.id == id } ?: SKYWAY
    }
}

/** The chosen id remains the anchor. Catch up after days away without alarms or writes. */
fun Preferences.worldOn(day: LocalDate): World {
    val base = World.resolve(world)
    if (rotationStart.isEmpty() || base.id != world) return base
    val days = day.toEpochDay() - rotationStart.date().toEpochDay()
    val index = Math.floorMod(base.ordinal + days, World.entries.size.toLong())
    return World.entries[index.toInt()]
}

fun Preferences.chooseWorld(selection: World, today: LocalDate) =
    copy(
        world = selection.id,
        rotationStart = if (rotationStart.isEmpty()) "" else today.toString(),
    )

fun Preferences.toggleRotation(today: LocalDate) =
    copy(
        world = worldOn(today).id,
        rotationStart = if (rotationStart.isEmpty()) today.toString() else "",
    )

fun Preferences.palette(systemDark: Boolean, day: LocalDate = LocalDate.now(zoneId())): Palette {
    return Palette(worldOn(day), theme.isDark(systemDark), theme == DisplayMode.BLACK)
}

private fun rgb(n: Int) = Color(n or 0xff000000.toInt())

// Only this file chooses colors. Project hues remain recognizable between worlds.
class Palette(val world: World, val dark: Boolean, val black: Boolean = false) {
    private val values = if (dark) world.dark else world.light

    private fun pair(day: Int, night: Int) = rgb(if (dark) night else day)

    val art = if (dark) world.scene.night else world.scene.day
    val base = if (black) Color.Black else rgb(values.canvas)
    val ink = rgb(values.ink)
    val panel = if (black) lerp(Color.Black, rgb(values.panel), .64f) else rgb(values.panel)
    val sheet = lerp(panel, base, if (dark) .42f else .62f)
    val strong = lerp(panel, ink, if (dark) .085f else .045f)
    val line = lerp(base, ink, if (dark) .145f else .17f)
    val muted = lerp(panel, ink, if (dark) .74f else .75f)
    val primary = rgb(values.primary)
    val onPrimary = if (dark) rgb(values.canvas) else Color.White
    val action = rgb(values.link)
    val accent = rgb(values.accent)
    val soft = lerp(panel, action, if (dark) .105f else .085f)
    val selected = lerp(base, primary, if (dark) .16f else .125f)
    val success = pair(0x006047, 0x79E7C0)
    val warning = pair(0x963023, 0xFFAEA2)
    val danger = pair(0xA31836, 0xFFA3AF)
    val onDanger = if (dark) rgb(0x400917) else Color.White
    val inverse = lerp(ink, base, .055f)
    val inverseAction = rgb(if (dark) world.light.link else world.dark.link)
    val projects =
        listOf(
            pair(0x914409, 0xFFBF71),
            pair(0x00614F, 0x78DCC4),
            pair(0x6341A4, 0xBFA6FF),
            pair(0xA01D57, 0xFFA8CA),
            pair(0x135487, 0x85CAFF),
            pair(0x585E05, 0xCDD87C),
        )
}

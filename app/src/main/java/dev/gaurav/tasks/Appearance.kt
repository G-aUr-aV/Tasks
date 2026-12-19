package dev.gaurav.tasks

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import dev.gaurav.tasks.R.drawable as I

@Composable
fun Appearance(s: Session, b: Book) {
    val p = b.prefs
    val day = s.day
    val plan = remember(b.tasks, p.zone, day) { b.agenda(day, day) }
    Box(Modifier.clip(RoundedCornerShape(20.dp))) {
        DayHead(s.day, plan.done.size, plan.total, p, { s.openWeek(s.day) }, { s.openWeek(s.day) })
    }
    Section("Display")
    DisplaySelector(p.theme) { mode -> s.preferences { copy(theme = mode) } }
    Gap(12)
    Section("Scenes")
    val columns = if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.5f) 1 else 2
    World.entries.chunked(columns).forEach { worlds ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            worlds.forEach { world ->
                val active = world == c.world
                val palette = world.preview()
                val shape = RoundedCornerShape(16.dp)
                Column(
                    Modifier.weight(1f)
                        .clip(shape)
                        .background(palette.panel)
                        .then(if (active) Modifier.border(2.dp, c.primary, shape) else Modifier)
                        .semantics { selected = active }
                        .clickable(role = Role.RadioButton) {
                            s.preferences { chooseWorld(world, day) }
                        }
                ) {
                    Panorama(palette, Modifier.fillMaxWidth().aspectRatio(SCENE_ASPECT))
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Txt(world.title, 15, 600, palette.ink, Modifier.weight(1f))
                        if (active) IconPic(I.ic_circle_check, 20, palette.primary)
                    }
                }
            }
            if (worlds.size < columns) Spacer(Modifier.weight(1f))
        }
        Gap(12)
    }
    Panel {
        MenuRow(
            "Change scene daily",
            I.ic_repeat,
            if (p.rotationStart.isEmpty()) "Start with the selected scene"
            else "Tomorrow · " + p.worldOn(day.plusDays(1)).title,
            switch = p.rotationStart.isNotEmpty(),
        ) {
            s.preferences { toggleRotation(day) }
        }
    }
    Gap(12)
    Section("Reading and motion")
    Panel {
        MenuRow("Show artwork", I.ic_cloud, "Turn off for a compact Today", switch = p.scenery) {
            s.preferences { copy(scenery = !scenery) }
        }
        Line(52)
        MenuRow(
            "Text size",
            I.ic_type,
            value =
                scaleOptions.entries.firstOrNull { it.value == p.scale }?.key ?: "Device default",
        ) {
            s.sheet = Sheet.TEXT_SIZE
        }
        Line(52)
        MenuRow("Reduce motion", I.ic_wind, "Instant progress changes", switch = p.reduced) {
            s.preferences { copy(reduced = !reduced) }
        }
    }
    Gap(12)
    HomeScreenPreview(p.scenery, day, plan)
    Gap(20)
    Action("View Today", soft = true) { s.home() }
}

@Composable
private fun World.preview(): Palette {
    val palette = c
    return remember(this, palette.dark, palette.black) {
        Palette(this, palette.dark, palette.black)
    }
}

@Composable
fun SceneStrip(choose: (World) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        for (scene in World.entries) {
            val palette = scene.preview()
            val shape = RoundedCornerShape(16.dp)
            val active = c.world == scene
            Box(
                Modifier.size(89.dp, 68.dp)
                    .clip(shape)
                    .then(if (active) Modifier.border(2.dp, c.primary, shape) else Modifier)
                    .semantics {
                        selected = active
                        contentDescription = scene.title
                    }
                    .clickable(role = Role.RadioButton) { choose(scene) }
            ) {
                SceneImage(palette.art, Modifier.matchParentSize())
                if (active)
                    Box(
                        Modifier.padding(6.dp)
                            .size(22.dp)
                            .background(c.primary, androidx.compose.foundation.shape.CircleShape),
                        Alignment.Center,
                    ) {
                        IconPic(I.ic_check, 16, c.onPrimary)
                    }
            }
        }
    }
}

@Composable
private fun DisplaySelector(selectedMode: DisplayMode, choose: (DisplayMode) -> Unit) {
    val perRow = if (compact) 2 else DisplayMode.entries.size
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.panel).padding(4.dp)
    ) {
        DisplayMode.entries.chunked(perRow).forEach { modes ->
            Row(Modifier.fillMaxWidth()) {
                modes.forEach { mode ->
                    val active = selectedMode == mode
                    val color = if (active) c.primary else c.muted
                    val icon =
                        when (mode) {
                            DisplayMode.SYSTEM -> I.ic_monitor_smartphone
                            DisplayMode.LIGHT -> I.ic_sun
                            DisplayMode.DARK,
                            DisplayMode.BLACK -> I.ic_moon
                        }
                    Column(
                        Modifier.weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .then(if (active) Modifier.background(c.selected) else Modifier)
                            .semantics { selected = active }
                            .clickable(role = Role.RadioButton) { choose(mode) }
                            .padding(vertical = 9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (mode == DisplayMode.BLACK) {
                            Box(
                                Modifier.size(20.dp)
                                    .border(
                                        1.7.dp,
                                        color,
                                        androidx.compose.foundation.shape.CircleShape,
                                    )
                                    .background(
                                        androidx.compose.ui.graphics.Color.Black,
                                        androidx.compose.foundation.shape.CircleShape,
                                    )
                            )
                        } else IconPic(icon, 20, color)
                        Gap(4)
                        Txt(
                            mode.title,
                            13,
                            if (active) 700 else 500,
                            if (active) c.ink else c.muted,
                            center = true,
                        )
                    }
                }
            }
        }
    }
}

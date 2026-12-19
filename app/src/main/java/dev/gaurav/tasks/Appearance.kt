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
    val plan = b.agenda(s.day, s.day)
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
                val palette = p.copy(world = world.id).palette(isSystemInDarkTheme())
                val shape = RoundedCornerShape(16.dp)
                Column(Modifier.weight(1f).clip(shape).background(palette.panel)
                    .then(if (active) Modifier.border(2.dp, c.btn, shape) else Modifier)
                    .semantics { selected = active }
                    .clickable(role = Role.RadioButton) { s.preferences { copy(world = world.id) } }) {
                    Panorama(palette, Modifier.fillMaxWidth().aspectRatio(2.145f))
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Txt(world.title, 15, 600, palette.ink, Modifier.weight(1f))
                        if (active) IconPic(I.ic_circle_check, 20, palette.btn)
                    }
                }
            }
            if (worlds.size < columns) Spacer(Modifier.weight(1f))
        }
        Gap(12)
    }
    Section("Reading and motion")
    Panel {
        MenuRow("Show artwork", I.ic_cloud, "Turn off for a compact Today", switch = p.scenery) {
            s.preferences { copy(scenery = !scenery) }
        }
        Line(52)
        MenuRow("Text size", I.ic_type, value = scaleOptions.entries.firstOrNull { it.value == p.scale }?.key ?: "Device default") {
            s.sheet = Sheet.TEXT_SIZE
        }
        Line(52)
        MenuRow("Reduce motion", I.ic_wind, "Instant progress changes", switch = p.reduced) {
            s.preferences { copy(reduced = !reduced) }
        }
    }
    Gap(20)
    Action("View Today", soft = true) { s.home() }
}

@Composable
fun SceneStrip(prefs: Preferences, choose: (World) -> Unit) {
    val night = isSystemInDarkTheme()
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (scene in World.entries) {
            val palette = remember(prefs.theme, scene, night) { prefs.copy(world = scene.id).palette(night) }
            val shape = RoundedCornerShape(16.dp)
            val active = c.world == scene
            Box(Modifier.size(89.dp, 68.dp).clip(shape).then(if(active) Modifier.border(2.dp,c.btn,shape) else Modifier)
                .semantics { selected = active; contentDescription = scene.title }
                .clickable(role = Role.RadioButton) { choose(scene) }) {
                Image(androidx.compose.ui.res.painterResource(palette.art), null, Modifier.matchParentSize(),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop, alignment = Alignment.CenterEnd)
                if (active) Box(Modifier.padding(6.dp).size(22.dp).background(c.btn, androidx.compose.foundation.shape.CircleShape),
                    Alignment.Center) { IconPic(I.ic_check, 16, c.on) }
            }
        }
    }
}


@Composable
private fun DisplaySelector(selectedMode: String, choose: (String) -> Unit) {
    val perRow = if (compact) 2 else displayModes.size
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.panel).padding(4.dp)) {
        displayModes.chunked(perRow).forEach { modes ->
            Row(Modifier.fillMaxWidth()) {
                modes.forEach { mode ->
                    val active = selectedMode == mode
                    val color = if (active) c.btn else c.mut
                    val icon = when(mode) {
                        "System" -> I.ic_monitor_smartphone
                        "Light" -> I.ic_sun
                        "Dark" -> I.ic_moon
                        else -> I.ic_moon
                    }
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                        .then(if (active) Modifier.background(c.selected) else Modifier)
                        .semantics { selected = active }
                        .clickable(role = Role.RadioButton) { choose(mode) }
                        .padding(vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (mode == "Pure black") {
                            Box(Modifier.size(20.dp).border(1.7.dp,color,androidx.compose.foundation.shape.CircleShape)
                                .background(androidx.compose.ui.graphics.Color.Black,androidx.compose.foundation.shape.CircleShape))
                        } else IconPic(icon,20,color)
                        Gap(4)
                        Txt(mode,13,if (active) 700 else 500,if (active) c.ink else c.mut,center=true)
                    }
                }
            }
        }
    }
}

package dev.gaurav.tasks

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import dev.gaurav.tasks.R.drawable as I

/** The queue is a session, never a second source of truth for task state. */
@Composable
fun ColumnScope.Focus(s: Session, b: Book) {
    val day = s.focusDay ?: s.day
    val queue =
        remember(b, s.focusQueue, day, s.day) {
            val open = b.agenda(day, s.day).open.associateBy { it.id }
            s.focusQueue.mapNotNull { open[it] }
        }
    val task = queue.firstOrNull()
    Head("Focus", s::back) {
        if (task != null) Hit(I.ic_dots, "Task actions") { s.props(task, Sheet.TASK_ACTIONS) }
    }
    if (task == null) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            if (b.prefs.scenery)
                Panorama(
                    c,
                    Modifier.fillMaxWidth()
                        .aspectRatio(SCENE_ASPECT)
                        .clip(RoundedCornerShape(20.dp)),
                )
            Empty(
                "All caught up",
                "There’s nothing left in this session.",
                I.ic_circle_check,
                "Back to my list",
                s::back,
            )
            Gap(24)
        }
        NoticeBar(s)
        return
    }
    key(task.id) {
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            FocusHeader(b.prefs, queue.size, day.label("EEE d MMM"))
            Gap(16)
            Column(Modifier.padding(horizontal = 5.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    b.project(task.project)?.let { p ->
                        Meta(ProjectSymbol.forProject(p).icon, p.name, c.projects[p.color])
                    }
                    if (task.deadline.isNotEmpty())
                        Meta(
                            I.ic_flag,
                            "Due " + task.deadline.dayLabel(s.day),
                            if (task.deadline <= s.day.toString()) c.warning else c.muted,
                        )
                    if (task.priority > 0) Meta(I.ic_star, priorities[task.priority], c.accent)
                    if (task.reminder > 0) Meta(I.ic_bell, task.reminder.clock(s.zone))
                }
                Gap(6)
                Txt(
                    task.title,
                    28,
                    700,
                    modifier =
                        Modifier.fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .semantics {
                                heading()
                                liveRegion = LiveRegionMode.Polite
                            }
                            .clickable(role = Role.Button, onClickLabel = "Open task details") {
                                s.details(task)
                            }
                            .padding(vertical = 4.dp),
                    lh = 35,
                )
                Row(
                    Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).clickable(
                        role = Role.Button
                    ) {
                        s.details(task)
                    },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Txt("Task details", 15, 600, c.action)
                    Space(4)
                    IconPic(I.ic_chevron_right, 17, c.action)
                }
            }
            Gap(8)
            TaskNotes(s, task)
            Gap(16)
        }
        NoticeBar(s)
        Row(
            Modifier.fillMaxWidth().padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (queue.size > 1) {
                Action("Skip", Modifier.weight(1f), soft = true) { s.skip(task.id) }
                Space(12)
            }
            Action(
                "Complete",
                Modifier.weight(1.8f),
                icon = if (compact) null else I.ic_check,
                enabled = !s.busy,
            ) {
                s.toggle(task)
            }
        }
    }
}

@Composable
private fun FocusHeader(prefs: Preferences, remaining: Int, date: String) {
    val scene = prefs.scenery && !compact
    Box(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(c.panel)
            .then(if (scene) Modifier.aspectRatio(SCENE_ASPECT) else Modifier)
    ) {
        if (scene)
            Panorama(
                c,
                Modifier.matchParentSize(),
                labelSpace(
                    androidx.compose.ui.platform.LocalDensity.current.fontScale,
                    remaining.toString().length * 2,
                ),
            )
        Column(Modifier.align(Alignment.CenterStart).padding(18.dp)) {
            Meta(I.ic_focus, date, c.ink)
            Gap(6)
            Txt("$remaining left", if (scene) 32 else 20, 700, c.primary)
        }
    }
}

package dev.gaurav.tasks

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import dev.gaurav.tasks.R.drawable as I

fun Session.newProject() {
    projectFromPicker = sheet == Sheet.CHOOSE_PROJECT
    if (!projectFromPicker) draftKey = ""
    projectDraft = Project(color = book.projects.size % 6)
    go(Page.NEW_PROJECT)
}

@Composable
fun More(s: Session, b: Book) {
    val active = remember(b.projects) { b.projects.filterNot { it.archived } }
    val counts = remember(b.tasks) { b.open.groupingBy { it.project }.eachCount() }
    Head("More") {
        Row(
            Modifier.heightIn(min = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(role = Role.Button) { s.go(Page.SETTINGS) }
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconPic(I.ic_settings, 19, c.action)
            Space(6)
            Txt("Settings", 15, 600, c.action)
        }
    }
    AppearanceBanner(s, b.prefs)
    Gap(18)
    Panel {
        MenuRow("All tasks", I.ic_list_check, value = b.open.size.toString()) {
            s.go(Page.ALL_TASKS)
        }
        Line(52)
        MenuRow(
            "Done",
            I.ic_circle_check,
            value = b.finished.size.toString(),
            iconColor = c.success,
        ) {
            s.go(Page.DONE)
        }
        Line(52)
        MenuRow("Trash", I.ic_trash, value = b.removed.size.toString(), iconColor = c.muted) {
            s.go(Page.TRASH)
        }
    }
    Gap(16)
    Section("Projects", "New project", s::newProject)
    Panel {
        if (active.isEmpty())
            MenuRow(
                "Create your first project",
                I.ic_folder,
                "Group related tasks by colour and icon",
                click = s::newProject,
            )
        else
            active.take(5).forEachIndexed { i, p ->
                if (i > 0) Line(52)
                ProjectRow(s, p, counts[p.id] ?: 0)
            }
    }
    Gap(10)
    Panel {
        MenuRow("All projects", I.ic_folder, value = active.size.toString()) { s.go(Page.PROJECTS) }
    }
}

@Composable
private fun AppearanceBanner(s: Session, prefs: Preferences) {
    Box(
        Modifier.fillMaxWidth()
            .heightIn(min = 104.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(c.panel)
            .clickable(role = Role.Button) { s.go(Page.APPEARANCE) }
    ) {
        if (prefs.scenery && !compact) {
            Box(Modifier.matchParentSize(), Alignment.CenterEnd) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(.54f)) {
                    SceneImage(c.art, Modifier.matchParentSize())
                    Box(
                        Modifier.matchParentSize()
                            .background(
                                androidx.compose.ui.graphics.Brush.horizontalGradient(
                                    .05f to c.panel,
                                    .48f to androidx.compose.ui.graphics.Color.Transparent,
                                )
                            )
                    )
                }
            }
        }
        Column(Modifier.padding(18.dp).align(Alignment.CenterStart)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconPic(I.ic_palette, 19, c.action)
                Space(6)
                Txt("Appearance", 15, 600, c.action)
                Space(4)
                IconPic(I.ic_chevron_right, 17, c.action)
            }
            Gap(8)
            Txt(c.world.title + " · " + prefs.theme.title, if (compact) 17 else 19, 700)
        }
    }
}

@Composable
fun ProjectRow(s: Session, project: Project, count: Int) {
    MenuRow(
        project.name,
        ProjectSymbol.forProject(project).icon,
        value = count.toString(),
        iconColor = c.projects[project.color],
    ) {
        s.openProject(project)
    }
}

@Composable
fun ProjectDirectory(s: Session, b: Book, archived: Boolean) {
    val projects = remember(b.projects, archived) { b.projects.filter { it.archived == archived } }
    val counts = remember(b.tasks) { b.open.groupingBy { it.project }.eachCount() }
    Head(s.page.title, s::back) {
        if (!archived) Hit(I.ic_plus, "New project", c.action, s::newProject)
    }
    Feed {
        if (archived && projects.isEmpty())
            item {
                Empty(
                    "No archived projects",
                    "Projects you archive will appear here.",
                    I.ic_archive,
                )
            }
        if (!archived)
            item {
                Panel {
                    MenuRow(
                        "Archived projects",
                        I.ic_archive,
                        value = b.projects.count { it.archived }.toString(),
                    ) {
                        s.go(Page.ARCHIVED_PROJECTS)
                    }
                }
                Gap(12)
                Section("${projects.size} active projects")
            }
        items(projects, key = { it.id }) { p ->
            if (archived)
                Panel(Modifier.padding(bottom = 10.dp)) {
                    MenuRow(
                        p.name,
                        ProjectSymbol.forProject(p).icon,
                        sub = "Restore project",
                        iconColor = c.projects[p.color],
                    ) {
                        s.save("Project restored") { it.put(p.copy(archived = false)) }
                    }
                }
            else ProjectRow(s, p, counts[p.id] ?: 0)
        }
        if (!archived)
            item {
                Gap(22)
                Action("New project", soft = true, icon = I.ic_plus, click = s::newProject)
            }
    }
}

@Composable
fun ProjectPage(s: Session, b: Book) {
    val project = b.project(s.projectId)
    if (project == null) {
        Head("Project unavailable", s::back)
        return
    }
    val open =
        remember(b.tasks, project.id) {
            b.open.filter { it.project == project.id }.sortedByDescending { it.priority }
        }
    val done = remember(b.tasks, project.id) { b.finished.filter { it.project == project.id } }
    val total = open.size + done.size
    val color = c.projects[project.color]
    Head("Project", s::back) {
        Hit(I.ic_dots, "Edit project") {
            s.projectDraft = project
            s.go(Page.EDIT_PROJECT)
        }
    }
    key(s.projectDone) {
        Feed {
            item("heading") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(54.dp)
                            .background(color.copy(.14f), RoundedCornerShape(18.dp)),
                        Alignment.Center,
                    ) {
                        IconPic(ProjectSymbol.forProject(project).icon, 27, color)
                    }
                    Space(12)
                    Column(Modifier.weight(1f)) {
                        Txt(project.name, 26, 700, modifier = Modifier.semantics { heading() })
                        Gap(2)
                        Txt("${open.size} open   ·   ${done.size} done", 14, 500, c.muted)
                    }
                }
                if (project.description.isNotBlank()) Hint(project.description)
                Gap(16)
                if (total > 0) {
                    ProgressRail(done.size.toFloat() / total, color)
                    Gap(16)
                }
                Tabs(listOf("Open", "Done"), if (s.projectDone) "Done" else "Open") {
                    s.projectDone = it == "Done"
                }
                Gap(10)
            }
            val list = if (s.projectDone) done else open
            if (list.isEmpty())
                item {
                    Empty(
                        if (s.projectDone) "Nothing completed yet" else "No tasks yet",
                        if (s.projectDone) "Finished tasks will appear here."
                        else "Add a task below. This project is already selected.",
                        I.ic_leaf,
                    )
                }
            taskItems(s, list)
        }
    }
}

@Composable
fun ProjectEditor(s: Session, b: Book) {
    val project = s.projectDraft
    val fresh = s.page == Page.NEW_PROJECT
    val duplicate =
        b.projects.any { it.id != project.id && it.name.equals(project.name.trim(), true) }
    val color = c.projects[project.color]
    val guessed = ProjectSymbol.forProject(project.copy(symbol = ""))
    Head(s.page.title, s::back)
    Field("Project name", project.name, { s.projectDraft = project.copy(name = it.take(120)) })
    if (duplicate) Txt("That name is already in use.", 14, 500, c.warning)
    Gap()
    Field(
        "Description",
        project.description,
        { s.projectDraft = project.copy(description = it) },
        2,
    )
    Gap()
    Section("Project colour")
    Panel {
        FlowRow(
            Modifier.fillMaxWidth().padding(8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            c.projects.forEachIndexed { i, hue ->
                Box(
                    Modifier.size(48.dp)
                        .clip(CircleShape)
                        .semantics {
                            selected = project.color == i
                            contentDescription = projectColors[i]
                        }
                        .clickable(role = Role.RadioButton) {
                            s.projectDraft = project.copy(color = i)
                        },
                    Alignment.Center,
                ) {
                    Dot(hue, 34)
                    if (i == project.color) IconPic(I.ic_check, 23, c.onPrimary)
                }
            }
        }
    }
    Gap(10)
    Section("Icon")
    Panel {
        MenuRow(
            "Automatic",
            guessed.icon,
            sub =
                if (project.symbol.isEmpty()) "Using " + guessed.label else "Suggest from the name",
            iconColor = color,
            switch = project.symbol.isEmpty(),
        ) {
            s.projectDraft = project.copy(symbol = if (project.symbol.isEmpty()) guessed.id else "")
        }
        Line()
        FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            ProjectSymbol.entries.forEach { item ->
                val active = project.symbol == item.id
                Box(
                    Modifier.size(48.dp)
                        .clip(CircleShape)
                        .semantics {
                            selected = active
                            contentDescription = item.label + " icon"
                        }
                        .clickable(role = Role.RadioButton) {
                            s.projectDraft = project.copy(symbol = item.id)
                        }
                        .then(if (active) Modifier.background(color) else Modifier),
                    Alignment.Center,
                ) {
                    IconPic(item.icon, 22, if (active) c.onPrimary else color)
                }
            }
        }
    }
    Gap(20)
    Action(
        if (fresh) "Create project" else "Save changes",
        enabled = project.name.isNotBlank() && !duplicate && !s.busy,
    ) {
        s.saveProject(project.copy(name = project.name.trim()), fresh)
    }
    if (!fresh) {
        Gap(16)
        Panel { MenuRow("Archive project", I.ic_archive) { s.sheet = Sheet.ARCHIVE_PROJECT } }
    }
}

private fun Session.saveProject(project: Project, fresh: Boolean) {
    val fromPicker = fresh && projectFromPicker
    val task = if (fromPicker && !editing) current else null
    val draft = if (fromPicker && editing) draftFor(draftKey) else null
    val route = contentKey
    save(
        after = {
            draft?.update(draft.fields.copy(project = project.id))
            if (contentKey == route) {
                back()
                if (fresh && !fromPicker) openProject(project)
                if (task != null) target = book.task(task.id)
            }
        }
    ) { book ->
        val next = book.put(project)
        if (task == null) next
        else {
            if (book.task(task.id) != task) throw StaleData()
            next.put(task.copy(project = project.id), "Project changed")
        }
    }
}

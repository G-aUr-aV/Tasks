package dev.gaurav.tasks

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import dev.gaurav.tasks.R.drawable as I
import java.time.LocalDate

/** One scroll owner per list. Headers can stay reachable with hundreds of tasks. */
@Composable
fun Feed(s: Session, content: LazyListScope.() -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = if (s.notice == null) 32.dp else 90.dp), content = content)
}

fun LazyListScope.taskItems(s: Session, list: List<Task>) {
    itemsIndexed(list, key = { _, t -> "row:" + t.id }, contentType = { _, _ -> "task" }) { i,t ->
        val movement = if (s.book.prefs.reduced) Modifier else Modifier.animateItem(fadeInSpec = null)
        TaskRow(s,t,movement,divider = i > 0)
    }
}

@Composable
fun Upcoming(s: Session, b: Book, today: LocalDate) {
    val selected = s.selected
    val groups = remember(b.tasks, today) { b.upcoming(today) }
    val week = remember(b, today) { b.agendas(today.plusDays(1),7,today) }
    Head("Upcoming") {
        if (selected != null) Link("Cancel") { s.selected = null }
        else Hit(I.ic_calendar_days,"Open planner",c.action) { s.openWeek(today.plusDays(1)) }
    }
    if (selected != null) {
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt("${selected.size} selected",16,600,modifier = Modifier.weight(1f))
            Space(6)
            Action("Move " + quantity(selected.size),Modifier,enabled=selected.isNotEmpty()) { s.sheet=Sheet.MOVE_TASKS }
        }
    }
    Feed(s) {
        item("week") {
            if (selected == null) {
                Section("Next 7 days",if (groups.isNotEmpty()) "Select tasks" else null) { s.selected=emptySet() }
                WeekStrip(week,null,s::openWeek)
                Gap(12)
            }
        }
        if (groups.isEmpty()) item {
            Empty("No upcoming plans","Add a task for tomorrow or choose another day above.",I.ic_calendar_week)
        }
        groups.forEach { (day,items) ->
            item("group:$day") {
                Gap(8)
                Section(
                    if (day == today.plusDays(1)) "Tomorrow  ·  " + day.label("EEE d MMM")
                    else day.label(if (day.year==today.year) "EEEE d MMM" else "EEE d MMM yyyy"),
                    if (selected == null) "Add task" else null
                ) { s.planDraft(day.toString()) }
            }
            taskItems(s,items)
        }
    }
}

@Composable
fun AllTasks(s: Session, b: Book, today: LocalDate) {
    val filter = s.filter
    val groups = remember(b.tasks, today, filter) { b.groupOpen(today,filter) }
    Head("All tasks", if (s.pages.size > 1) s::back else null) {
        Hit(I.ic_list_filter,"Filter tasks",c.action) { s.sheet=Sheet.FILTER_TASKS }
    }
    if (filter != TaskFilter.ALL) Section(filter.title,"Clear filter") { s.filter=TaskFilter.ALL }
    key(filter) {
        Feed(s) {
            if (groups.isEmpty()) item {
                Empty(if (filter == TaskFilter.ALL) "No open tasks" else "No matches",
                    "Add a task below or check Done for completed tasks.",I.ic_list_check)
            }
            groups.forEach { (group,tasks) ->
                item("group:$group") { Section(group) }
                taskItems(s,tasks)
            }
        }
    }
}

@Composable
fun Search(s: Session, b: Book) {
    val query=s.query.trim()
    val scope=s.searchScope
    val results=remember(b.tasks,b.projects,query,scope) { b.search(query,scope) }
    val typing=WindowInsets.ime.getBottom(LocalDensity.current)>0
    if (!typing) Head("Search") else Gap(6)
    Panel {
        Row(Modifier.heightIn(min=56.dp).padding(start = 16.dp,end = 6.dp),verticalAlignment=Alignment.CenterVertically) {
            IconPic(I.ic_search,22,c.action)
            Space(10)
            BasicTextField(s.search,Modifier.weight(1f).heightIn(min=48.dp).semantics { contentDescription="Search tasks" },
                textStyle=style(16,500),lineLimits=TextFieldLineLimits.SingleLine,
                inputTransformation = InputTransformation.maxLengthTrim(2000),
                cursorBrush=SolidColor(c.action),
                decorator={ inner ->
                    Box(Modifier.fillMaxWidth(), contentAlignment=Alignment.CenterStart) {
                        if (s.query.isEmpty()) Txt("Tasks, notes, projects…",16,400,c.mut,lines=1)
                        inner()
                    }
                })
            if (s.query.isNotEmpty()) Hit(I.ic_x,"Clear search") { s.search.clearText() }
        }
    }
    Gap(8)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        for (option in SearchScope.entries) {
            val selected=scope==option
            Box(Modifier.heightIn(min=48.dp).clip(CircleShape).semantics { this.selected=selected }
                .clickable(role=Role.Tab) { s.searchScope=option },Alignment.Center) {
                Box(Modifier.background(if(selected)c.btn else c.panel,CircleShape).padding(horizontal=16.dp,vertical=8.dp)) {
                    Txt(option.label,14,600,if(selected)c.on else c.mut)
                }
            }
        }
    }
    key(query,scope) {
        Feed(s) {
            if (results.titles.isNotEmpty()) {
                item("titles") { Section(if(query.isEmpty() && scope==SearchScope.ALL)"Recently updated" else quantity(results.titles.size)) }
                taskItems(s,results.titles)
            }
            if (results.notes.isNotEmpty()) {
                item("notes") { Section(if(results.notes.size==1)"1 matching note" else "${results.notes.size} matching notes") }
                items(results.notes,key={ "note:"+it.id }) { task ->
                    Panel(Modifier.padding(bottom=8.dp)) {
                        MenuRow(task.title,I.ic_note,sub=task.excerpt(query)) { s.details(task) }
                    }
                }
            }
            if (results.projects.isNotEmpty()) {
                item("projects") { Section(if(query.isEmpty())"Recent projects" else "Projects") }
                items(results.projects,key={ "project:"+it.id }) { p ->
                    ProjectRow(s,p,b.open.count { it.project==p.id })
                }
            }
            if (results.empty) item {
                if (query.isEmpty() && scope==SearchScope.ALL) {
                    Empty("Search your list","Find tasks by title, project, label or a line from your notes.",I.ic_search)
                } else Empty("No matches","Try a different word or include all tasks.",I.ic_search,"Reset search") {
                    s.search.clearText()
                    s.searchScope=SearchScope.ALL
                }
            }
        }
    }
}

@Composable
fun Done(s: Session, b: Book, today: LocalDate) {
    val zone=s.zone
    val groups=remember(b.tasks,zone) { b.finished.groupBy { it.done.at(zone).toLocalDate() } }
    Head("Done",s::back)
    Feed(s) {
        if (groups.isEmpty()) item { Empty("No completed tasks","Tap a task’s circle to mark it done.",I.ic_circle_check) }
        groups.forEach { (day,list) ->
            item("group:$day") {
                Section(when (day) { today->"Today  ·  "; today.minusDays(1)->"Yesterday  ·  "; else->"" } + day.label("EEE d MMM yyyy"))
            }
            taskItems(s,list)
        }
        if (groups.isNotEmpty()) item { Hint("Tap a checkmark to reopen a task.") }
    }
}

@Composable
fun Trash(s: Session, b: Book) {
    val removed=remember(b.tasks) { b.removed }
    Head("Trash",s::back)
    Feed(s) {
        if (removed.isEmpty()) item { Empty("Trash is empty","Tasks you remove appear here.",I.ic_trash) }
        items(removed, key={ it.id }) { task ->
            Panel(Modifier.padding(bottom=12.dp)) {
                Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Txt(task.title,16,600)
                        Gap(6)
                        Txt("Returns to " + if(task.done==0L)"All tasks" else "Done",13,500,c.mut)
                    }
                    Space()
                    Action("Restore",Modifier,soft=true) { s.trash(task) }
                }
            }
        }
    }
}

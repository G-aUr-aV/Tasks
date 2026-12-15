@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
package dev.gaurav.tasks

import androidx.compose.foundation.text.input.*

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.activity.compose.BackHandler
import kotlinx.coroutines.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import dev.gaurav.tasks.R.drawable as I

@Composable fun OtherPage(s:Session,b:Book) {
    when(s.page) {
        "More" -> More(s,b)
        "All tasks" -> AllTasks(s,b)
        "Upcoming" -> Upcoming(s,b)
        "Search" -> Search(s,b)
        "Done" -> Done(s,b)
        "Trash" -> {
            Head("Trash",s::back)
            if(b.removed.isEmpty()) Empty("Trash is empty","Removed tasks will appear here.",I.ic_trash)
            else Section("Removed tasks")
            b.removed.forEach { t ->
                Panel { Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Txt(t.title,16,500);Gap(6);Txt("Returns to "+if(t.done==0L)"Tasks" else "Done",13,400,c.mut)
                    }
                    Space();Action("Restore",Modifier,soft=true){s.trash(t)}
                } };Gap(12)
            }
        }
        "Projects","Archived projects","Project","New project","Edit project" -> Projects(s,b)
        "Task details","Earlier versions","Review changes" -> Details(s,b)
        else -> Settings(s,b)
    }
}
@Composable fun Upcoming(s:Session,b:Book) {
    val selected=s.selected
    val groups=b.open.filter { it.plan>s.day.toString() }.groupBy { it.plan }.toSortedMap()
    Head("Upcoming") { if(selected!=null) Link("Cancel"){s.selected=null} }
    if(selected==null) {
        Composer(s)
        Gap(9)
        if(groups.isNotEmpty()) Section(if(groups.lastKey()<=s.day.plusDays(7).toString())"Next 7 days" else "Planned tasks","Select tasks"){s.selected=emptySet()}
    } else {
        Section("${selected.size} selected")
        Action("Move "+quantity(selected.size),enabled=selected.isNotEmpty(),icon=I.ic_calendar_week) { s.sheet="Move tasks" }
    }
    if(groups.isEmpty()) Empty("No upcoming plans","Add a task for tomorrow or choose a date above.",I.ic_calendar_week)
    groups.forEach { (date,items) ->
        Gap(8)
        val d=date.date()
        Section(if(d==s.day.plusDays(1))"Tomorrow  ·  "+d.label("EEE d MMM") else d.label(if(d.year==s.day.year)"EEEE d MMM" else "EEE d MMM yyyy"),
            if(selected==null)"Add task" else null) {
            s.drafts[s.page]=(s.drafts[s.page]?:s.initial()).copy(plan=date)
            s.draftKey=s.page;s.focus++
        }
        TaskList(s,items)
    }
}
@Composable fun AllTasks(s:Session,b:Book) {
    Head("All tasks"){ Hit(I.ic_list_filter,"Filter tasks"){s.sheet="Filter tasks"} }
    Composer(s)
    val day=s.day.toString()
    val open=b.open.filter { t -> when(s.filter) {
        "High priority" -> t.priority==3
        "Has deadline" -> t.deadline!=""
        "Overdue" -> t.deadline!="" && t.deadline<day
        "No project" -> t.project==""
        "Reminders" -> t.reminder>0
        "Repeating" -> t.repeat!="Never"
        else -> true
    } }.sortedByDescending { it.priority }
    if(s.filter!="All") Section(s.filter,"Clear filter"){ s.filter="All" }
    if(open.isEmpty()) Empty(if(s.filter=="All")"No open tasks" else "No matches","Add a task above or check Done for completed tasks.",I.ic_list_check)
    listOf("Unscheduled" to open.filter { it.plan.isEmpty() },
        "Today and earlier" to open.filter { it.plan.isNotEmpty() && it.plan<=day },
        "Upcoming" to open.filter { it.plan>day }.sortedBy { it.plan }).forEach { (name,tasks) ->
        if(tasks.isNotEmpty()) { Gap(8);Section(name);TaskList(s,tasks) }
    }
}
@Composable fun Search(s:Session,b:Book) {
    Head("Search")
    Panel(high=true,r=19){
        Row(Modifier.heightIn(min=60.dp).padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically) {
            IconPic(I.ic_search,24); Space(10)
            BasicTextField(s.search,Modifier.weight(1f).semantics {contentDescription="Search tasks"},
                textStyle=style(16,400),lineLimits=TextFieldLineLimits.SingleLine,cursorBrush=SolidColor(c.action),
                decorator={ inner -> if(s.query=="")Txt("Find a task, note or project",16,400,c.mut,lines=1);inner() })
            if(s.query.isNotEmpty()) Hit(I.ic_x,"Clear search"){s.search.clearText()}
        }
    }
    val q=s.query.trim()
    val matches=b.tasks.filter { it.trash==0L && (q.isNotEmpty()||it.open) }.sortedByDescending { it.updated }
    val titles=matches.filter { t -> listOf(t.title,b.project(t.project)?.name?:"",t.labels.joinToString()).any { it.contains(q,true) } }
    val notes=matches.filter { q.isNotEmpty() && it !in titles && it.notes.contains(q,true) }
    val projects=b.projects.filter { !it.archived && it.name.contains(q,true) }
    Gap(16)
    if(titles.isNotEmpty()){
        Section(if(q=="")"Recently updated" else quantity(titles.size));TaskList(s,if(q=="")titles.take(4) else titles)
    }
    if(notes.isNotEmpty()){
        Section(if(notes.size==1)"1 matching note" else "${notes.size} matching notes")
        Panel {
            notes.forEach { t ->
                val start=(t.notes.indexOf(q,ignoreCase=true)-24).coerceAtLeast(0)
                MenuRow(t.title,sub=t.notes.drop(start).take(116)){s.details(t)}
            }
        }
    }
    if(projects.isNotEmpty()) {
        Gap(10);Section(if(q=="")"Recent projects" else "Projects")
        ProjectList(s,if(q=="")projects.takeLast(3) else projects)
    }
    if(titles.isEmpty()&&notes.isEmpty()&&projects.isEmpty()) {
        if(q.isEmpty()) Empty("Search your list","Once you add tasks, you can find them by title, project, label or note.",I.ic_search)
        else Empty("No matches","Try a shorter name or search for a word from the notes.",I.ic_search,"Clear search"){s.search.clearText()}
    }
}
@Composable fun Done(s:Session,b:Book) {
    Head("Done",s::back)
    if(b.finished.isEmpty())Empty("No completed tasks","Use the circle next to a task to mark it done.",I.ic_circle_check)
    b.finished.groupBy { it.done.at(s.zone).toLocalDate() }.forEach { (date,list) ->
        Section(when(date){s.day->"Today  ·  ";s.day.minusDays(1)->"Yesterday  ·  ";else->""}+date.label("EEE d MMM yyyy"))
        TaskList(s,list); Gap(10)
    }
    if(b.finished.isNotEmpty()) Hint("Tap a checkmark to reopen a task.")
}
fun Session.newProject(){
    projectFromPicker=sheet=="Choose project"
    projectDraft=Project(color=book.projects.size%6)
    go("New project")
}
@Composable fun More(s:Session,b:Book){
    Head("More")
    Panel{
        MenuRow("All tasks",I.ic_list_check,value=b.open.size.toString()){s.go("All tasks")};Line(52)
        MenuRow("Done",I.ic_circle_check,value=b.finished.size.toString()){s.go("Done")};Line(52)
        MenuRow("Trash",I.ic_trash,value=b.removed.size.toString()){s.go("Trash")}
    }
    Gap(16)
    Section("Projects","New project"){s.draftKey="";s.newProject()}
    val projects=b.projects.filterNot { it.archived }.take(5)
    if(projects.isEmpty()) Panel { MenuRow("Create your first project",I.ic_folder,"Group related tasks by colour"){s.draftKey="";s.newProject()} }
    else ProjectList(s,projects)
    Gap(22)
    Panel {
        MenuRow("All projects",I.ic_folder){s.go("Projects")};Line(52)
        MenuRow("Settings",I.ic_settings){s.go("Settings")}
    }
}
@Composable fun ProjectList(s:Session,list:List<Project>){
    Panel {
        list.forEachIndexed { i,p ->
            if(i>0) Line(52)
            MenuRow(p.name,dot=c.projects[p.color],value=s.book.open.count { it.project==p.id }.toString()){s.openProject(p)}
        }
    }
}
@Composable fun Projects(s:Session,b:Book) {
    when(s.page){
        "Project" -> {
            val p=b.project(s.projectId)?:return
            val open=b.open.filter { it.project==p.id }
            val done=b.finished.filter { it.project==p.id }
            Head(p.name,s::back){Hit(I.ic_dots,"Edit project"){s.projectDraft=p;s.go("Edit project")}}
            Row(Modifier.padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically){
                Dot(c.projects[p.color],12);Space(10);Txt("${open.size} open   ·   ${done.size} done",15,500,c.mut)
            }
            if(p.description.isNotEmpty()) Hint(p.description)
            Gap();Tabs(listOf("Open","Done"),if(s.projectDone)"Done" else "Open"){s.projectDone=it=="Done"}
            Gap()
            if(!s.projectDone){Composer(s,"Project:"+p.id);Gap(20)}
            val list=if(s.projectDone)done else open
            if(list.isEmpty())Empty(if(s.projectDone)"Nothing completed yet" else "No tasks yet",
                if(s.projectDone)"Finished tasks will appear here." else "Add a task above. This project is already selected.",I.ic_leaf)
            else TaskList(s,list)
        }
        "New project","Edit project" -> {
            val p=s.projectDraft
            val fresh=s.page=="New project"
            val duplicate=b.projects.any { it.id!=p.id&&it.name.equals(p.name.trim(),true) }
            Head(s.page,s::back)
            Field("Project name",p.name,{s.projectDraft=p.copy(name=it.take(120))})
            if(duplicate)Txt("That name is already in use.",14,500,c.warn)
            Gap()
            Field("Description",p.description,{s.projectDraft=p.copy(description=it)},2)
            Gap();Section("Project colour")
            Panel {
                Row(Modifier.fillMaxWidth().padding(vertical=14.dp)){
                    c.projects.forEachIndexed { i,color ->
                        Box(Modifier.weight(1f).height(48.dp).semantics {
                            selected=p.color==i
                            contentDescription=listOf("Amber","Green","Olive","Pink","Purple","Blue")[i]
                        }.clickable {s.projectDraft=p.copy(color=i)},Alignment.Center) {
                            Dot(color,34); if(i==p.color)IconPic(I.ic_check,23,if(c.dark)Color.Black else Color.White)
                        }
                    }
                }
            }
            Gap(22)
            if(!fresh) { Panel { MenuRow("Archive project",I.ic_archive){s.sheet="Archive project"} };Gap(24) }
            Action(if(fresh)"Create project" else "Save changes",enabled=p.name.isNotBlank()&&!duplicate){
                val item=p.copy(name=p.name.trim())
                s.save(after={
                    s.back()
                    if(fresh) {
                        if(s.projectFromPicker && s.editing)
                            s.drafts[s.draftKey]=s.drafts.getValue(s.draftKey).copy(project=p.id)
                        else if(s.projectFromPicker) { val t=s.current!!;s.applyField(t.copy(project=p.id),"Project changed") }
                        else s.openProject(item)
                    }
                }) { it.put(item) }
            }
        }
        else -> {
            val archived=s.page=="Archived projects"
            val list=b.projects.filter { it.archived==archived }
            Head(s.page,s::back) { if(!archived)Hit(I.ic_plus,"New project"){s.draftKey="";s.newProject()} }
            if(archived) {
                if(list.isEmpty())Empty("No archived projects","Projects you archive will appear here.",I.ic_archive)
                list.forEach { p ->
                    Panel {MenuRow(p.name,sub="Restore project",dot=c.projects[p.color]) {
                        s.save("Project restored"){it.put(p.copy(archived=false))}
                    } };Gap()
                }
            } else {
                Section("${list.size} active projects");ProjectList(s,list)
                Gap(24)
                Panel { MenuRow("Archived projects",I.ic_archive,value=b.projects.count { it.archived }.toString()){s.go("Archived projects")} }
                Gap(24)
                Action("New project",soft=true,icon=I.ic_plus){s.draftKey="";s.newProject()}
            }
        }
    }
}

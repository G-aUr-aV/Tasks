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

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.os.Build

@Composable fun SheetContent(s:Session,b:Book) {
    val name=s.sheet
    val state=rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    val clipboard=LocalClipboard.current
    val copyScope=rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest={s.sheet=Sheet.NONE},sheetState=state,containerColor=c.sheet,
        shape=RoundedCornerShape(topStart=28.dp,topEnd=28.dp),
        dragHandle={Box(Modifier.padding(top=10.dp,bottom=14.dp).size(38.dp,4.dp).background(c.mut.copy(.36f),CircleShape))}){
        key(name) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal=20.dp).padding(bottom=24.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Txt(if(name==Sheet.MOVE_TASKS)"Move "+quantity(s.selected.orEmpty().size) else name.title,24,700,modifier=Modifier.weight(1f))
                    Hit(I.ic_x,"Close"){s.sheet=Sheet.NONE}
                }
                Gap(10)
                when(name){
                    Sheet.FILTER_TASKS -> Choices(TaskFilter.entries.map { it.title },s.filter.title){ title ->
                        s.filter=TaskFilter.entries.single { it.title==title };s.sheet=Sheet.NONE
                    }
                    Sheet.CHECKLISTS -> ChecklistPicker(s, b)
                    Sheet.DISCARD_DRAFT -> {
                        Hint("This will clear the title, notes and dates you haven’t saved.")
                        Action("Discard draft",danger = true,click = s::discardDraft)
                        Link("Keep editing") { s.sheet=Sheet.NONE }
                    }
                    Sheet.MOVE_TASKS -> DateFields(s,null)
                    Sheet.ARCHIVE_PROJECT -> {
                        Hint("Archive ${s.projectDraft.name}? Open tasks stay in All tasks. You can restore the project later.")
                        Gap();Action("Archive project"){
                            val p=b.project(s.projectDraft.id)?:return@Action
                            s.save("Project archived",after={s.home(Page.MORE)}) {it.put(p.copy(archived=true))}
                        }
                    }
                    Sheet.TASK_ACTIONS -> {
                        val t=s.current?:return@Column MissingTask(s)
                        Panel {
                            if(s.page!=Page.TASK_DETAILS)MenuRow("Open details",I.ic_note){s.details(t)}
                            MenuRow("Copy name",I.ic_copy){copyScope.launch { clipboard.setClipEntry(ClipEntry(android.content.ClipData.newPlainText("Task",t.title))) };s.sheet=Sheet.NONE;s.notice=Notice("Task name copied")}
                            MenuRow("Reschedule",I.ic_calendar_week){s.sheet=Sheet.PLAN_FOR}
                            MenuRow("Set reminder",I.ic_bell){s.sheet=Sheet.SET_REMINDER}
                            MenuRow("Earlier versions",I.ic_history){s.go(Page.EARLIER_VERSIONS)}
                            MenuRow("Move to Trash",I.ic_trash,danger=true){s.trash(t)}
                        }
                    }
                    Sheet.ADD_STEP -> s.fieldTask?.let { StepEditor(s,it) } ?: MissingTask(s)
                    Sheet.ALLOW_TASK_REMINDERS -> NotificationAccess(s)
                    Sheet.CHOOSE_PROJECT,Sheet.EDIT_NOTES,Sheet.PLAN_FOR,Sheet.DEADLINE,Sheet.PRIORITY,Sheet.LABELS,Sheet.SET_REMINDER,Sheet.REPEAT,
                    Sheet.EDIT_TITLE,Sheet.ADD_DETAILS,Sheet.ADD_A_PROPERTY -> s.fieldTask?.let { TaskFields(s,b,it) } ?: MissingTask(s)
                    Sheet.TEXT_SIZE, Sheet.OPEN_ON, Sheet.WEEK_STARTS_ON, Sheet.SNOOZE_FOR, Sheet.TIME_ZONE -> SettingsSheet(s,b)
                    Sheet.NONE -> Unit
                }
            }
        }
    }
}

@Composable
private fun MissingTask(s: Session) {
    Hint("This item is no longer available. Return to your list to see the latest changes.")
    Action("Back to list") { s.home() }
}

@Composable private fun TaskFields(s:Session,b:Book,t:Task){
    when(s.sheet){
        Sheet.EDIT_TITLE -> {
            var title by rememberSaveable { mutableStateOf(t.title) }
            Field("Task title",title,{title=it.take(2000)},2);Gap()
            Action("Save title",enabled=title.isNotBlank()){s.applyField(t.copy(title=title.trim()),"Title edited")}
        }
        Sheet.CHOOSE_PROJECT -> {
            Panel {
                MenuRow("No project",I.ic_folder,value=if(t.project=="")"✓" else ""){s.applyField(t.copy(project=""),"Project removed")}
                b.projects.filterNot { it.archived }.forEach { p ->
                    Line(52);MenuRow(p.name,ProjectSymbol.forProject(p).icon,iconColor=c.projects[p.color],value=if(t.project==p.id)"✓" else ""){
                        s.applyField(t.copy(project=p.id),"Project changed")
                    }
                }
                Line(52);MenuRow("New project",I.ic_plus){ s.newProject() }
            }
            Hint("You can change the project after saving.")
        }
        Sheet.PLAN_FOR,Sheet.DEADLINE -> DateFields(s,t)
        Sheet.PRIORITY -> Choices(priorities,priorities[t.priority]){
            s.applyField(t.copy(priority=priorities.indexOf(it)),"Priority changed")
        }
        Sheet.LABELS -> {
            var text by rememberSaveable {mutableStateOf(t.labels.joinToString(", "))}
            val labels=text.split(',').map { it.trim() }.filter(String::isNotBlank).distinct()
            Field("Separate labels with commas",text,{text=it.take(1200)})
            val recent=b.tasks.sortedByDescending {it.updated}.flatMap { it.labels }.distinct().take(10)
            if(recent.isNotEmpty()){
                Section("Recently used")
                FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    recent.forEach { label -> Chip(label,if(label in labels)I.ic_check else null,label in labels){
                        text=(if(label in labels) labels-label else labels+label).joinToString(", ")
                    } }
                }
            }
            Gap();Action("Apply labels"){s.applyField(t.copy(labels=labels),"Labels changed")}
        }
        Sheet.EDIT_NOTES -> NotesEditor(s,t)
        Sheet.SET_REMINDER -> ReminderField(s,t)
        Sheet.REPEAT -> {
            var frequency by rememberSaveable {mutableStateOf(t.repeat)}
            var every by rememberSaveable {mutableStateOf(t.every.toString())}
            FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                intervals.forEach { n -> Chip(n,on=n==frequency){frequency=n} }
            }
            Gap()
            val count=every.toIntOrNull()?:0
            val next=t.copy(repeat=frequency,every=if(frequency=="Never")1 else count)
            val occurrence = remember(next,s.day,s.zone) { next.nextOccurrence(s.day,s.zone) }
            if(frequency!="Never"){
                val unit=mapOf("Daily" to "days","Weekly" to "weeks","Monthly" to "months","Yearly" to "years")[frequency]
                Field("Repeat every ($unit)",every,{every=it.filter(Char::isDigit).take(3)},keyboard=KeyboardType.Number)
                if(occurrence != null) Hint("Completing this task creates the next one for " + occurrence.plan.label("EEEE d MMMM yyyy") + ".")
                else if (count>0) Hint("The next task would go beyond the last supported year. Choose a shorter interval or an earlier date.")
                else Hint("Choose an interval from 1 to 999.")
            }
            Gap();Action("Save repeat",enabled=frequency=="Never" || occurrence!=null){s.applyField(next,"Repeat changed")}
        }
        else -> {
            Panel {
                if (s.editing) {
                    MenuRow("Checklists", I.ic_list_check, "Use a starter or reuse your own steps") {
                        s.checklistIndex = -1
                        s.sheet = Sheet.CHECKLISTS
                    }
                    Line(52)
                }
                MenuRow("Deadline",I.ic_flag,t.deadline.ifBlank{"Optional"}){s.sheet=Sheet.DEADLINE};Line(52)
                MenuRow("Reminder",I.ic_bell,if(t.reminder>0)t.reminder.stamp(s.zone) else "Choose a date and time"){s.sheet=Sheet.SET_REMINDER};Line(52)
                MenuRow("Repeat",I.ic_repeat,t.repeat){s.sheet=Sheet.REPEAT};Line(52)
                MenuRow("Priority",I.ic_flag,value=priorities[t.priority]){s.sheet=Sheet.PRIORITY};Line(52)
                MenuRow("Labels",I.ic_tag,t.labels.joinToString(", ")){s.sheet=Sheet.LABELS}
                if(s.editing){Line(52);MenuRow("Notes and checklist",I.ic_note){s.sheet=Sheet.EDIT_NOTES}}
            }
            if (s.editing && s.draftFor(s.draftKey)?.changed == true) {
                Link("Discard draft", c.danger) { s.sheet=Sheet.DISCARD_DRAFT }
            }
            Gap();Action(if(s.editing)"Back to draft" else "Back to task",soft=true){s.sheet=Sheet.NONE}
        }
    }
}
@Composable private fun DateFields(s:Session,t:Task?) {
    val due=s.sheet==Sheet.DEADLINE
    val tasks=if(t==null)s.book.open.filter {it.id in s.selected.orEmpty()} else listOf(t)
    var date by rememberSaveable {mutableStateOf(if(due)t!!.deadline else t?.plan?:s.day.plusDays(1).toString())}
    val missed=tasks.filter { !due && it.deadline!="" && it.deadline<date }
    val equal=tasks.filter { !due && it.deadline!="" && it.deadline==date }
    val late=missed.isNotEmpty() || (due && date!="" && t!!.plan>date)
    FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        listOf("Today" to s.day.toString(),"Tomorrow" to s.day.plusDays(1).toString(),"No date" to "").forEach { (label,value) ->
            Chip(label,if(label=="Today")I.ic_sun else null,date==value){date=value}
        }
    }
    CalendarGrid(s,date){ date=it }
    Gap(8)
    when {
        missed.isNotEmpty() -> Info("This plan misses "+if(missed.size==1)"a deadline" else "${missed.size} deadlines",
            missed.take(3).joinToString("\n") { "“"+it.title+"” is due "+it.deadline.date().label()+"." })
        late -> Info("Deadline before plan","The task is planned for ${t!!.plan.date().label()}.")
        equal.isNotEmpty() -> Info("On the deadline","Moving the plan won’t change the deadline.",I.ic_flag)
        else -> Hint(if(due)"The deadline stays put if you move the plan." else "Today also shows any task with a deadline that’s due or overdue.")
    }
    Gap(10)
    fun commit(){
        if(t==null){
            val ids=s.selected.orEmpty()
            s.save(quantity(ids.size)+" moved",after={s.sheet=Sheet.NONE;s.selected=null}){it.move(ids,date)}
        } else if(due) s.applyField(t.copy(deadline=date),"Deadline changed")
        else s.applyField(t.copy(plan=date),"Plan changed")
    }
    if(late){
        Action("Choose another day"){date=if(due)t!!.plan else missed.minOf { it.deadline }}
        Box(Modifier.fillMaxWidth(),Alignment.Center){Link(if(due)"Set anyway" else "Move anyway"){commit()}}
    } else Action(when { date==""-> if(due)"Clear deadline" else "Remove plan"
        due -> "Set deadline for "+date.date().label()
        t==null -> "Move to "+date.date().label()
        else -> "Plan for "+date.dayLabel(s.day) }){commit()}
}
@Composable private fun NotificationAccess(s:Session) {
    val context=LocalContext.current
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){
        s.sheet=Sheet.NONE
        if(!it) s.go(Page.REMINDERS)
    }
    Hint("Android needs permission to show task notifications. Your list remains available with notifications off.")
    Gap()
    Action("Continue to Android"){
        if(Build.VERSION.SDK_INT>=33)permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        else { openNotificationSettings(context);s.sheet=Sheet.NONE }
    }
    Link("Keep notifications off"){s.sheet=Sheet.NONE}
}

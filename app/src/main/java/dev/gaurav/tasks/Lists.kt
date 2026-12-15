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

@Composable fun Composer(s:Session,key:String=s.page) {
    val start=remember(key,s.day,s.projectId){ s.initial(key) }
    val t=s.drafts[key] ?: start
    val fm=LocalFocusManager.current
    val focus=remember { FocusRequester() }
    var active by remember { mutableStateOf(false) }
    val input=remember(key) { TextFieldState(t.title) }
    val title=input.text.toString()
    SideEffect { if(t.title!=title) s.drafts[key]=t.copy(title=title) }
    val enabled=title.isNotBlank()&&!s.busy
    fun submit(){if(enabled)s.add(key,t.copy(title=title)){input.clearText();fm.clearFocus()} }
    LaunchedEffect(s.focus){ if(s.focus>0 && key==s.draftKey) {focus.requestFocus();s.focus=0} }
    Panel(high=active,focus=active,r=20){
        Gap(5)
        Row(Modifier.fillMaxWidth().heightIn(min=48.dp).padding(start=4.dp,end=8.dp),verticalAlignment=Alignment.CenterVertically) {
            Box(Modifier.size(45.dp,48.dp).clickable(onClickLabel="New task"){ focus.requestFocus() },Alignment.Center) {
                Box(Modifier.size(26.dp).background(gradient,CircleShape),Alignment.Center){IconPic(I.ic_plus,20,Color.White)}
            }
            BasicTextField(input,
                Modifier.weight(1f).focusRequester(focus).onFocusChanged { active=it.isFocused }
                    .semantics { contentDescription="Task title" }.padding(vertical=10.dp),
                inputTransformation=InputTransformation.maxLengthTrim(2000),lineLimits=TextFieldLineLimits.SingleLine,textStyle=style(16,600),cursorBrush=SolidColor(c.action),
                keyboardOptions=KeyboardOptions(capitalization=KeyboardCapitalization.Sentences,imeAction=ImeAction.Done),
                onKeyboardAction={submit()},decorator={ inner ->
                    if(title.isEmpty()) Txt("Add a task…",17,400,c.mut,lines=1)
                    inner()
                })
            Space(4)
            Box(Modifier.size(if(compact)58.dp else 70.dp,48.dp).clickable(enabled=enabled,role=Role.Button){submit()},
                Alignment.Center) {
                Box(Modifier.fillMaxWidth().heightIn(min=42.dp).background(if(enabled)c.btn else c.mut.copy(.09f),RoundedCornerShape(13.dp)),Alignment.Center){
                    Txt("Add",15,600,if(enabled)c.on else c.mut)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start=if(compact)10.dp else 48.dp,end=6.dp),verticalAlignment=Alignment.CenterVertically) {
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Chip(s.book.project(t.project)?.name?:"No project",I.ic_folder){s.draft(key,t,"Choose project")}
                Chip(t.plan.dayLabel(s.day),I.ic_calendar_week){s.draft(key,t,"Plan for")}
                if(t.deadline!="") Chip("Due "+t.deadline.dayLabel(s.day),I.ic_flag){s.draft(key,t,"Deadline")}
                if(t.notes.isNotEmpty()) Chip("Notes",I.ic_note){s.draft(key,t,"Edit notes")}
            }
            if(active || title.isNotEmpty()) Hit(I.ic_dots,"Add details"){s.draft(key,t,"Add details")}
        }
        Gap(7)
    }
}

@Composable fun Today(s:Session,b:Book,day:LocalDate) {
    val tasks=b.tasks.filter { it.today(day) }.sortedWith(compareByDescending<Task>{it.priority}.thenByDescending { it.created })
    val count=b.finished.count { it.done.at(s.zone).toLocalDate()==day }
    DayHead(day,count,count+tasks.size,b.prefs.reduced)
    Composer(s)
    if(tasks.isEmpty()) {
        Gap(38)
        if(count==0) {
            val context=LocalContext.current
            val text=when {
                CalendarSettings(context).enabled -> "Add a task above. Dated tasks also appear in Google Calendar."
                DriveSettings(context).configured -> "Add a task above. It will be included in your next backup."
                else -> "Add a task above. Your list stays on this phone unless you turn on sharing or save a backup."
            }
            Empty("Your day is open",text,I.ic_sun,if(b.tasks.isEmpty())"Restore from Drive" else "All tasks"){
                s.go(if(b.tasks.isEmpty())"Google Drive backup" else "All tasks")
            }
        }
        else Empty("All done for today","You finished $count ${if(count==1)"task" else "tasks"}. Tomorrow’s plans are in Upcoming.",I.ic_circle_check,"View Done"){s.go("Done")}
    } else {
        Gap(3); Section(quantity(tasks.size),"All tasks"){s.go("All tasks")}
        TaskList(s,tasks)
    }
}
fun quantity(n:Int)="$n "+if(n==1)"task" else "tasks"

@Composable fun TaskList(s:Session,tasks:List<Task>) {
    if(tasks.isEmpty())return
    Panel {
        tasks.forEachIndexed { idx,t ->
            key(t.id){
                if(idx>0) Line(49)
                TaskRow(s,t)
            }
        }
    }
}
@Composable fun TaskRow(s:Session,t:Task) {
    val project=s.book.project(t.project)
    val color=project?.let { c.projects[it.color] } ?: c.mut
    val done=t.done!=0L
    val selection=s.selected
    val chosen=selection?.contains(t.id)==true
    fun select(){s.selected=if(chosen)selection-t.id else selection.orEmpty()+t.id}
    Row(Modifier.fillMaxWidth().heightIn(min=71.dp).background(if(chosen)c.action.copy(.09f)else Color.Transparent)) {
        val checked=chosen || done
        Box(Modifier.size(49.dp,54.dp).semantics {
            contentDescription=when {selection!=null->"Select "; done->"Reopen ";else->"Complete "}+t.title
            toggleableState=if(checked)androidx.compose.ui.state.ToggleableState.On else androidx.compose.ui.state.ToggleableState.Off
        }.clickable(role=Role.Checkbox){ if(selection!=null)select() else s.toggle(t) },Alignment.Center) {
            val shape=if(selection!=null)RoundedCornerShape(6.dp) else CircleShape
            val stroke=if(done)c.success else if(chosen)c.btn else color
            Box(Modifier.padding(start=4.dp).size(22.dp).border(1.4.dp,stroke,shape)
                .background(if(checked)stroke else c.strong.copy(.35f),shape),Alignment.Center) {
                if(checked)IconPic(I.ic_check,19,if(done)c.sheet else c.on)
            }
        }
        Column(Modifier.weight(1f).clickable { if(selection!=null)select() else s.details(t) }.padding(top=13.dp,bottom=14.dp)) {
            Txt(t.title,16,500,lh=22)
            Gap(2)
            FlowRow(horizontalArrangement=Arrangement.spacedBy(12.dp),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    if(project!=null){Dot(color);Space(6)}
                    Txt(project?.name?:"No project",13,400,c.mut,lh=20,lines=1)
                }
                val checks=remember(t.notes){t.checks()}
                if(checks.isNotEmpty()) Meta(I.ic_list_check,"${checks.count { it.groupValues[1]!=" " }}/${checks.size}")
                if(done)Meta(I.ic_clock,t.done.clock(s.zone))
                else {
                    if(t.deadline!=""){
                        val due=t.deadline.dayLabel(s.day).let { if(it=="Today")"today" else it }
                        Meta(I.ic_flag,"Due $due",if(t.deadline<=s.day.toString()||t.plan>t.deadline)c.warn else c.mut)
                    }
                    if(t.reminder>0)Meta(I.ic_bell,t.reminder.clock(s.zone))
                    if(t.repeat!="Never")Meta(I.ic_repeat,t.repeat)
                    if(t.priority>0) Meta(I.ic_flag,listOf("","Low","Medium","High")[t.priority],c.accent)
                }
            }
        }
        if(selection==null) Box(Modifier.padding(top=3.dp)){
            Hit(I.ic_dots,"Actions for "+t.title) {s.props(t,"Task actions")}
        } else Space(16)
    }
}
@Composable fun Meta(icon:Int,text:String,color:Color=c.mut) {
    Row(verticalAlignment=Alignment.CenterVertically){ IconPic(icon,16,color);Space(3);Txt(text,13,500,color,lh=20) }
}

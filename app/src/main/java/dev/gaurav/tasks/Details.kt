@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
package dev.gaurav.tasks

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

@Composable fun Details(s:Session,b:Book){
    val t=s.current
    if(t==null){ Head("Task details",s::back);return }
    if(s.page=="Earlier versions"){
        Head(s.page,s::back)
        Txt(t.title,22,600,m=Modifier.padding(6.dp)); Gap()
        val versions=b.versions.filter { it.task.id==t.id }
        Panel {
            MenuRow(t.updated.stamp(s.zone),I.ic_history,"Current version"){s.back()}
            versions.forEach { v ->
                Line(52)
                MenuRow(v.task.updated.stamp(s.zone),I.ic_note,"Before · "+v.reason.lowercase()){
                    s.version=v;s.go("Review changes")
                }
            }
        }
        if(versions.isEmpty())Hint("When you edit this task, earlier versions will appear here.")
        return
    }
    if(s.page=="Review changes"){
        val v=s.version?.task?:return
        Head("Review changes",s::back)
        Hint(v.updated.stamp(s.zone))
        Panel {
            Column(Modifier.padding(18.dp)){
                Txt(v.title,22,600);Gap(12)
                Txt(b.project(v.project)?.name?:"No project",15,500,c.mut)
                Txt("Plan · "+v.plan.dayLabel(s.day),15,500,c.mut)
                Txt("Deadline · "+v.deadline.dayLabel(s.day),15,500,c.mut)
                if(v.reminder>0)Txt("Reminder · "+v.reminder.stamp(s.zone),15,500,c.mut)
                Txt(v.labels.joinToString(" · "),14,500,c.action)
                Gap(12);Txt(v.notes.ifBlank{"No notes"},15,400)
            }
        }
        Hint("Restore these details and keep the task’s current completion status. The current version will stay in history.")
        Action("Restore this version"){
            val restored=v.copy(done=t.done,trash=t.trash)
            s.save("Earlier version restored",after={s.back();s.back();s.target=restored}){it.put(restored,"Version restored")}
        }
        return
    }
    val clipboard=LocalClipboardManager.current
    val uri=LocalUriHandler.current
    val checks=t.checks()
    val notes=checkPattern.replace(t.notes,"").trim()
    val count=b.finished.count { it.done.at(s.zone).toLocalDate()==s.day }
    if(s.pages.dropLast(1).lastOrNull()=="Today")
        DayHead(s.day,count,count+b.tasks.count { it.today(s.day) },b.prefs.reduced)
    else Gap(12)
    Panel(high=true,focus=true,r=24){
        Row(Modifier.fillMaxWidth().padding(horizontal=5.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
            Hit(I.ic_arrow_left,"Back",c.action,s::back)
            Txt("Task details",14,600,c.mut,Modifier.weight(1f))
            Hit(I.ic_copy,"Copy name"){ clipboard.setText(AnnotatedString(t.title));s.notice=Notice("Task name copied") }
            Hit(I.ic_dots,"Task actions"){s.props(t,"Task actions")}
        }
        Column(Modifier.padding(horizontal=18.dp)){
            Txt(t.title,23,600,m=Modifier.fillMaxWidth().clickable(onClickLabel="Rename task"){s.props(t,"Edit title")}
                .padding(vertical=5.dp),lh=29)
            if(b.prefs.tracker.isNotEmpty()) issuePattern.findAll(t.title).map {it.value}.distinct().forEach { id ->
                Link("Open $id ↗") { runCatching { uri.openUri(b.prefs.tracker.replace("{key}",id)) }.onFailure {s.notice=Notice("No browser available")} }
            }
            Gap(4)
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Chip(b.project(t.project)?.name?:"No project",I.ic_folder){s.props(t,"Choose project")}
                Chip(t.plan.dayLabel(s.day),I.ic_calendar_week){s.props(t,"Plan for")}
                if(t.deadline!="")Chip("Due "+t.deadline.dayLabel(s.day),I.ic_flag){s.props(t,"Deadline")}
                if(t.labels.isNotEmpty())Chip(t.labels.joinToString(", "),I.ic_tag){s.props(t,"Labels")}
                if(t.reminder>0)Chip(t.reminder.stamp(s.zone),I.ic_bell){s.props(t,"Set reminder")}
                if(t.repeat!="Never") Chip(t.repeat,I.ic_repeat){s.props(t,"Repeat")}
                if(t.priority>0) Chip(priorities[t.priority],I.ic_flag){s.props(t,"Priority")}
                Hit(I.ic_plus,"Add a property",c.action){s.props(t,"Add a property")}
            }
        }
        Gap(8);Line()
        Column(Modifier.padding(horizontal=18.dp,vertical=8.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                Txt("Notes",14,600,c.mut,Modifier.weight(1f));Hit(I.ic_pencil,"Edit notes"){s.props(t,"Edit notes")}
            }
            Box(Modifier.fillMaxWidth().clickable {s.props(t,"Edit notes")}) {
                if(t.notes.isBlank())Txt("Add notes or a checklist…",15,400,c.mut)
                else if(notes.isNotEmpty()) Markdown(notes)
            }
            if(checks.isNotEmpty()){
                Gap(20)
                Row(verticalAlignment=Alignment.CenterVertically){
                    Txt("Checklist",14,600,c.mut,Modifier.weight(1f));Txt("${checks.count{it.groupValues[1]!=" "}} of ${checks.size}",13,500,c.mut)
                }
                Gap(5)
                checks.forEachIndexed { i,item ->
                    val checked=item.groupValues[1]!=" "
                    Row(Modifier.fillMaxWidth().heightIn(min=48.dp).semantics {
                        toggleableState=if(checked)androidx.compose.ui.state.ToggleableState.On else androidx.compose.ui.state.ToggleableState.Off
                    }.clickable(role=Role.Checkbox) { s.applyField(t.check(i),"Checklist updated") },
                        verticalAlignment=Alignment.CenterVertically){
                        Checkbox(checked,null);Space(13);Txt(item.groupValues[2],15,400,if(checked)c.mut else c.ink,strike=checked)
                    }
                }
            }
        }
        Gap(8);Line()
        FlowRow(Modifier.fillMaxWidth().padding(18.dp),horizontalArrangement=Arrangement.SpaceBetween){
            Action(if(t.done==0L)"Complete" else "Reopen",Modifier.widthIn(min=153.dp),icon=I.ic_check,sun=true){s.toggle(t)}
            Row(Modifier.heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically){
                Dot(c.success,8);Space();Txt(if(s.busy)"Saving…" else "Saved",13,500,c.mut)
            }
        }
    }
}
@Composable fun Markdown(raw:String){
    val action=c.action
    val text=remember(raw,action){buildAnnotatedString {
        var cursor=0
        val formats=Regex("""\*\*(.+?)\*\*|\*([^*]+)\*|\[(.+?)\]\((https?://[^\s)]+)\)""")
        formats.findAll(raw).forEach { m ->
            append(raw.substring(cursor,m.range.first))
            when {
                m.groups[1]!=null -> withStyle(SpanStyle(fontWeight=FontWeight.Bold)){ append(m.groupValues[1]) }
                m.groups[2]!=null -> withStyle(SpanStyle(fontStyle=FontStyle.Italic)){ append(m.groupValues[2]) }
                else -> withLink(LinkAnnotation.Url(m.groupValues[4],TextLinkStyles(SpanStyle(color=action,textDecoration=TextDecoration.Underline)))){ append(m.groupValues[3]) }
            }
            cursor=m.range.last+1
        }
        append(raw.substring(cursor))
    }}
    Text(text,style=style(15,400,lh=22))
}
val priorities=listOf("None","Low","Medium","High")

@Composable fun NotesEditor(s:Session,t:Task) {
    var value by rememberSaveable(stateSaver=TextFieldValue.Saver) { mutableStateOf(TextFieldValue(t.notes,TextRange(t.notes.length))) }
    val undo=remember{ mutableStateListOf<TextFieldValue>() }
    val redo=remember{ mutableStateListOf<TextFieldValue>() }
    fun change(next:TextFieldValue){
        if(value.text!=next.text) { if(undo.size>=30)undo.removeAt(0);undo.add(value);redo.clear() }
        value=next
    }
    fun wrap(left:String,right:String){
        val start=value.selection.min
        val end=value.selection.max
        val next=value.text.substring(0,start)+left+value.text.substring(start,end)+right+value.text.substring(end)
        change(TextFieldValue(next,TextRange(start+left.length,end+left.length)))
    }
    Panel(high=true,focus=true){
        BasicTextField(value,::change,Modifier.fillMaxWidth().heightIn(min=165.dp,max=340.dp).padding(17.dp)
            .semantics {contentDescription="Notes and checklist"},textStyle=style(16,400,lh=25),cursorBrush=SolidColor(c.action),
            decorationBox={inner -> if(value.text.isEmpty())Txt("Write notes or add checklist items…",15,400,c.mut);inner()})
        Line()
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal=4.dp)){
            Hit(I.ic_list_check,"Add checklist item"){wrap(if(value.selection.min==0||value.text[value.selection.min-1]=='\n')"- [ ] " else "\n- [ ] ","")}
            Hit(I.ic_bold,"Bold"){wrap("**","**")};Hit(I.ic_italic,"Italic"){wrap("*","*")}
            Hit(I.ic_link,"Link"){wrap("[","](https://)")}
            Hit(I.ic_undo_2,"Undo typing"){if(undo.isNotEmpty()){redo.add(value);value=undo.removeAt(undo.lastIndex)}}
            Hit(I.ic_redo_2,"Redo typing"){if(redo.isNotEmpty()){undo.add(value);value=redo.removeAt(redo.lastIndex)}}
        }
    }
    Gap();Action("Save notes",enabled=value.text.length<=80000){s.applyField(t.copy(notes=value.text),"Notes edited")}
    if(value.text.length>80000) Hint("Shorten the note to 80,000 characters.")
}

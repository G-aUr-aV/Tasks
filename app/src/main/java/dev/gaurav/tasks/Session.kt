package dev.gaurav.tasks

import androidx.compose.foundation.text.input.*

import android.app.Application
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import java.time.*

data class Notice(val text:String, val action:String="Undo", val click:(()->Unit)?=null)

class Session(app:Application): AndroidViewModel(app) {
    val store=app.store
    val recovery=Recovery(this)
    override fun onCleared() { recovery.forget() }
    val book get()=requireNotNull(store.book.value)
    var failed by mutableStateOf(false)
    var busy by mutableStateOf(false)
    var notice by mutableStateOf<Notice?>(null)
    var pages by mutableStateOf(listOf("Today"))
    val page get()=pages.last()
    var sheet by mutableStateOf("")
    var selected by mutableStateOf<Set<String>?>(null)
    val search=TextFieldState()
    val query get()=search.text.toString()
    var filter by mutableStateOf("All")
    var projectId by mutableStateOf("")
    var projectDone by mutableStateOf(false)
    var projectDraft by mutableStateOf(Project())
    var target by mutableStateOf<Task?>(null)
    var version by mutableStateOf<Version?>(null)
    var drafts = mutableStateMapOf<String,Task>()
    var projectFromPicker by mutableStateOf(false)
    var draftKey by mutableStateOf("")
    var error by mutableStateOf("")
    var retry: (() -> Unit)?=null
    var focus by mutableIntStateOf(0)
    var pendingOpen by mutableStateOf("")
    var fixedTime by mutableStateOf<ZonedDateTime?>(null)
    val zone get()=book.prefs.zoneId()
    fun now() = fixedTime ?: ZonedDateTime.now(zone)
    val day get()=now().toLocalDate()
    val current get()=target?.let { book.task(it.id) } ?: target
    val editing get()=draftKey.isNotEmpty()
    val fieldTask get()=if(editing) drafts[draftKey]!! else current!!
    fun initial(key:String=page) = Task(plan=when(key){
        "Today" -> day.toString()
        "Upcoming" -> day.plusDays(1).toString()
        else -> ""
    },project=if(key.startsWith("Project:")) projectId else "")
    fun start() {
        failed=false
        viewModelScope.launch {
            try {
                val value=store.load()
                pages=listOf(value.prefs.start)
                if(pendingOpen.isNotEmpty()) book.task(pendingOpen)?.let(::details)
                rollover()
            } catch (_:Exception) { failed=true }
        }
    }
    init { start() }
    fun rollover() {
        if(store.book.value==null || busy || !book.prefs.carry) return
        val ids=book.open.filter { it.plan.isNotEmpty() && it.plan<day.toString() }.map { it.id }.toSet()
        if(ids.isNotEmpty()) save(undo=false) { it.move(ids,day.toString()) }
    }
    fun go(name:String) { recovery.error="";sheet=""; pages=pages+name }
    fun home(name:String="Today") { sheet=""; selected=null; pages=listOf(name); draftKey=""; target=null }
    fun back() {
        recovery.error=""
        if(page=="Backup options"||page=="Unlock backup"||page=="Local backups") recovery.forget()
        when {
            sheet.isNotEmpty() -> sheet=""
            selected!=null -> selected=null
            pages.size>1 -> pages=pages.dropLast(1)
            else -> home()
        }
    }
    fun details(t:Task) { target=t; draftKey=""; go("Task details") }
    fun props(t:Task,name:String){target=t;draftKey="";sheet=name}
    fun draft(key:String,t:Task,name:String) { draftKey=key; drafts[key]=t; sheet=name }
    fun applyField(t:Task,reason:String,then:()->Unit={}) {
        if(editing) { drafts[draftKey]=t;sheet="";then() }
        else {
            val prior=current
            save(after={ target=t;sheet="";then() }) {
                if(it.task(t.id)!=prior) throw StaleData()
                it.put(t,reason)
            }
        }
    }
    fun openProject(p:Project) { projectDone=false; projectId=p.id;go("Project") }
    fun save(message:String="",undo:Boolean=message.isNotBlank(),safety:Boolean=false,
             after:()->Unit={}, edit:(Book)->Book) {
        if (busy) return
        busy=true
        notice=null
        val before=book
        viewModelScope.launch {
            try {
                val saved=store.change(before,safety,edit)
                busy=false
                if(message.isNotBlank()) notice=if(undo) Notice(message,if(safety)"Undo restore" else "Undo"){
                    if(book!=saved) notice=Notice("The list has changed. Review it before undoing.")
                    else save(if(safety)"Previous list restored" else "Undone",false,after={ if(safety)home() }) { before }
                } else Notice(message)
                after()
            } catch (_:StaleData) {
                busy=false; error="Your list changed. Reopen the task to see its latest version."
            } catch (_:Exception) {
                busy=false
                error="Your draft is still here. Check free space on this phone and try again."
                retry={ if(book==before) save(message,undo,safety,after,edit) else notice=Notice("Your list changed. Reopen the task.") }
            }
        }
    }
    fun add(key:String,t:Task,then:()->Unit) {
        if(t.title.isBlank()) return
        val item=t.copy(id=uid(),title=t.title.trim(),created=System.currentTimeMillis())
        save("Task added",false,after={drafts.remove(key);sheet="";then()}) { it.put(item) }
    }
    fun toggle(t:Task) {
        val timestamp = now().toInstant().toEpochMilli()
        save(if(t.done==0L)"Task completed" else "Task reopened",after={sheet="";if(page=="Task details")back()}) {
            if(it.task(t.id)!=t) throw StaleData()
            it.toggle(t, timestamp)
        }
    }
    fun trash(t:Task) {
        save(if(t.trash==0L)"Moved to Trash" else "Task restored",after={sheet="";if(page=="Task details")back()}) {
            it.put(t.copy(trash=if(t.trash==0L)System.currentTimeMillis() else 0),"Trash changed")
        }
    }
}

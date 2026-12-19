package dev.gaurav.tasks

import androidx.compose.foundation.text.input.*

import android.app.Application
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.*

data class Notice(val text:String, val action:String="Undo", val click:(()->Unit)?=null)

class Session(app:Application): AndroidViewModel(app) {
    val store=app.store
    val recovery=Recovery(this)
    override fun onCleared() { recovery.forget() }
    val book get()=requireNotNull(store.book.value)
    var failed by mutableStateOf(false)
    private val writes = Mutex()
    private var pendingWrites by mutableIntStateOf(0)
    val busy get() = pendingWrites > 0
    var notice by mutableStateOf<Notice?>(null)
    var pages by mutableStateOf(listOf("Today"))
    val page get()=pages.last()
    var sheet by mutableStateOf("")
    var selected by mutableStateOf<Set<String>?>(null)
    val search=TextFieldState()
    val query get()=search.text.toString()
    var filter by mutableStateOf(TaskFilter.ALL)
    var searchScope by mutableStateOf(SearchScope.ALL)
    var projectId by mutableStateOf("")
    var projectDone by mutableStateOf(false)
    var weekDay by mutableStateOf<LocalDate?>(null)
    var focusQueue by mutableStateOf<List<String>>(emptyList())
        private set
    var focusDay by mutableStateOf<LocalDate?>(null)
        private set
    fun skip(id: String) {
        focusQueue = (focusQueue - id) + id
    }
    private val projectKey get() = "Project:$projectId"
    val contentKey get() = when (page) {
        "Project" -> projectKey
        "Task details" -> "Task:${target?.id}"
        else -> page
    }
    val captureKey get() = when {
        selected != null -> null
        page == "Project" && !projectDone -> projectKey
        page == "Planner" -> "Plan:${weekDay ?: day}"
        page == "Today" || page == "Upcoming" || page == "All tasks" -> page
        else -> null
    }
    fun openWeek(date: LocalDate) {
        weekDay = date
        go("Planner")
    }
    fun startFocus(tasks: List<Task>) {
        focusDay = if(page=="Planner") weekDay else day
        focusQueue = tasks.map { it.id }
        go("Focus")
    }
    fun focusDraft(key: String) {
        draftKey = key
        focus++
    }
    var projectDraft by mutableStateOf(Project())
    var target by mutableStateOf<Task?>(null)
    var version by mutableStateOf<Version?>(null)
    private val drafts = mutableStateMapOf<String, CaptureDraft>()
    fun newDraft(key: String): CaptureDraft = CaptureDraft(initial(key))
    fun draftFor(key: String) = drafts[key]
    fun keepDraft(key: String, draft: CaptureDraft) {
        drafts[key] = draft
    }
    fun dropEmptyDraft(key: String, draft: CaptureDraft) {
        if (!(editing && draftKey == key && page == "New project") && !draft.changed && drafts[key] === draft) drafts.remove(key)
    }
    fun resetDrafts() {
        drafts.clear()
        draftKey = ""
    }
    var projectFromPicker by mutableStateOf(false)
    var checklistIndex = -1
    fun discardDraft() {
        drafts.remove(draftKey)
        draftKey = ""
        sheet = ""
    }
    var draftKey by mutableStateOf("")
    var error by mutableStateOf("")
    var retry: (() -> Unit)?=null
    var focus by mutableIntStateOf(0)
    private var started = false
    private var pendingOpen: (() -> Unit)? = null
    fun open(action: String?, id: String?) {
        val route: () -> Unit = {
            when {
                action == "dev.gaurav.tasks.CAPTURE" -> { home(); focusDraft("Today") }
                action == "dev.gaurav.tasks.PLAN" -> { home(); openWeek(day) }
                id != null -> book.task(id)?.takeIf { it.trash == 0L }?.let { home(); details(it) }
            }
        }
        if (started) route() else pendingOpen = route
    }
    var fixedTime by mutableStateOf<ZonedDateTime?>(null)
    val zone get()=book.prefs.zoneId()
    fun now() = fixedTime ?: ZonedDateTime.now(zone)
    val day get()=now().toLocalDate()
    val current get()=target?.let { book.task(it.id) }
    val editing get()=draftKey.isNotEmpty()
    val fieldTask get()=if(editing) drafts.getValue(draftKey).task() else current!!
    fun initial(key:String=page) = Task(plan=when(key){
        "Today" -> day.toString()
        "Upcoming" -> day.plusDays(1).toString()
        else -> if (key.startsWith("Plan:")) key.removePrefix("Plan:") else ""
    }, project=if(key.startsWith("Project:")) key.removePrefix("Project:") else "")
    fun start() {
        failed=false
        viewModelScope.launch {
            try {
                val value=store.load()
                pages=listOf(value.prefs.start)
                started = true
                pendingOpen?.invoke()
                pendingOpen = null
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
    fun go(name:String) { recovery.error="";notice=null;sheet=""; pages=pages+name }
    fun home(name:String="Today") { notice=null;sheet=""; selected=null; pages=listOf(name); draftKey=""; target=null }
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
    fun draft(key: String, draft: CaptureDraft, name: String) {
        draftKey = key
        keepDraft(key, draft)
        sheet = name
    }
    fun planDraft(date: String) {
        val draft = drafts.getOrPut(page) { newDraft(page) }
        draft.update(draft.fields.copy(plan = date))
        focusDraft(page)
    }
    fun applyField(t:Task,reason:String,then:()->Unit={}) {
        if(editing) { drafts.getValue(draftKey).update(t);sheet="";then() }
        else {
            val prior=current
            save(after={ target=t;sheet="";then() }) {
                if(it.task(t.id)!=prior) throw StaleData()
                it.put(t,reason)
            }
        }
    }
    fun openProject(p:Project) { projectDone=false; projectId=p.id;go("Project") }
    /** Queue field-level changes so a second tap never overwrites the previous setting. */
    fun preferences(then: () -> Unit = {}, update: Preferences.() -> Preferences) {
        val openSheet = sheet
        save(rebase = true, after = {
            if (openSheet.isNotEmpty() && sheet == openSheet) sheet = ""
            then()
        }) { it.copy(prefs = it.prefs.update()) }
    }

    // Whole-list actions compare against the exact list the user approved. Only edits
    // that check their own target or transform the latest value opt in to rebasing.
    fun save(message: String = "", undo: Boolean = message.isNotBlank(), safety: Boolean = false,
             after: () -> Unit = {}, rebase: Boolean = false, edit: (Book) -> Book) {
        val expected = if (rebase) null else book
        val destination = contentKey
        pendingWrites++
        notice = null
        viewModelScope.launch {
            writes.withLock {
                var before = book
                val saved = try {
                    store.change(expected, safety) { current ->
                        before = current
                        edit(current)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: StaleData) {
                    retry = null
                    error = "Your list changed. Reopen the task to see its latest version."
                    return@withLock
                } catch (_: Exception) {
                    error = "Your draft is still here. Check free space on this phone and try again."
                    retry = {
                        if (book == before && destination == contentKey) save(message, undo, safety, after, rebase, edit)
                        else notice = Notice("Your list changed. Reopen the task.")
                    }
                    return@withLock
                } finally {
                    pendingWrites--
                }
                after()
                if (message.isNotBlank()) {
                    notice = if (undo && before != saved) undoNotice(message, before, saved, safety)
                        else Notice(message)
                }
            }
        }
    }

    private fun undoNotice(message: String, before: Book, saved: Book, restore: Boolean) =
        Notice(message, if (restore) "Undo restore" else "Undo") {
            if (book != saved) notice = Notice("The list has changed. Review it before undoing.")
            else save(if (restore) "Previous list restored" else "Undone", undo = false, after = {
                if (restore) home()
                else if (page == "Task details" && target?.let { before.task(it.id) } == null) back()
            }) { before }
        }
    fun add(key:String,t:Task,then:()->Unit) {
        if(t.title.isBlank() || busy) return
        val item=t.copy(id=uid(),title=t.title.trim(),created=System.currentTimeMillis())
        save("Task added", rebase=true, after={
            drafts.remove(key)
            if (key == captureKey) {
                draftKey=""
                sheet=""
                then()
            }
        }) { it.put(item) }
    }
    fun toggleStep(task: Task, index: Int) {
        save(rebase=true) { book ->
            val latest=book.task(task.id) ?: throw StaleData()
            // Allow rapid taps on different steps, refuse a concurrent rewrite of the note.
            if (latest.checks().map { it.groupValues[2] } != task.checks().map { it.groupValues[2] }) throw StaleData()
            book.put(latest.check(index),"Checklist updated")
        }
    }
    fun toggle(t:Task) {
        val timestamp = now().toInstant().toEpochMilli()
        save(rebase=true, message=if(t.done==0L)"Task completed" else "Task reopened",after={sheet="";if(page=="Task details" && target?.id==t.id)back()}) {
            if(it.task(t.id)!=t) throw StaleData()
            it.toggle(t, timestamp)
        }
    }
    fun trash(t:Task) {
        save(rebase=true, message=if(t.trash==0L)"Moved to Trash" else "Task restored",after={sheet="";if(page=="Task details" && target?.id==t.id)back()}) {
            if (it.task(t.id) != t) throw StaleData()
            it.put(t.copy(trash=if(t.trash==0L)System.currentTimeMillis() else 0),"Trash changed")
        }
    }
}

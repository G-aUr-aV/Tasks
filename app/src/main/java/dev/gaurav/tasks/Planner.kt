package dev.gaurav.tasks

import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val codec = Json { encodeDefaults = true }
fun uid() = UUID.randomUUID().toString()
fun LocalDate.label(pattern: String = "d MMM") = format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))
fun String.date(): LocalDate = LocalDate.parse(this)
fun String.dayLabel(day: LocalDate): String = when (this) {
    "" -> "No date"
    day.toString() -> "Today"
    day.plusDays(1).toString() -> "Tomorrow"
    else -> date().label(if (day.year == date().year) "d MMM" else "d MMM yyyy")
}
fun Long.at(zone: ZoneId) = Instant.ofEpochMilli(this).atZone(zone)
fun Long.stamp(zone: ZoneId) = at(zone).format(DateTimeFormatter.ofPattern("d MMM yyyy  ·  HH:mm",Locale.ENGLISH))
fun Long.clock(zone: ZoneId) = at(zone).format(DateTimeFormatter.ofPattern("HH:mm"))
val checkPattern = Regex("""(?m)^[ \t]*[-*] \[([xX ])] (.+)$""")
val issuePattern = Regex("""\b[A-Z][A-Z0-9]+-\d+\b""")
val intervals = listOf("Never", "Daily", "Weekly", "Monthly", "Yearly")

@Serializable
data class Preferences(
    val theme: String = "System", val scale: Float = 1f, val reduced: Boolean = false,
    val zone: String = "", val sunday: Boolean = false, val carry: Boolean = true,
    val start: String = "Today", val snooze: Int = 10, val tracker: String = "",
    val notifications: Boolean = true,
    val world: String = "skyway", val scenery: Boolean = true
) {
    fun zoneId(): ZoneId = if (zone.isEmpty()) ZoneId.systemDefault() else ZoneId.of(zone)
}

@Serializable
data class Project(
    val id: String = uid(), val name: String = "", val description: String = "",
    val color: Int = 0, val archived: Boolean = false, val symbol: String = ""
)

@Serializable
data class Task(
    val id: String = uid(), val title: String = "", val project: String = "",
    val plan: String = "", val deadline: String = "", val notes: String = "",
    val labels: List<String> = emptyList(), val priority: Int = 0,
    val reminder: Long = 0, val repeat: String = "Never", val every: Int = 1,
    val done: Long = 0, val trash: Long = 0,
    val updated: Long = System.currentTimeMillis(), val created: Long = updated,
    val follows: String = ""
) {
    val open get() = trash == 0L && done == 0L
    fun today(day: LocalDate) = open && (plan.isNotEmpty() && plan <= day.toString() ||
        deadline.isNotEmpty() && deadline <= day.toString())
    fun checks() = checkPattern.findAll(notes).toList()
    fun check(index: Int): Task {
        val match = checks()[index].groups[1]!!
        return copy(notes=notes.replaceRange(match.range, if (match.value==" ") "x" else " "))
    }
    fun advance(date: LocalDate): LocalDate = when (repeat) {
        "Daily" -> date.plusDays(every.toLong())
        "Weekly" -> date.plusWeeks(every.toLong())
        "Monthly" -> date.plusMonths(every.toLong())
        "Yearly" -> date.plusYears(every.toLong())
        else -> date
    }
    fun next(now: Long, zone: ZoneId): Task {
        val day = now.at(zone).toLocalDate()
        val origin = plan.ifEmpty { day.toString() }.date()
        var next = advance(origin)
        while (next <= day) next = advance(next)
        val shift = next.toEpochDay() - origin.toEpochDay()
        return copy(id=uid(), follows=id, plan=next.toString(), created=now, updated=now, done=0,
            deadline=if (deadline.isEmpty()) "" else deadline.date().plusDays(shift).toString(),
            reminder=if (reminder==0L) 0 else reminder.at(zone).plusDays(shift).toInstant().toEpochMilli(),
            notes=checkPattern.replace(notes) { "- [ ] " + it.groupValues[2] })
    }
}
@Serializable data class Version(val task: Task, val reason: String)

@Serializable
data class Book(
    val format: Int = 1, val tasks: List<Task> = emptyList(), val projects: List<Project> = emptyList(),
    val versions: List<Version> = emptyList(), val prefs: Preferences = Preferences()
) {
    val open get() = tasks.filter { it.open }
    val finished get() = tasks.filter { it.done != 0L && it.trash == 0L }.sortedByDescending { it.done }
    val removed get() = tasks.filter { it.trash != 0L }.sortedByDescending { it.trash }
    fun task(id: String) = tasks.find { it.id == id }
    fun project(id: String) = projects.find { it.id == id }
    fun put(p: Project) = copy(projects=projects.filterNot { it.id==p.id } + p)
    fun put(t: Task, reason: String = "Task edited", now: Long = System.currentTimeMillis()): Book {
        val old = task(t.id)
        if (old == t) return this
        val v = if (old == null) versions else
            listOf(Version(old,reason)) + versions.filter { it.task.id==t.id }.take(29) +
                versions.filterNot { it.task.id==t.id }
        return copy(tasks=listOf(t.copy(updated=now)) + tasks.filterNot { it.id == t.id }, versions=v)
    }
    fun toggle(t: Task, now: Long = System.currentTimeMillis()): Book {
        if (t.done != 0L) return put(t.copy(done=0), "Reopened", now)
        val completed = put(t.copy(done=now), "Completed", now)
        if (t.repeat=="Never" || tasks.any { it.follows==t.id && it.trash==0L }) return completed
        return completed.put(t.next(now,prefs.zoneId()), now=now)
    }
    fun move(ids: Set<String>, date: String): Book {
        val moved = tasks.filter { it.id in ids && it.open && it.plan != date }
        if (moved.isEmpty()) return this
        val now = System.currentTimeMillis()
        val history = (moved.map { Version(it,"Plan changed") } + versions)
            .groupBy { it.task.id }.values.flatMap { it.take(30) }
        return copy(tasks=tasks.map { if (it.id in ids && it.open) it.copy(plan=date,updated=now) else it },
            versions=history)
    }
    fun validate(): Book {
        require(format == 1 && prefs.theme in displayModes)
        require(prefs.scale in 0.8f..1.6f && prefs.snooze in 1..1440)
        require(prefs.start in listOf("Today","Upcoming","All tasks","Search","More"))
        require(prefs.tracker.isEmpty() || validTracker(prefs.tracker))
        prefs.zoneId()
        val folderIds = projects.map { it.id }.toSet()
        val taskIds = tasks.map { it.id }.toSet()
        require(projects.size==folderIds.size && tasks.size==taskIds.size)
        projects.forEach { require(it.id.isNotBlank() && it.name.isNotBlank() && it.color in 0..5) }
        fun validateTask(t: Task) {
            require(t.title.isNotBlank() && t.id.isNotBlank() && t.repeat in intervals && t.every in 1..999)
            require(t.project.isEmpty() || t.project in folderIds)
            require(t.priority in 0..3 && t.reminder >= 0 && t.done >= 0 && t.trash >= 0)
            listOf(t.plan,t.deadline).filter { it.isNotEmpty() }.forEach { require(it.date().year in 1..9999) }
        }
        tasks.forEach(::validateTask)
        versions.forEach { require(it.task.id in taskIds); validateTask(it.task) }
        return this
    }
}
fun validTracker(template: String) = runCatching {
    val uri = java.net.URI(template.replace("{key}", "APP-1234"))
    "{key}" in template && uri.scheme=="https" && !uri.host.isNullOrEmpty() && uri.userInfo==null
}.getOrDefault(false)


/** The daily list and drill-down use identical inclusion and ordering rules. */
data class Agenda(val open: List<Task>, val done: List<Task>) {
    val total get() = open.size + done.size
}

fun Book.agenda(date: LocalDate, today: LocalDate): Agenda {
    val iso = date.toString()
    val zone = prefs.zoneId()
    val pending = tasks.filter { t ->
        if (date == today) t.today(today) else t.open && (t.plan == iso || t.deadline == iso)
    }.sortedWith(compareByDescending<Task> { it.priority }.thenByDescending { it.created })
    return Agenda(pending, finished.filter { it.done.at(zone).toLocalDate() == date })
}

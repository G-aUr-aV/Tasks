package dev.gaurav.tasks

enum class SearchScope(val label: String) {
    ALL("All"), OPEN("Open"), DONE("Done"), NOTES("Notes")
}

data class SearchResults(val titles: List<Task>, val notes: List<Task>, val projects: List<Project>) {
    val empty get() = titles.isEmpty() && notes.isEmpty() && projects.isEmpty()
}

/** Each task is returned once, with title, project and label matches first. */
fun Book.search(query: String, scope: SearchScope): SearchResults {
    val term = query.trim()
    val recent = term.isEmpty() && scope == SearchScope.ALL
    val byId = projects.associateBy { it.id }
    val titles = mutableListOf<Task>()
    val notes = mutableListOf<Task>()
    for (task in tasks) {
        if (task.trash != 0L) continue
        if ((recent || scope==SearchScope.OPEN) && !task.open || scope==SearchScope.DONE && task.open) continue
        if (scope != SearchScope.NOTES && (
            term.isEmpty() || task.title.contains(term,true) || byId[task.project]?.name?.contains(term,true)==true ||
                task.labels.any { it.contains(term,true) }
        )) titles.add(task)
        else if (task.notes.isNotBlank() && task.notes.contains(term,true)) notes.add(task)
    }
    val matches = if (scope == SearchScope.ALL) projects.filter { !it.archived && it.name.contains(term,true) } else emptyList()
    titles.sortByDescending { it.updated }
    notes.sortByDescending { it.updated }
    return if (recent) SearchResults(titles.take(4), notes, matches.takeLast(3).reversed())
    else SearchResults(titles,notes,matches)
}

fun Task.excerpt(query: String, length: Int = 134): String {
    val start = (notes.indexOf(query.trim(),ignoreCase=true) - 26).coerceAtLeast(0)
    val end = minOf(notes.length, start + length)
    return (if (start>0) "…" else "") + checkPattern.replace(notes.substring(start,end)) { m ->
        (if (m.groupValues[1]==" ") "○ " else "✓ ") + m.groupValues[2]
    }.replace(Regex("""\s+"""), " ").trim() + (if (end<notes.length) "…" else "")
}

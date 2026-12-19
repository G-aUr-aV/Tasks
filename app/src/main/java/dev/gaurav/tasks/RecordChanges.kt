package dev.gaurav.tasks

import kotlinx.serialization.encodeToString

/**
 * Keep the v1 record keys. Compare immutable values before doing any serialization. A task edit
 * touches that task and its bounded history even when other notes are long.
 */
internal class RecordChanges(before: Book, after: Book) {
    val writes = mutableListOf<Record>()
    val removals = mutableListOf<String>()

    init {
        if (before.prefs != after.prefs)
            writes += Record("prefs", codec.encodeToString(after.prefs))
        diff(before.tasks, after.tasks, "t:", Task::id)
        diff(before.projects, after.projects, "p:", Project::id)
        if (before.versions !== after.versions) history(before.versions, after.versions)
    }

    private inline fun <reified T> diff(
        old: List<T>,
        new: List<T>,
        prefix: String,
        id: (T) -> String,
    ) {
        if (old === new) return
        val index = old.associateByTo(HashMap(), id)
        for (item in new) {
            val key = id(item)
            if (index.remove(key) != item) {
                writes += Record(prefix + key, codec.encodeToString(item))
            }
        }
        index.keys.forEach { removals += prefix + it }
    }

    // Version indices are per task. A restore can both shorten and remove histories.
    private fun history(old: List<Version>, new: List<Version>) {
        val prior = old.groupByTo(HashMap()) { it.task.id }
        for ((id, edits) in new.groupBy { it.task.id }) {
            val previous = prior.remove(id).orEmpty()
            edits.forEachIndexed { i, version ->
                if (previous.getOrNull(i) != version) {
                    writes += Record("v:$id:$i", codec.encodeToString(version))
                }
            }
            for (i in edits.size until previous.size) removals += "v:$id:$i"
        }
        for ((id, edits) in prior) {
            for (i in edits.indices) removals += "v:$id:$i"
        }
    }
}

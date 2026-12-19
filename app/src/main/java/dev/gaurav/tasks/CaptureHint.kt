package dev.gaurav.tasks

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** An offer, never an automatic rewrite. Add always uses the title visible in the editor. */
data class CaptureHint(val label: String, val before: Task, val after: Task, val field: Field) {
    enum class Field {
        PLAN,
        PROJECT,
    }
}

private val daySuffix =
    Regex(
        """(?i)\s+(today|tomorrow|(?:on )?(?:next )?(?:monday|tuesday|wednesday|thursday|friday|saturday|sunday)|in [1-9][0-9]? days?)$"""
    )

fun captureHint(task: Task, projects: List<Project>, today: LocalDate): CaptureHint? {
    val text = task.title.trimEnd()
    val hashtag = text.lastIndexOf('#')
    if (hashtag > 0 && text[hashtag - 1].isWhitespace()) {
        val name = text.substring(hashtag + 1)
        val project = projects.singleOrNull { !it.archived && it.name.equals(name, true) }
        val title = text.take(hashtag).trimEnd()
        if (project != null && title.isNotBlank()) {
            return CaptureHint(
                "Use #" + project.name,
                task,
                task.copy(title = title, project = project.id),
                CaptureHint.Field.PROJECT,
            )
        }
    }
    val match = daySuffix.find(text) ?: return null
    val title = text.take(match.range.first)
    if (title.isBlank()) return null
    val phrase = match.groupValues[1].lowercase().removePrefix("on ")
    val date =
        when {
            phrase == "today" -> today
            phrase == "tomorrow" -> today.plusDays(1)
            phrase.startsWith("in ") ->
                today.plusDays(phrase.substringAfter(' ').substringBefore(' ').toLong())
            else ->
                today.with(
                    TemporalAdjusters.next(
                        DayOfWeek.valueOf(phrase.substringAfter(' ').uppercase())
                    )
                )
        }
    if (date.year !in 1..9999) return null
    return CaptureHint(
        "Use " + date.label("EEE d MMM"),
        task,
        task.copy(title = title, plan = date.toString()),
        CaptureHint.Field.PLAN,
    )
}

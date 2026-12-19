package dev.gaurav.tasks

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import dev.gaurav.tasks.R.drawable as I
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

@Composable
fun Search(s: Session, b: Book) {
    val query = s.query.trim()
    val scope = s.searchScope
    val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    if (!typing) Head("Search") else Gap(6)
    Panel {
        Row(
            Modifier.heightIn(min = 56.dp).padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconPic(I.ic_search, 22, c.action)
            Space(10)
            BasicTextField(
                s.search,
                Modifier.weight(1f).heightIn(min = 48.dp).semantics {
                    contentDescription = "Search tasks"
                },
                textStyle = style(16, 500),
                lineLimits = TextFieldLineLimits.SingleLine,
                inputTransformation = InputTransformation.maxLengthTrim(2000),
                cursorBrush = SolidColor(c.action),
                decorator = { inner ->
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                        if (s.query.isEmpty())
                            Txt("Tasks, notes, projects…", 16, 400, c.muted, lines = 1)
                        inner()
                    }
                },
            )
            if (s.query.isNotEmpty()) Hit(I.ic_x, "Clear search") { s.search.clearText() }
        }
    }
    Gap(8)
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (option in SearchScope.entries) {
            val selected = scope == option
            Box(
                Modifier.heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .semantics { this.selected = selected }
                    .clickable(role = Role.Tab) { s.searchScope = option },
                Alignment.Center,
            ) {
                Box(
                    Modifier.background(if (selected) c.primary else c.panel, CircleShape)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Txt(option.label, 14, 600, if (selected) c.onPrimary else c.muted)
                }
            }
        }
    }
    key(query, scope) {
        // Keep a stable list position when returning from an item. A new query gets
        // a different producer, so an older scan cannot replace the latest results.
        val state = rememberLazyListState()
        val found by
            produceState<SearchResults?>(null, b.tasks, b.projects) {
                value =
                    withContext(Dispatchers.Default) {
                        val work = currentCoroutineContext()
                        b.search(query, scope, work::ensureActive)
                    }
            }
        val results = found
        if (results == null) {
            Box(Modifier.fillMaxWidth().testTag("searching")) {
                androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        } else
            Feed(state = state) {
                if (results.titles.isNotEmpty()) {
                    item("titles") {
                        Section(
                            if (query.isEmpty() && scope == SearchScope.ALL) "Recently updated"
                            else quantity(results.titles.size)
                        )
                    }
                    taskItems(s, results.titles)
                }
                if (results.notes.isNotEmpty()) {
                    item("notes") {
                        Section(
                            if (results.notes.size == 1) "1 matching note"
                            else "${results.notes.size} matching notes"
                        )
                    }
                    items(results.notes, key = { "note:" + it.id }) { task ->
                        Panel(Modifier.padding(bottom = 8.dp)) {
                            MenuRow(task.title, I.ic_note, sub = task.excerpt(query)) {
                                s.details(task)
                            }
                        }
                    }
                }
                if (results.projects.isNotEmpty()) {
                    item("projects") {
                        Section(if (query.isEmpty()) "Recent projects" else "Projects")
                    }
                    items(results.projects, key = { "project:" + it.id }) { p ->
                        ProjectRow(s, p, results.projectCounts[p.id] ?: 0)
                    }
                }
                if (results.empty)
                    item {
                        if (query.isEmpty() && scope == SearchScope.ALL) {
                            Empty(
                                "Search your list",
                                "Find tasks by title, project, label or a line from your notes.",
                                I.ic_search,
                            )
                        } else
                            Empty(
                                "No matches",
                                "Try a different word or include all tasks.",
                                I.ic_search,
                                "Reset search",
                            ) {
                                s.search.clearText()
                                s.searchScope = SearchScope.ALL
                            }
                    }
            }
    }
}

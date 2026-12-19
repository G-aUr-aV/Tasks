package dev.gaurav.tasks

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
fun PageContent(s: Session,b: Book,today: LocalDate) {
    val padding = if (compact) 12.dp else 16.dp
    Column(Modifier.fillMaxSize().padding(horizontal=padding)) {
        when (s.page) {
            "Task details" -> Details(s,b)
            "Focus" -> Focus(s,b)
            "Planner" -> WeekPlanner(s,b,today)
            "All tasks" -> AllTasks(s,b,today)
            "Upcoming" -> Upcoming(s,b,today)
            "Search" -> Search(s,b)
            "Done" -> Done(s,b,today)
            "Trash" -> Trash(s,b)
            "Project" -> ProjectPage(s,b)
            "Projects", "Archived projects" -> ProjectDirectory(s,b,s.page == "Archived projects")
            else -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(bottom=if(s.notice!=null)86.dp else 32.dp)) {
                when (s.page) {
                    "More" -> More(s,b)
                    "New project","Edit project" -> ProjectEditor(s,b)
                    "Earlier versions","Review changes" -> TaskHistory(s,b)
                    else -> Settings(s,b)
                }
            }
        }
    }
}

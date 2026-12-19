package dev.gaurav.tasks

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import dev.gaurav.tasks.R.drawable as I

data class Checklist(val name: String, val icon: Int, val items: List<String>) {
    fun appendTo(notes: String) =
        listOf(notes, items.joinToString("\n") { "- [ ] $it" })
            .filter(String::isNotBlank)
            .joinToString("\n\n")
}

val starters =
    listOf(
        Checklist(
            "Morning reset",
            I.ic_sun,
            listOf(
                "Drink a glass of water",
                "Stretch for five minutes",
                "Pick one priority for the day",
            ),
        ),
        Checklist(
            "Weekly review",
            I.ic_calendar_week,
            listOf(
                "Review what I finished",
                "Find tasks without a date",
                "Check upcoming deadlines",
                "Plan Monday morning",
            ),
        ),
        Checklist(
            "Pack for a trip",
            I.ic_train_front,
            listOf(
                "ID and tickets",
                "Wallet and keys",
                "Clothes and toiletries",
                "Medicines",
                "Phone and charger",
                "Check the windows and lights",
            ),
        ),
    )

fun Book.recentChecklists() =
    tasks
        .asSequence()
        .filter { it.trash == 0L && it.notes.isNotEmpty() }
        .sortedByDescending { it.updated }
        .map { t -> Checklist(t.title, I.ic_list_check, t.checks().map { it.groupValues[2] }) }
        .filter { it.items.isNotEmpty() && it !in starters }
        .distinct()
        .take(5)
        .toList()

@Composable
fun Welcome(s: Session) {
    val day = s.day
    Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
        Txt("Your day is open", 27, 700, modifier = Modifier.semantics { heading() })
        Gap(6)
        Txt("Add your first task below, or start with a checklist you can edit.", 16, 400, c.muted)
        Gap(20)
        Panel {
            starters.forEachIndexed { index, item ->
                if (index > 0) Line(52)
                MenuRow(
                    item.name,
                    item.icon,
                    value = "${item.items.size} steps",
                    iconColor = c.projects[index],
                ) {
                    s.checklistIndex = index
                    val draft = s.draftFor("Today") ?: s.newDraft("Today")
                    s.draft("Today", draft, Sheet.CHECKLISTS)
                }
            }
        }
        Gap(12)
        Section("Pick a scene", "Customize") { s.go(Page.APPEARANCE) }
        SceneStrip { choice -> s.preferences { chooseWorld(choice, day) } }
        Gap(12)
        Box(Modifier.fillMaxWidth(), Alignment.Center) {
            Link("Restore from a backup") { s.go(Page.DATA_AND_RECOVERY) }
        }
    }
}

@Composable
fun ChecklistPicker(s: Session, b: Book) {
    val draft = s.draftFor(s.draftKey) ?: return
    val recent = remember(b.tasks) { b.recentChecklists() }
    var index by rememberSaveable { mutableIntStateOf(s.checklistIndex) }
    val choices = starters + recent
    val item = choices.getOrNull(index)
    if (item == null) {
        fun select(i: Int) {
            index = i
        }
        @Composable
        fun Items(list: List<Checklist>, start: Int) {
            Panel {
                list.forEachIndexed { i, entry ->
                    if (i > 0) Line(52)
                    MenuRow(entry.name, entry.icon, value = "${entry.items.size} steps") {
                        select(start + i)
                    }
                }
            }
        }
        Section("Starters")
        Items(starters, 0)
        if (recent.isNotEmpty()) {
            Gap(12)
            Section("Reuse your steps")
            Items(recent, starters.size)
        }
    } else {
        Txt(item.name, 22, 700)
        Gap()
        Panel {
            item.items.forEach { step ->
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(18.dp).border(1.5.dp, c.action, RoundedCornerShape(5.dp)))
                    Space(12)
                    Txt(step, 16, 500)
                }
            }
        }
        val notes = item.appendTo(draft.fields.notes)
        Hint(
            if (notes.length > 80000) "There are too many steps for this note."
            else if (draft.fields.notes.isNotBlank())
                "These steps will go below your existing notes."
            else "You can edit the steps before adding this task."
        )
        Action("Use checklist", enabled = notes.length <= 80000) {
            if (draft.input.text.isBlank())
                draft.input.edit { replace(0, length, item.name.take(2000)) }
            draft.update(draft.fields.copy(notes = notes))
            s.sheet = Sheet.NONE
        }
        Box(Modifier.fillMaxWidth(), Alignment.Center) { Link("Other checklists") { index = -1 } }
    }
}

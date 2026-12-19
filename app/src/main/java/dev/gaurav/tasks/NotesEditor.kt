package dev.gaurav.tasks

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.*
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import dev.gaurav.tasks.R.drawable as I

@Composable
fun Markdown(raw: String) {
    val action = c.action
    val text =
        remember(raw, action) {
            buildAnnotatedString {
                var cursor = 0
                val formats = Regex("""\*\*(.+?)\*\*|\*([^*]+)\*|\[(.+?)\]\((https?://[^\s)]+)\)""")
                formats.findAll(raw).forEach { m ->
                    append(raw.substring(cursor, m.range.first))
                    when {
                        m.groups[1] != null ->
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                append(m.groupValues[1])
                            }
                        m.groups[2] != null ->
                            withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                                append(m.groupValues[2])
                            }
                        else ->
                            withLink(
                                LinkAnnotation.Url(
                                    m.groupValues[4],
                                    TextLinkStyles(
                                        SpanStyle(
                                            color = action,
                                            textDecoration = TextDecoration.Underline,
                                        )
                                    ),
                                )
                            ) {
                                append(m.groupValues[3])
                            }
                    }
                    cursor = m.range.last + 1
                }
                append(raw.substring(cursor))
            }
        }
    Text(text, style = style(15, 400, lh = 22))
}

@Composable
fun NotesEditor(s: Session, t: Task) {
    val value = rememberTextFieldState(t.notes)
    fun wrap(left: String, right: String) {
        value.edit {
            val start = selection.min
            val end = selection.max
            insert(end, right)
            insert(start, left)
            selection = TextRange(start + left.length, end + left.length)
        }
    }
    Panel(focus = true) {
        BasicTextField(
            value,
            Modifier.fillMaxWidth().heightIn(min = 165.dp, max = 340.dp).padding(17.dp).semantics {
                contentDescription = "Notes and checklist"
            },
            textStyle = style(16, 400, lh = 25),
            cursorBrush = SolidColor(c.action),
            decorator = { inner ->
                if (value.text.isEmpty())
                    Txt("Write notes or add checklist items…", 15, 400, c.muted)
                inner()
            },
        )
        Line()
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp)) {
            Hit(I.ic_list_check, "Add checklist item") {
                wrap(
                    if (value.selection.min == 0 || value.text[value.selection.min - 1] == '\n')
                        "- [ ] "
                    else "\n- [ ] ",
                    "",
                )
            }
            Hit(I.ic_bold, "Bold") { wrap("**", "**") }
            Hit(I.ic_italic, "Italic") { wrap("*", "*") }
            Hit(I.ic_link, "Link") { wrap("[", "](https://)") }
            Hit(I.ic_undo_2, "Undo typing") { value.undoState.undo() }
            Hit(I.ic_redo_2, "Redo typing") { value.undoState.redo() }
        }
    }
    Gap()
    Action("Save notes", enabled = value.text.length <= 80000) {
        s.applyField(t.copy(notes = value.text.toString()), "Notes edited")
    }
    if (value.text.length > 80000) Hint("Shorten the note to 80,000 characters.")
}

@Composable
fun StepEditor(s: Session, task: Task) {
    val input = rememberTextFieldState()
    val step = input.text.toString().trim().replace('\n', ' ').replace('\r', ' ')
    val notes = listOf(task.notes, "- [ ] $step").filter(String::isNotBlank).joinToString("\n")
    val valid = step.isNotBlank() && notes.length <= 80000 && !s.busy
    fun submit() {
        if (valid) s.applyField(task.copy(notes = notes), "Checklist updated")
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    OutlinedTextField(
        state = input,
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
        label = { Txt("Checklist step", 14, 500, c.muted) },
        textStyle = style(16, 500),
        shape = RoundedCornerShape(16.dp),
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions =
            KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
            ),
        onKeyboardAction = { submit() },
    )
    if (notes.length > 80000) Hint("Shorten the note to 80,000 characters.")
    Gap()
    Action("Save step", enabled = valid, click = ::submit)
}

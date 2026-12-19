package dev.gaurav.tasks

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.gaurav.tasks.R.drawable as I
import java.time.YearMonth
import kotlin.math.roundToInt

@Composable
fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    lines: Int = 1,
    hint: String = "",
    keyboard: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value,
        onChange,
        Modifier.fillMaxWidth().background(c.panel, RoundedCornerShape(16.dp)),
        label = { Txt(label, 14, 500, c.muted) },
        placeholder = { if (hint.isNotBlank()) Txt(hint, 15, 400, c.muted) },
        singleLine = lines == 1,
        minLines = lines,
        maxLines = if (lines > 1) Int.MAX_VALUE else 1,
        keyboardOptions =
            KeyboardOptions(
                keyboardType = keyboard,
                capitalization =
                    if (keyboard != KeyboardType.Text) KeyboardCapitalization.None
                    else KeyboardCapitalization.Sentences,
            ),
        textStyle = style(17, 500),
        shape = RoundedCornerShape(16.dp),
        colors =
            OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = c.muted.copy(.35f),
                focusedBorderColor = c.action,
            ),
    )
}

@Composable
fun Tabs(names: List<String>, active: String, choose: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .background(c.muted.copy(.10f), RoundedCornerShape(17.dp))
            .padding(4.dp)
    ) {
        names.forEach { name ->
            val selected = name == active
            val shape = RoundedCornerShape(14.dp)
            Box(
                Modifier.weight(1f)
                    .heightIn(min = 48.dp)
                    .then(
                        if (selected) Modifier.shadow(2.dp, shape).background(c.strong)
                        else Modifier.clip(shape)
                    )
                    .semantics { this.selected = selected }
                    .clickable(role = Role.Tab) { choose(name) },
                Alignment.Center,
            ) {
                Txt(
                    name,
                    14,
                    if (selected) 600 else 500,
                    if (selected) c.action else c.muted,
                    center = true,
                )
            }
        }
    }
}

@Composable
fun Hint(body: String) {
    Txt(body, 15, 400, c.muted, Modifier.padding(horizontal = 6.dp, vertical = 10.dp), lh = 22)
}

@Composable
fun Choices(options: List<String>, choice: String, select: (String) -> Unit) {
    Panel {
        options.forEachIndexed { i, label ->
            if (i > 0) Line()
            MenuRow(label, selectedChoice = choice == label) { select(label) }
        }
    }
}

@Composable
fun CalendarGrid(s: Session, selected: String, onDate: (String) -> Unit) {
    val initial = selected.ifEmpty { s.day.toString() }.date()
    var month by rememberSaveable(initial) { mutableStateOf(YearMonth.from(initial).toString()) }
    val ym = YearMonth.parse(month)
    val sunday = s.book.prefs.sunday
    val offset = (ym.atDay(1).dayOfWeek.value - if (sunday) 0 else 1) % 7
    Row(verticalAlignment = Alignment.CenterVertically) {
        Txt(ym.atDay(1).label("MMMM yyyy"), 17, 600, modifier = Modifier.weight(1f))
        Hit(I.ic_chevron_left, "Previous month") {
            if (ym.year > 1 || ym.monthValue > 1) month = ym.minusMonths(1).toString()
        }
        Hit(I.ic_chevron_right, "Next month") {
            if (ym.year < 9999 || ym.monthValue < 12) month = ym.plusMonths(1).toString()
        }
    }
    val tasks = s.book.tasks
    val planned =
        remember(tasks) {
            buildSet {
                tasks
                    .filter { it.open }
                    .forEach { task ->
                        if (task.plan.isNotEmpty()) add(task.plan)
                        if (task.deadline.isNotEmpty()) add(task.deadline)
                    }
            }
        }
    // Move the weekday headings and all weeks together. Under 336 dp, fitting
    // seven days to the viewport would give adjacent dates overlapping hit areas.
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val marker = maxOf(40.dp, (24 * LocalDensity.current.fontScale).dp)
        val cellHeight = marker + 8.dp
        val windowWidth = maxWidth
        val gridWidth = maxOf(windowWidth, cellHeight * 7)
        val scroll = rememberScrollState()
        val active = (initial.dayOfWeek.value - if (sunday) 0 else 1) % 7
        LaunchedEffect(active, scroll.maxValue) {
            if (scroll.maxValue != Int.MAX_VALUE) {
                scroll.scrollTo((active / 6f * scroll.maxValue).roundToInt())
            }
        }
        Column(Modifier.fillMaxWidth()) {
            if (gridWidth > windowWidth) {
                val visible = windowWidth / gridWidth
                val palette = c
                Canvas(Modifier.fillMaxWidth().padding(vertical = 5.dp).height(3.dp)) {
                    val travel = size.width * (1f - visible)
                    val offsetFraction = scroll.value.toFloat() / scroll.maxValue.coerceAtLeast(1)
                    val radius = androidx.compose.ui.geometry.CornerRadius(size.height / 2)
                    drawRoundRect(palette.line, cornerRadius = radius)
                    drawRoundRect(
                        palette.action,
                        androidx.compose.ui.geometry.Offset(offsetFraction * travel, 0f),
                        androidx.compose.ui.geometry.Size(size.width * visible, size.height),
                        radius,
                    )
                }
            }
            Column(Modifier.horizontalScroll(scroll)) {
                Row(Modifier.width(gridWidth)) {
                    (if (sunday) "SMTWTFS" else "MTWTFSS").forEach {
                        Txt(it.toString(), 13, 500, c.muted, Modifier.weight(1f), center = true)
                    }
                }
                Gap(8)
                repeat((offset + ym.lengthOfMonth() + 6) / 7) { week ->
                    Row(Modifier.width(gridWidth)) {
                        repeat(7) { i ->
                            val n = week * 7 + i + 1 - offset
                            if (n !in 1..ym.lengthOfMonth()) Spacer(Modifier.weight(1f))
                            else {
                                val date = ym.atDay(n)
                                val sel = date.toString() == selected
                                Box(
                                    Modifier.weight(1f)
                                        .height(cellHeight)
                                        .clip(CircleShape)
                                        .semantics {
                                            this.selected = sel
                                            contentDescription = date.label("d MMMM yyyy")
                                            if (date.toString() in planned)
                                                stateDescription = "Has tasks"
                                        }
                                        .clickable(role = Role.Button) { onDate(date.toString()) },
                                    Alignment.Center,
                                ) {
                                    Box(
                                        Modifier.size(marker)
                                            .then(
                                                when {
                                                    sel ->
                                                        Modifier.background(c.primary, CircleShape)
                                                    date == s.day ->
                                                        Modifier.border(
                                                            1.4.dp,
                                                            c.action,
                                                            CircleShape,
                                                        )
                                                    else -> Modifier
                                                }
                                            ),
                                        Alignment.Center,
                                    ) {
                                        Txt(
                                            "$n",
                                            16,
                                            if (sel) 600 else 400,
                                            if (sel) c.onPrimary else c.ink,
                                        )
                                    }
                                    if (date.toString() in planned && !sel)
                                        Box(Modifier.align(Alignment.BottomCenter)) {
                                            Dot(c.success, 4)
                                        }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PasswordField(label: String, state: TextFieldState) {
    var visible by remember { mutableStateOf(false) }
    OutlinedSecureTextField(
        state,
        Modifier.fillMaxWidth().background(c.panel, RoundedCornerShape(16.dp)),
        label = { Txt(label, 14, 500, c.muted) },
        textObfuscationMode =
            if (visible) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
        trailingIcon = {
            Hit(
                if (visible) I.ic_eye_off else I.ic_eye,
                if (visible) "Hide password" else "Show password",
            ) {
                visible = !visible
            }
        },
        textStyle = style(17, 500),
        shape = RoundedCornerShape(16.dp),
        colors =
            OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = c.muted.copy(.35f),
                focusedBorderColor = c.action,
            ),
    )
}

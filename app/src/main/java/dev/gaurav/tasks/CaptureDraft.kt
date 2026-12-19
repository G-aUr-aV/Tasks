package dev.gaurav.tasks

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Keeps IME composition, selection and the unsubmitted properties together across navigation. */
class CaptureDraft(private val initial: Task) {
    val input = TextFieldState()
    var fields by mutableStateOf(initial)
        private set

    val changed
        get() = fields != initial || input.text.isNotEmpty()

    fun task() = fields.copy(title = input.text.toString())

    private var applied by mutableStateOf<CaptureHint?>(null)

    fun lastHint() = applied?.takeIf { it.after == task() }

    fun applyHint(hint: CaptureHint, undo: Boolean) {
        if (task() != if (undo) hint.after else hint.before) return
        val value = if (undo) hint.before else hint.after
        update(value)
        input.setTextAndPlaceCursorAtEnd(value.title)
        applied = if (undo) null else hint
    }

    fun update(task: Task) {
        fields = task.copy(title = "")
    }
}

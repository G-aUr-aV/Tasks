package dev.gaurav.tasks

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Keeps IME composition, selection and the unsubmitted properties together across navigation. */
class CaptureDraft(private val initial: Task) {
    val input = TextFieldState()
    var fields by mutableStateOf(initial)
        private set
    val changed get() = fields != initial || input.text.isNotEmpty()
    fun task() = fields.copy(title = input.text.toString())
    fun update(task: Task) {
        fields = task.copy(title = "")
    }
}

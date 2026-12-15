package dev.gaurav.tasks

import android.content.SharedPreferences

// A failed synchronous write must stop the connection or sync before it reports success.
internal inline fun SharedPreferences.commitChecked(change: SharedPreferences.Editor.() -> Unit) {
    val editor = edit()
    editor.change()
    check(editor.commit())
}

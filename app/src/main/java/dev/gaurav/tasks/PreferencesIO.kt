package dev.gaurav.tasks

import android.content.SharedPreferences

// A failed synchronous write must stop the connection or sync before it reports success.
@android.annotation.SuppressLint("UseKtx") // KTX edit(commit = true) discards the success flag.
internal inline fun SharedPreferences.commitChecked(change: SharedPreferences.Editor.() -> Unit) {
    val transaction = edit().apply(change)
    check(transaction.commit())
}

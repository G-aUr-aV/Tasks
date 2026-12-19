package dev.gaurav.tasks

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.gaurav.tasks.R.drawable as I
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun PasswordForm(s: Session, r: Recovery, busy: Boolean) {
    val unlock = s.page == Page.UNLOCK_BACKUP
    val file = s.page == Page.SAVE_BACKUP_FILE
    val first = remember { TextFieldState() }
    val confirmation = remember { TextFieldState() }
    val password = first.text.toString()
    val again = confirmation.text.toString()
    Txt(
        when {
            unlock -> r.source
            file -> "Save an encrypted copy"
            else -> "Protect your backup"
        },
        24,
        600,
        modifier = Modifier.padding(6.dp),
    )
    Hint(
        when {
            unlock -> "Use the password you chose when you created this copy."
            file -> "Choose Google Drive or a folder on your device in the Android file picker."
            else -> "You’ll need this password to restore from ${r.account} on another phone."
        }
    )
    Gap()
    PasswordField(if (unlock) "Backup password" else "Password", first)
    if (!unlock) {
        Gap()
        PasswordField("Confirm password", confirmation)
        if (password.length < 8) Hint("Use at least 8 characters.")
        else if (again.isNotEmpty() && password != again) Hint("The passwords don’t match.")
        Gap()
        Info(
            "Keep your password safe",
            "Tasks can’t reset it. Save it separately from the backup.",
            I.ic_key,
        )
    }
    Gap(24)
    Action(
        when {
            unlock -> "Review contents"
            file -> "Choose where to save"
            else -> "Continue"
        },
        enabled = !busy && if (unlock) password != "" else password.length >= 8 && password == again,
    ) {
        val secret = password.toCharArray()
        when {
            unlock -> r.unlock(secret)
            file ->
                r.run("Encrypting backup") {
                    val book = s.book
                    try {
                        r.pendingFile =
                            withContext(Dispatchers.Default) { Archive.seal(book, secret) }
                    } finally {
                        secret.fill(0.toChar())
                    }
                    r.saveAs("Tasks-${s.day}.daylight")
                }
            else -> {
                r.secret = secret
                s.go(Page.BACKUP_OPTIONS)
            }
        }
    }
}

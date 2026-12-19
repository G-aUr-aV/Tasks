package dev.gaurav.tasks

import android.accounts.AccountManager
import android.app.Activity
import android.content.SharedPreferences
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.tasks.Tasks
import dev.gaurav.tasks.R.drawable as I
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*

@Composable
internal fun CalendarScreen(s: Session, b: Book) {
    val ctx = LocalContext.current
    val settings = remember { CalendarSettings(ctx) }
    val scope = rememberCoroutineScope()
    var pending by rememberSaveable { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var disconnect by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(settings) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> revision++ }
        settings.prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { settings.prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val connected = remember(revision) { settings.enabled }
    fun perform(block: suspend () -> Unit) {
        if (working) return
        working = true
        message = ""
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = calendarFailure(e)
            } finally {
                working = false
                revision++
            }
        }
    }
    suspend fun finish(token: String?) {
        if (token.isNullOrBlank() || pending.isBlank())
            throw CalendarError("Google Tasks access wasn’t granted. Try again.")
        val account = pending
        withContext(Dispatchers.IO) { settings.sync(account, token, connect = !connected) }
        s.notice = Notice("Google Tasks synced")
    }
    val consent =
        rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
            if (it.resultCode == Activity.RESULT_OK)
                perform {
                    finish(
                        Identity.getAuthorizationClient(ctx)
                            .getAuthorizationResultFromIntent(it.data)
                            .accessToken
                    )
                }
            else message = "Permission cancelled. Your phone’s list is unchanged."
        }
    fun connect(owner: String) {
        pending = owner
        perform {
            val result =
                withContext(Dispatchers.IO) {
                    Tasks.await(authorize(ctx, owner, TASKS_SCOPE), 45, TimeUnit.SECONDS)
                }
            if (result.hasResolution())
                consent.launch(
                    IntentSenderRequest.Builder(requireNotNull(result.pendingIntent)).build()
                )
            else finish(result.accessToken)
        }
    }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            val account = it.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
            if (it.resultCode == Activity.RESULT_OK && !account.isNullOrEmpty()) connect(account)
        }

    Head("Google Calendar", s::back)
    val count = b.open.count { it.calendarDate(s.zone) != null }
    Panel {
        Column(Modifier.padding(18.dp)) {
            Meta(
                I.ic_calendar_days,
                if (connected) "Google Tasks  ·  Connected" else "Google Tasks  ·  Off",
            )
            Gap(12)
            Txt(if (connected) DAYLIGHT_LIST else "On your calendar", 23, 650)
            Gap(6)
            Txt(
                if (connected) settings.owner
                else "See dated tasks in Calendar and check them off in either app.",
                15,
                400,
                c.muted,
                lh = 22,
            )
            Gap()
            if (connected) {
                Txt(
                    if (settings.last == 0L) "First sync pending"
                    else "Last sync  ·  " + settings.last.stamp(s.zone),
                    14,
                    500,
                )
                Gap(12)
            } else {
                Txt(
                    if (count == 0) "Your next dated task will appear in Calendar."
                    else quantity(count) + " ready to share",
                    14,
                    500,
                )
                Gap(12)
            }
            Action(
                if (working) "Please wait…"
                else if (connected) "Sync now" else "Connect Google Tasks",
                enabled = !working,
            ) {
                if (connected) connect(settings.owner)
                else
                    runCatching {
                            picker.launch(
                                AccountManager.newChooseAccountIntent(
                                    null,
                                    null,
                                    arrayOf("com.google"),
                                    null,
                                    null,
                                    null,
                                    null,
                                )
                            )
                        }
                        .onFailure { message = "Google accounts are unavailable on this phone." }
            }
        }
    }
    val savedError = remember(revision) { settings.error }
    val error = message.ifEmpty { savedError }
    if (error.isNotBlank() && !working) {
        Gap()
        Info("Sync needs attention", error)
    }
    Section("What Calendar shows")
    Panel {
        MenuRow(
            "One day per task",
            I.ic_sun,
            "The planned day comes first, then the deadline or reminder day. Timed alerts stay on your phone.",
        )
        Line(52)
        MenuRow(
            "Check off in either app",
            I.ic_circle_check,
            "Edit titles and dates here. Moving a task to Trash or clearing all dates removes it from Calendar.",
        )
        Line(52)
        MenuRow(
            "Private notes",
            I.ic_lock,
            "Only the title, day, completion and a matching code go to Google. Your notes, labels and projects stay out of Calendar.",
        )
    }
    Gap(10)
    if (connected) {
        Hint(
            "Turn on Tasks in Google Calendar for this account. Changes sync in the background when Android allows. Use Sync now for an immediate update."
        )
        Gap(10)
        Action("Disconnect Google Tasks", soft = true, enabled = !working) { disconnect = true }
    } else {
        Hint(
            "Google asks for access to all your Google Tasks. This app looks up the $DAYLIGHT_LIST list and updates only its own linked tasks there. Drive backup is separate."
        )
    }
    if (disconnect)
        AlertDialog(
            onDismissRequest = { disconnect = false },
            title = { Txt("Stop syncing tasks?", 21, 600) },
            text = {
                Txt(
                    "Existing copies will stay in Google Tasks. Changes on this phone will stop going to Google.",
                    15,
                    400,
                )
            },
            confirmButton = {
                Link("Disconnect", c.danger) {
                    disconnect = false
                    perform {
                        withContext(Dispatchers.IO) { settings.disconnect() }
                        pending = ""
                    }
                }
            },
            dismissButton = { Link("Cancel") { disconnect = false } },
        )
}

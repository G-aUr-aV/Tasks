package dev.gaurav.tasks

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.gaurav.tasks.R.drawable as I
import java.time.LocalDate
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    val session: Session by viewModels { viewModelFactory { initializer { Session(application) } } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) open(intent)
        setContent {
            val data by session.store.book.collectAsStateWithLifecycle()
            val book = data
            val prefs = book?.prefs ?: Preferences()
            val day = planningDay(session, prefs, book != null)
            TasksTheme(prefs, day) {
                val view = LocalView.current
                val dark = c.dark
                SideEffect {
                    WindowCompat.getInsetsController(window, view).apply {
                        isAppearanceLightStatusBars = !dark
                        isAppearanceLightNavigationBars = !dark
                    }
                }
                Box(
                    Modifier.fillMaxSize().background(c.base).safeDrawingPadding(),
                    Alignment.Center,
                ) {
                    when {
                        session.failed ->
                            Empty(
                                "Couldn’t open your list",
                                "Your data has been left in place.",
                                I.ic_alert_triangle,
                                "Try again",
                                session::start,
                            )
                        book == null -> CircularProgressIndicator()
                        else -> Workspace(session, book, day)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        runCatching { CalendarSettings(this).enqueue(foreground = true) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        open(intent)
    }

    private fun open(intent: Intent) {
        session.open(intent.action, intent.getStringExtra("task"))
    }
}

// One date drives the agenda, the artwork and rollover. Re-evaluate immediately
// on foreground and when the planning zone changes, without a background job.
@Composable
private fun planningDay(session: Session, prefs: Preferences, loaded: Boolean): LocalDate {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val fixed = session.fixedTime
    var date by
        remember(prefs.zone, fixed) {
            mutableStateOf(fixed?.toLocalDate() ?: LocalDate.now(prefs.zoneId()))
        }
    LaunchedEffect(lifecycle, loaded, prefs.zone, fixed) {
        if (loaded)
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    date = session.day
                    session.rollover()
                    delay(30_000)
                }
            }
    }
    return date
}

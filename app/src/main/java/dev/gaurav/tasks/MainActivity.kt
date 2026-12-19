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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.gaurav.tasks.R.drawable as I

class MainActivity : ComponentActivity() {
    val session: Session by viewModels { viewModelFactory { initializer { Session(application) } } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) open(intent)
        setContent {
            val data by session.store.book.collectAsStateWithLifecycle()
            val book = data
            TasksTheme(book?.prefs ?: Preferences()) {
                val view = LocalView.current
                val dark = c.dark
                SideEffect {
                    WindowCompat.getInsetsController(window, view).apply {
                        isAppearanceLightStatusBars = !dark
                        isAppearanceLightNavigationBars = !dark
                    }
                }
                Box(Modifier.fillMaxSize().background(c.base).safeDrawingPadding(), Alignment.Center) {
                    when {
                        session.failed -> Empty("Couldn’t open your list", "Your data has been left in place.",
                            I.ic_alert_triangle, "Try again", session::start)
                        book == null -> CircularProgressIndicator()
                        else -> Workspace(session, book)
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

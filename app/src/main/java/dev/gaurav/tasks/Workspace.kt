package dev.gaurav.tasks

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import dev.gaurav.tasks.R.drawable as I

val tabs = listOf("Today", "Upcoming", "Search", "More")
private val tabIcons = listOf(I.ic_sun, I.ic_calendar_week, I.ic_search, I.ic_dots)

@Composable
fun Workspace(s: Session, b: Book) {
    RecoveryLaunchers(s)
    val holder = rememberSaveableStateHolder()
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { runCatching { Alerts.update(context, null, s.store.load()) } }
    }
    var today by remember(b.prefs.zone, s.fixedTime) { mutableStateOf(s.day) }
    LaunchedEffect(b.prefs.zone, s.fixedTime) {
        while (true) {
            today = s.day
            s.rollover()
            delay(30_000)
        }
    }
    val page = s.page
    val dock = (page in tabs || page == "All tasks") && s.selected == null
    val ime = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val fm = LocalFocusManager.current
    LaunchedEffect(page, s.sheet) { if (s.sheet.isNotEmpty()) fm.clearFocus() }
    BackHandler(s.pages.size > 1 || page != "Today" || s.selected != null) { s.back() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val rail = maxWidth >= 680.dp && maxHeight >= 380.dp
        val small = maxHeight < 430.dp
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center) {
            if (rail && dock) Dock(s, rail = true)
            Column(Modifier.widthIn(max = 620.dp).fillMaxSize()) {
                Box(Modifier.weight(1f)) {
                    holder.SaveableStateProvider(s.contentKey) {
                        if (page == "Today") Today(s, b, today)
                        else {
                            val scroll = rememberScrollState()
                            Column(Modifier.fillMaxSize().verticalScroll(scroll)
                                .padding(horizontal = if (compact) 12.dp else 16.dp)
                                .padding(bottom = if (s.notice != null) 86.dp else 32.dp)) {
                                OtherPage(s, b)
                            }
                        }
                    }
                    s.notice?.let { NoticeBar(s, it, Modifier.align(Alignment.BottomCenter)) }
                }
                s.captureKey?.let { key ->
                    key(key) {
                        Box(Modifier.padding(horizontal = if (compact) 10.dp else 16.dp, vertical = if (small) 4.dp else 10.dp)) {
                            Composer(s, key)
                        }
                    }
                }
                if (!rail && dock && !ime) Dock(s, rail = false)
            }
        }
    }
    if (s.sheet.isNotEmpty()) SheetContent(s, b)
    if (s.error.isNotBlank()) {
        fun dismiss() { s.error = ""; s.retry = null }
        AlertDialog(
            onDismissRequest = ::dismiss,
            title = { Txt("Couldn’t save changes", 22, 600) },
            text = { Txt(s.error, 15, 400) },
            confirmButton = {
                s.retry?.let { retry -> Link("Try again") { dismiss(); retry() } }
            },
            dismissButton = { Link("Close", click = ::dismiss) }
        )
    }
}

@Composable
private fun NoticeBar(s: Session, notice: Notice, modifier: Modifier) {
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(notice) {
        val duration = if (notice.click == null) 2500L else 6000L
        delay(accessibility?.calculateRecommendedTimeoutMillis(duration, containsIcons = true,
            containsText = true, containsControls = notice.click != null) ?: duration)
        if (s.notice === notice) s.notice = null
    }
    Row(modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()
        .background(c.inverse, RoundedCornerShape(16.dp))
        .padding(start = 16.dp, end = 10.dp, top = 4.dp, bottom = 4.dp)
        .heightIn(min = 48.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically) {
        if (notice.text == "Task completed") {
            IconPic(I.ic_circle_check, 20, c.base)
            Space()
        }
        Txt(notice.text, 15, 500, c.base, Modifier.weight(1f))
        notice.click?.let { action ->
            Link(notice.action, c.inverseAction) { s.notice = null; action() }
        }
    }
}

@Composable
private fun Dock(s: Session, rail: Boolean) {
    val selected = if (s.page == "All tasks") "More" else s.page
    @Composable
    fun Item(i: Int, label: String, modifier: Modifier) {
        val active = label == selected
        val large = LocalDensity.current.fontScale > 1.6f
        val caption = if (label == "Upcoming" && compact) "Next" else label
        val color = if (active) c.btn else c.mut
        Column(
            modifier.heightIn(min = 76.dp).clip(RoundedCornerShape(16.dp))
                .semantics { this.selected = active
                    if (large || caption != label) contentDescription = label }.clickable(role = Role.Tab) { s.home(label) }
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(Modifier.size(60.dp, 33.dp).then(if (active) Modifier.background(c.selected, CircleShape) else Modifier),
                Alignment.Center) { IconPic(tabIcons[i], 23, color) }
            if (!large) {
                Gap(4)
                Txt(caption, 12, 600, color, center = true, lines = 1)
            }
        }
    }
    if (rail) {
        Column(Modifier.width(116.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(6.dp)) {
            tabs.forEachIndexed { i, label -> Item(i, label, Modifier.fillMaxWidth()) }
        }
    } else {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            tabs.forEachIndexed { i, label -> Item(i, label, Modifier.weight(1f)) }
        }
    }
}

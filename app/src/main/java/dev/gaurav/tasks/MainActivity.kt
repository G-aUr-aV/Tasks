@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
package dev.gaurav.tasks

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.activity.compose.BackHandler
import kotlinx.coroutines.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import dev.gaurav.tasks.R.drawable as I

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity: ComponentActivity() {
    val session:Session by viewModels { viewModelFactory { initializer { Session(application) } } }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if(savedInstanceState==null) open(intent)
        setContent {
            val book by session.store.book.collectAsStateWithLifecycle()
            val data=book
            when {
                session.failed -> Box(Modifier.fillMaxSize(),Alignment.Center){
                    Empty("Couldn’t open your list","Your data has been left in place.",I.ic_alert_triangle,"Try again",session::start)
                }
                data==null -> Box(Modifier.fillMaxSize(),Alignment.Center){ CircularProgressIndicator() }
                else -> Tasks(session,data)
            }
        }
    }
    override fun onResume() {
        super.onResume()
        runCatching { CalendarSettings(this).enqueue(foreground=true) }
    }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent);open(intent) }
    private fun open(intent:Intent) {
        val id=intent.getStringExtra("task") ?: return
        if(session.store.book.value==null) session.pendingOpen=id
        else session.book.task(id)?.let { session.home();session.details(it) }
    }
}
val tabs=listOf("Today","Upcoming","Search","More")
val tabIcons=listOf(I.ic_sun,I.ic_calendar_week,I.ic_search,I.ic_dots)

@Composable fun Tasks(s:Session,b:Book) {
    val dark=when(b.prefs.theme) { "Light"->false; "Dark"->true; else->isSystemInDarkTheme() }
    val colors=remember(dark){Palette(dark)}
    val view=LocalView.current
    val activity=androidx.activity.compose.LocalActivity.current as MainActivity
    SideEffect {
        WindowCompat.getInsetsController(activity.window,view).apply {
            isAppearanceLightStatusBars=!dark
            isAppearanceLightNavigationBars=!dark
        }
    }
    val scheme=(if(dark) darkColorScheme() else lightColorScheme()).copy(primary=colors.btn,onPrimary=colors.on,
        surface=colors.sheet,onSurface=colors.ink,onSurfaceVariant=colors.mut)
    val density=LocalDensity.current
    CompositionLocalProvider(LocalPalette provides colors, LocalDensity provides Density(density.density,density.fontScale*b.prefs.scale)) {
        MaterialTheme(colorScheme=scheme) { AppContent(s,b) }
    }
}
@Composable fun AppContent(s:Session,b:Book) {
    RecoveryLaunchers(s)
    val holder=rememberSaveableStateHolder()
    val activityContext=LocalContext.current
    LaunchedEffect(Unit) { withContext(Dispatchers.IO){runCatching { Alerts.update(activityContext,null,s.store.load()) }} }
    var now by remember(b.prefs.zone,s.fixedTime) { mutableStateOf(s.now()) }
    LaunchedEffect(b.prefs.zone,s.fixedTime) { while(true){ now=s.now();s.rollover();delay(30_000) } }
    val page=s.page
    val dock=page in tabs || page=="All tasks" || page=="Task details"
    val ime=WindowInsets.ime.getBottom(LocalDensity.current)>0
    val fm=LocalFocusManager.current
    LaunchedEffect(page,s.sheet){ if(s.sheet.isNotEmpty()) fm.clearFocus() }
    BackHandler(s.pages.size>1 || page!="Today" || s.selected!=null) { s.back() }
    Box(Modifier.fillMaxSize().sky(now.hour+now.minute/60.0,c.dark).safeDrawingPadding(),Alignment.TopCenter){
        Box(Modifier.widthIn(max=620.dp).fillMaxSize()) {
            holder.SaveableStateProvider(if(page=="Project")page+s.projectId else page) {
                val scroll=rememberScrollState()
                Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal=if(compact)12.dp else 16.dp)
                    .padding(bottom=if(dock&&!ime) 122.dp else 56.dp)) {
                    when(page){
                        "Today" -> Today(s,b,now.toLocalDate())
                        else -> OtherPage(s,b)
                    }
                }
            }
            if(dock && !ime) Dock(s,Modifier.align(Alignment.BottomCenter))
            val n=s.notice
            if(n!=null){
                LaunchedEffect(n){delay(if(n.click==null) 2500 else 6000);if(s.notice===n)s.notice=null}
                Row(Modifier.align(Alignment.BottomCenter).padding(horizontal=16.dp).padding(bottom=if(dock&&!ime)94.dp else 10.dp)
                    .fillMaxWidth().background(if(c.dark)rgb(0xEDE9FF) else rgb(0x242033),RoundedCornerShape(17.dp))
                    .padding(horizontal=16.dp,vertical=4.dp).heightIn(min=48.dp).semantics { liveRegion=LiveRegionMode.Polite },
                    verticalAlignment=Alignment.CenterVertically){
                    Txt(n.text,14,500,if(c.dark)rgb(0x25203C) else Color.White,Modifier.weight(1f))
                    if(n.click!=null)Link(n.action,if(c.dark)rgb(0x5530AF) else rgb(0xD5C1FF)){
                        s.notice=null;n.click.invoke()
                    }
                }
            }
        }
    }
    if(s.sheet.isNotEmpty()) SheetContent(s,b)
    if(s.error.isNotBlank()) AlertDialog(onDismissRequest={s.error=""},title={Txt("Couldn’t save changes",22,600)},
        text={Txt(s.error,15,400)}, confirmButton={ if(s.retry!=null) Link("Try again"){s.error="";s.retry?.invoke();s.retry=null} },
        dismissButton={ Link("Close"){s.error="";s.retry=null} })
}
@Composable fun Dock(s:Session,modifier:Modifier) {
    val selected=when(s.page){ "Task details"->s.pages.dropLast(1).lastOrNull(); "All tasks"->"More";else->s.page }
    val base=if(c.dark)rgb(0x110F1D)else rgb(0xEEE7F6)
    val bottom=if(c.dark)rgb(0x19131E)else rgb(0xF9E4E1)
    Column(modifier.background(Brush.verticalGradient(0f to base.copy(0f),.36f to base,1f to bottom))
        .padding(start=10.dp,end=10.dp,top=39.dp,bottom=3.dp)) {
        Panel(high=true,r=25){
            Row(Modifier.fillMaxWidth().padding(6.dp)){
                tabs.forEachIndexed { i,label ->
                    val active=label==selected
                    val shape=RoundedCornerShape(20.dp)
                    Column(Modifier.weight(1f).heightIn(min=56.dp)
                        .then(if(active) Modifier.shadow(3.dp,shape).background(c.strong) else Modifier.clip(shape))
                        .semantics { this.selected=active }.clickable(role=Role.Tab) { s.home(label) }.padding(vertical=6.dp),
                        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                        IconPic(tabIcons[i],22,if(active)c.accent else c.mut)
                        Gap(4)
                        Txt(label,if(compact)10 else 12,if(active)600 else 500,if(active)c.ink else c.mut,center=true)
                    }
                }
            }
        }
    }
}


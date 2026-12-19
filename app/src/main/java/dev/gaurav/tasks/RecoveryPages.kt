package dev.gaurav.tasks

import androidx.compose.foundation.layout.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.gaurav.tasks.R.drawable as I
import java.io.File
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private data class LocalCopy(val file: File, val date: String)

@Composable fun DataPages(s:Session,b:Book){
    val r=s.recovery
    val page=s.page
    val config=r.config
    val stamp=r.refresh
    val busy=r.working!=""||s.busy
    var disconnect by remember { mutableStateOf(false) }
    Head(page.title,s::back)
    if(r.working!=""){
        Panel {Column(Modifier.padding(18.dp)){Txt(r.working,18,600);Gap();LinearProgressIndicator(Modifier.fillMaxWidth());Gap()
            Txt("Your list is saved on this phone.",14,400,c.muted)}}
        Gap()
    }
    if(r.error.isNotEmpty()){ Info("Couldn’t finish",r.error);Gap() }
    when(page) {
        Page.DATA_AND_RECOVERY -> {
            Section("Backups")
            Panel {
                MenuRow("Google Drive",I.ic_cloud,config.summary()){s.go(Page.GOOGLE_DRIVE_BACKUP)};Line(52)
                MenuRow("Local backups",I.ic_archive,"Up to 7 recent copies"){s.go(Page.LOCAL_BACKUPS)};Line(52)
                MenuRow("Save backup file",I.ic_download,"Password protected · phone or Drive"){s.go(Page.SAVE_BACKUP_FILE)};Line(52)
                MenuRow("Restore from file",I.ic_upload,"Check contents before replacing"){r.openFile()}
            }
            Gap(20);Section("Tasks and projects")
            Panel {
                MenuRow("Export as JSON",I.ic_file_json,"Readable file without a password"){s.go(Page.EXPORT_AS_JSON)};Line(52)
                MenuRow("Earlier versions",I.ic_history,"Choose a task to review its edits"){s.go(Page.VERSION_HISTORY)};Line(52)
                MenuRow("Trash",I.ic_trash,quantity(b.removed.size)+" removed"){s.go(Page.TRASH)}
            }
            Hint("Local copies stay on this phone. Save a file elsewhere before removing the app.")
        }
        Page.VERSION_HISTORY -> {
            val edits=remember(b.tasks,b.versions) {
                val touched=b.versions.mapTo(HashSet()) { it.task.id }
                b.tasks.filter { it.id in touched }.sortedByDescending { it.updated }
            }
            if(edits.isEmpty()) Empty("No previous versions","Edits to your tasks will appear here.",I.ic_history)
            else Panel { edits.forEach { t -> MenuRow(t.title,I.ic_history,t.updated.stamp(s.zone)){s.target=t;s.draftKey="";s.go(Page.EARLIER_VERSIONS)} } }
        }
        Page.LOCAL_BACKUPS -> {
            Hint("These copies stay on this phone. Tasks saves a changed list at most once every 24 hours and makes a safety copy before restoring.")
            val zone=s.zone
            val copies by produceState<List<LocalCopy>?>(null,stamp,b,zone) {
                value = withContext(Dispatchers.IO) { s.store.copies().map { LocalCopy(it,it.lastModified().stamp(zone)) } }
            }
            val list=copies
            if(list==null) LinearProgressIndicator(Modifier.fillMaxWidth())
            else
            if(list.isEmpty())Empty("No copies yet","Your first saved task will create a local backup.",I.ic_archive)
            else Panel{
                list.forEach { (f,date) ->
                    MenuRow(date,I.ic_archive,if("before-restore" in f.name)"Before restore" else "Local backup") {
                        r.run("Checking local copy"){
                            r.preview=withContext(Dispatchers.IO){s.store.readCopy(f)}
                            r.source=date+"  ·  On this phone"
                            s.go(Page.REVIEW_RESTORE)
                        }
                    }
                }
            }
        }
        Page.EXPORT_AS_JSON -> {
            Banner("Tasks and projects","Export titles, dates, notes, checklists and labels. Use a backup to keep settings, Trash and history too.",I.ic_file_json)
            Gap();Info("Anyone with the file can read it","Choose a private location for this export.",I.ic_lock)
            Gap(26);Action("Choose where to save",enabled=!busy){r.export()}
        }
        Page.GOOGLE_DRIVE_BACKUP -> {
            if(!config.configured){
                Banner("Back up your tasks","Save a password-protected copy in Google Drive. You can keep using Tasks offline without a Google account.",I.ic_cloud_upload)
                Gap(24);Section("What’s included")
                Panel {
                    MenuRow("Tasks and projects",I.ic_list_check,"Notes, checklists, labels and dates");Line(52)
                    MenuRow("History and settings",I.ic_history,"Done, Trash and previous versions")
                }
                Gap(12)
                Hint("Tasks uses its own private folder in Drive. To move your list to another phone, restore a backup there.")
                Gap(28);Action("Connect Google Drive",enabled=!busy){s.go(Page.CONNECT_GOOGLE_DRIVE)}
                CenterLink("Restore an existing backup"){s.go(Page.FIND_YOUR_BACKUPS)}
            }else{
                val last=config.last
                if(config.error.isNotEmpty()) {Info("Automatic backup",config.error);Gap()}
                Banner(if(last==0L)"Ready to back up" else "Last successful backup",
                    if(last==0L)"Make your first copy on Google Drive." else last.stamp(s.zone)+"\nYour backup is password protected.",I.ic_cloud)
                Gap();Action("Back up now",icon=I.ic_cloud_upload,enabled=!busy){r.authenticate(DriveAction.BACKUP)}
                Gap(24)
                Panel {
                    MenuRow("Restore a backup",I.ic_history,"Keep the seven latest successful copies"){r.authenticate(DriveAction.RESTORE)};Line(52)
                    MenuRow("Automatic backup",I.ic_calendar_week,"Daily when tasks change",switch=config.automatic){
                        r.run("Updating options"){config.setSchedule(!config.automatic,config.wifi)}
                    }
                    Line(52);MenuRow("Wi-Fi only",I.ic_wifi,"For automatic backups",switch=config.wifi){
                        r.run("Updating options"){config.setSchedule(config.automatic,!config.wifi)}
                    }
                }
                Section("Google account")
                Panel {MenuRow(config.owner,I.ic_cloud,"Password protected")}
                CenterLink("Disconnect Google Drive"){disconnect=true}
            }
            CenterLink("Save a backup file instead"){s.go(Page.SAVE_BACKUP_FILE)}
            CenterLink("Restore from file"){r.openFile()}
        }
        Page.CONNECT_GOOGLE_DRIVE,Page.FIND_YOUR_BACKUPS -> {
            Hint("Choose your Google account. Tasks will request access to its own app data in Drive.")
            Gap();Panel{MenuRow("Private app storage",I.ic_lock,"No access to your other Drive files")}
            Hint("Cancel at any time to keep working offline.")
            Gap(24);Action("Choose Google account",enabled=!busy){r.authenticate(if(page==Page.FIND_YOUR_BACKUPS)DriveAction.RESTORE else DriveAction.CONNECT,"")}
            CenterLink("Use a backup file"){if(page==Page.FIND_YOUR_BACKUPS)r.openFile() else s.go(Page.SAVE_BACKUP_FILE)}
        }
        Page.BACKUP_PASSWORD,Page.SAVE_BACKUP_FILE,Page.UNLOCK_BACKUP -> PasswordForm(s,r,busy)
        Page.BACKUP_OPTIONS -> {
            var daily by rememberSaveable { mutableStateOf(true) }
            var wifi by rememberSaveable { mutableStateOf(true) }
            Panel { MenuRow("Google Drive",I.ic_cloud,r.account);Line(52);MenuRow("Backup password",I.ic_lock,"Set for this account") }
            Gap(16);Section("Automatic backup")
            Panel {
                MenuRow("Back up daily",I.ic_calendar_week,"Only when tasks change",switch=daily){daily=!daily}
                Line(52);MenuRow("Wi-Fi only",I.ic_wifi,"Wait for a Wi-Fi connection",switch=wifi){wifi=!wifi}
            }
            Hint("Keep the seven latest successful backups. A failed upload leaves your previous copies in place.")
            Gap();Action("Back up now",icon=I.ic_cloud_upload,enabled=!busy){r.connect(daily,wifi)}
        }
        Page.RESTORE_A_BACKUP -> {
            Hint(r.account+"  ·  Google Drive")
            if(r.copies.isEmpty())Empty("No backups found","Try another account or restore an encrypted backup file.",I.ic_cloud)
            else Panel {
                r.copies.forEach { copy ->
                    MenuRow(Instant.parse(copy.createdTime).toEpochMilli().stamp(s.zone),I.ic_history,
                        "${(copy.size.toLong()+1023)/1024} KB  ·  Password protected"){
                        r.selected=copy;r.authenticate(DriveAction.DOWNLOAD,r.account)
                    }
                }
            }
            CenterLink("Refresh"){r.authenticate(DriveAction.RESTORE,r.account)}
            if(!config.configured)CenterLink("Choose another account"){r.authenticate(DriveAction.RESTORE,"")}
        }
        Page.REVIEW_RESTORE -> {
            val copy=r.preview?:return
            Hint(r.source);Gap(16)
            Panel{
                Compare("","On phone","Backup")
                listOf("Open tasks" to { x:Book->x.open.size },"Completed" to {x:Book->x.finished.size},
                    "Projects" to { x:Book->x.projects.size },"In Trash" to {x:Book->x.removed.size}).forEach{(name,total)->
                    Line();Compare(name,total(b).toString(),total(copy).toString())
                }
            }
            Gap(22);Info("Replace the data on this phone?","This replaces tasks, projects, settings and history. Tasks saves a local copy first so you can undo the restore.")
            val calendar=CalendarSettings(LocalContext.current)
            if(calendar.enabled) Hint("Dated tasks in this backup will sync to Google Tasks for ${calendar.owner}. Disconnect Google Calendar in Settings first to keep them on this phone.")
            Gap(24);Action("Replace and restore",danger=true,enabled=!busy) {
                s.save("Backup restored",safety=true,after={s.resetDrafts();s.home()}){copy}
            }
            CenterLink("Cancel"){s.back()}
        }
        else -> error("Unexpected data page")
    }
    if(disconnect)AlertDialog(onDismissRequest={disconnect=false},title={Txt("Disconnect Google Drive?",22,600)},
        text={Txt("Future backups will stop. Your tasks stay on this phone and existing copies stay in Drive.",15,400)},
        confirmButton={Link("Disconnect",c.danger){
            disconnect=false
            r.run("Disconnecting"){withContext(Dispatchers.IO){driveLock.withLock{config.disconnect()}};r.forget();r.account="";r.copies=emptyList()}
        }},dismissButton={Link("Stay connected"){disconnect=false}})
}

@Composable fun Compare(label:String,a:String,b:String){
    Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=16.dp),verticalAlignment=Alignment.CenterVertically){
        Txt(label,16,500,modifier=Modifier.weight(1.5f))
        Txt(a,if(label=="")13 else 16,500,c.muted,Modifier.weight(1f),center=true)
        Txt(b,if(label=="")13 else 16,600,c.action,Modifier.weight(1f),center=true)
    }
}
@Composable fun CenterLink(label:String,click:()->Unit){ Box(Modifier.fillMaxWidth(),Alignment.Center){Link(label,click=click)} }
@Composable fun Banner(title:String,body:String,icon:Int){
    Panel{
        Column(Modifier.padding(21.dp)){
            IconPic(icon,35,c.action);Gap(17)
            Txt(title,25,700);Gap(6);Txt(body,15,400,c.muted,lh=22)
        }
    }
}

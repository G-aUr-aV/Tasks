@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
package dev.gaurav.tasks

import androidx.compose.foundation.text.input.*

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

import android.accounts.AccountManager
import android.app.Activity
import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.viewModelScope
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.tasks.Tasks
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import java.util.concurrent.TimeUnit

class Recovery(val s:Session){
    val context=s.getApplication<Application>()
    val config=DriveSettings(context)
    var working by mutableStateOf("")
    var error by mutableStateOf("")
    var account by mutableStateOf("")
    var command=""
    var secret:CharArray?=null
    var pendingFile:ByteArray?=null
    var preview by mutableStateOf<Book?>(null)
    var source by mutableStateOf("")
    var selected:RemoteCopy?=null
    var copies by mutableStateOf<List<RemoteCopy>>(emptyList())
    var refresh by mutableIntStateOf(0)
    var chooseAccount:()->Unit={}
    var resolve:(IntentSenderRequest)->Unit={}
    var saveAs:(String)->Unit={}
    var exportAs:(String)->Unit={}
    var openFile:()->Unit={}
    fun forget(){
        secret?.fill(0.toChar());secret=null
        pendingFile=null;preview=null;selected=null
    }
    fun run(label:String,block:suspend ()->Unit) {
        if(working.isNotEmpty())return
        working=label;error=""
        s.viewModelScope.launch {
            try { block() }
            catch(e:CancellationException){throw e}
            catch(e:Exception) {
                error=backupFailure(e)
                if(s.page !in dataRoutes)s.notice=Notice(error)
            } finally {working="";refresh++}
        }
    }
    fun authenticate(action:String,owner:String=config.owner){
        command=action;error=""
        if(owner.isEmpty()){
            runCatching { chooseAccount() }.onFailure {error="Google accounts are unavailable. Use a backup file instead."}
            return
        }
        account=owner
        run("Connecting to Google Drive"){
            val auth=try {withContext(Dispatchers.IO){Tasks.await(authorize(context,owner),45,TimeUnit.SECONDS)}}
                catch(_:Exception){throw BackupError("Couldn’t connect to Drive. Check Google Play services, your account and the network. You can also use a backup file.")}
            if(auth.hasResolution()){
                resolve(IntentSenderRequest.Builder(requireNotNull(auth.pendingIntent)).build())
            } else authorized(auth.accessToken)
        }
    }
    suspend fun authorized(token:String?){
        if(token==null)throw BackupError("Drive access wasn’t granted. You can try again or use a backup file.")
        val api=GoogleDrive(token)
        when(command){
            "connect" -> s.go(Page.BACKUP_PASSWORD)
            "backup" -> {
                working="Saving to Google Drive"
                val current=s.book
                withContext(Dispatchers.IO){uploadBook(config,account,api,current)}
                error=""
                s.notice=Notice("Backup complete")
            }
            "restore" -> {
                working="Finding your backups"
                copies=withContext(Dispatchers.IO){api.list()}
                if(s.page!=Page.RESTORE_A_BACKUP)s.go(Page.RESTORE_A_BACKUP)
            }
            "download" -> {
                val copy=checkNotNull(selected)
                working="Downloading backup"
                pendingFile=withContext(Dispatchers.IO){api.download(copy.id)}
                source=Instant.parse(copy.createdTime).toEpochMilli().stamp(s.zone)+"  ·  Google Drive"
                s.go(Page.UNLOCK_BACKUP)
            }
        }
    }
    fun write(uri:Uri?,plain:Boolean){
        if(uri==null){pendingFile=null;return}
        val bytes=pendingFile?:return
        pendingFile=null
        run("Saving file") {
            withContext(Dispatchers.IO){
                checkNotNull(context.contentResolver.openOutputStream(uri,"wt")).use {it.write(bytes)}
            }
            s.back();s.notice=Notice(if(plain)"Export saved" else "Backup file saved")
        }
    }
    fun read(uri:Uri?){
        if(uri==null)return
        run("Reading file"){
            pendingFile=withContext(Dispatchers.IO) { checkNotNull(context.contentResolver.openInputStream(uri)).readBounded() }
            source="Tasks backup file"
            s.go(Page.UNLOCK_BACKUP)
        }
    }
    fun unlock(password:CharArray){
        run("Checking backup"){
            try {
                val bytes=checkNotNull(pendingFile)
                preview=withContext(Dispatchers.Default){ Archive.open(bytes,password) }
                s.go(Page.REVIEW_RESTORE)
            }catch(_:Exception){error="The password didn’t match or the file is damaged. Nothing on this phone has changed."}
            finally {password.fill(0.toChar())}
        }
    }
    fun export(){
        val b=s.book
        run("Preparing export"){
            pendingFile=withContext(Dispatchers.Default) {
                buildJsonObject {
                    put("tasks",codec.encodeToJsonElement(b.tasks.filter { it.trash==0L }))
                    put("projects",codec.encodeToJsonElement(b.projects))
                }.toString().toByteArray()
            }
            exportAs("Tasks-${s.day}.json")
        }
    }
    fun connect(auto:Boolean,wifi:Boolean){
        val password=secret?:return
        run("Protecting your backup"){
            withContext(Dispatchers.IO){driveLock.withLock {config.connect(account,password,auto,wifi)}}
            forget()
            s.pages=s.pages.takeWhile { it!=Page.CONNECT_GOOGLE_DRIVE }
            working="Connecting to Google Drive"
            val auth=withContext(Dispatchers.IO){ Tasks.await(authorize(context,account),45,TimeUnit.SECONDS) }
            command="backup"
            if(auth.hasResolution()) resolve(IntentSenderRequest.Builder(requireNotNull(auth.pendingIntent)).build())
            else authorized(auth.accessToken)
        }
    }
}
val dataRoutes=setOf(Page.GOOGLE_DRIVE_BACKUP,Page.BACKUP_PASSWORD,Page.BACKUP_OPTIONS,Page.DATA_AND_RECOVERY,Page.LOCAL_BACKUPS,Page.VERSION_HISTORY,Page.SAVE_BACKUP_FILE,Page.EXPORT_AS_JSON,Page.RESTORE_A_BACKUP,Page.UNLOCK_BACKUP,Page.REVIEW_RESTORE,Page.CONNECT_GOOGLE_DRIVE,Page.FIND_YOUR_BACKUPS)

@Composable fun RecoveryLaunchers(s:Session){
    val r=s.recovery
    val activity=androidx.activity.compose.LocalActivity.current as MainActivity
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){
        val owner=it.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
        if(it.resultCode==Activity.RESULT_OK&&!owner.isNullOrEmpty())r.authenticate(r.command,owner)
        else r.error="Account selection cancelled. Your tasks are still on this phone."
    }
    val consent=rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()){
        if(it.resultCode==Activity.RESULT_OK)r.run("Connecting to Google Drive"){
            val result=Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(it.data)
            r.authorized(result.accessToken)
        }else r.error="Drive access wasn’t granted. You can still use Tasks offline."
    }
    val file=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){r.write(it,false)}
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){r.write(it,true)}
    val read=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){r.read(it)}
    SideEffect {
        r.chooseAccount={picker.launch(AccountManager.newChooseAccountIntent(null,null,arrayOf("com.google"),null,null,null,null))}
        r.resolve={consent.launch(it)}
        r.saveAs={file.launch(it)}
        r.exportAs={export.launch(it)}
        r.openFile={read.launch(arrayOf("*/*"))}
    }
}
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
            Txt("Your list is saved on this phone.",14,400,c.mut)}}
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
            val edits=b.versions.distinctBy { it.task.id }.mapNotNull { b.task(it.task.id) }.sortedByDescending { it.updated }
            if(edits.isEmpty()) Empty("No previous versions","Edits to your tasks will appear here.",I.ic_history)
            else Panel { edits.forEach { t -> MenuRow(t.title,I.ic_history,t.updated.stamp(s.zone)){s.target=t;s.draftKey="";s.go(Page.EARLIER_VERSIONS)} } }
        }
        Page.LOCAL_BACKUPS -> {
            Hint("These copies stay on this phone. Tasks saves the first change each day and makes a safety copy before restoring.")
            val list=remember(stamp,b){s.store.copies()}
            if(list.isEmpty())Empty("No copies yet","Your first saved task will create a local backup.",I.ic_archive)
            else Panel{
                list.forEach { f ->
                    val date=f.lastModified().stamp(s.zone)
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
                Gap();Action("Back up now",icon=I.ic_cloud_upload,enabled=!busy){r.authenticate("backup")}
                Gap(24)
                Panel {
                    MenuRow("Restore a backup",I.ic_history,"Keep the seven latest successful copies"){r.authenticate("restore")};Line(52)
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
            Gap(24);Action("Choose Google account",enabled=!busy){r.authenticate(if(page==Page.FIND_YOUR_BACKUPS)"restore" else "connect","")}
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
                        r.selected=copy;r.authenticate("download",r.account)
                    }
                }
            }
            CenterLink("Refresh"){r.authenticate("restore",r.account)}
            if(!config.configured)CenterLink("Choose another account"){r.authenticate("restore","")}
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
                s.save("Backup restored",safety=true,after={s.resetDrafts();s.home();r.forget()}){copy}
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
        Txt(a,if(label=="")13 else 16,500,c.mut,Modifier.weight(1f),center=true)
        Txt(b,if(label=="")13 else 16,600,c.action,Modifier.weight(1f),center=true)
    }
}
@Composable fun CenterLink(label:String,click:()->Unit){ Box(Modifier.fillMaxWidth(),Alignment.Center){Link(label,click=click)} }
@Composable fun Banner(title:String,body:String,icon:Int){
    Panel{
        Column(Modifier.padding(21.dp)){
            IconPic(icon,35,c.action);Gap(17)
            Txt(title,25,700);Gap(6);Txt(body,15,400,c.mut,lh=22)
        }
    }
}
@Composable private fun PasswordForm(s:Session,r:Recovery,busy:Boolean){
    val unlock=s.page==Page.UNLOCK_BACKUP
    val file=s.page==Page.SAVE_BACKUP_FILE
    val first=remember { TextFieldState() }
    val confirmation=remember { TextFieldState() }
    val password=first.text.toString()
    val again=confirmation.text.toString()
    Txt(when {unlock->r.source; file->"Save an encrypted copy";else->"Protect your backup"},24,600,modifier=Modifier.padding(6.dp))
    Hint(when {unlock->"Use the password you chose when you created this copy."
        file->"Choose Google Drive or a folder on your device in the Android file picker."
        else ->"You’ll need this password to restore from ${r.account} on another phone."})
    Gap()
    PasswordField(if(unlock)"Backup password" else "Password",first)
    if(!unlock){
        Gap();PasswordField("Confirm password",confirmation)
        if(password.length<8)Hint("Use at least 8 characters.")
        else if(again.isNotEmpty()&&password!=again)Hint("The passwords don’t match.")
        Gap();Info("Keep your password safe","Tasks can’t reset it. Save it separately from the backup.",I.ic_key)
    }
    Gap(24)
    Action(when{unlock->"Review contents";file->"Choose where to save";else->"Continue"},
        enabled=!busy && if(unlock)password!="" else password.length>=8 && password==again) {
        val secret=password.toCharArray()
        when{
            unlock->r.unlock(secret)
            file->r.run("Encrypting backup"){
                val book=s.book
                try { r.pendingFile=withContext(Dispatchers.Default){Archive.seal(book,secret)} } finally {secret.fill(0.toChar())}
                r.saveAs("Tasks-${s.day}.daylight")
            }
            else->{r.secret=secret;s.go(Page.BACKUP_OPTIONS)}
        }
    }
}

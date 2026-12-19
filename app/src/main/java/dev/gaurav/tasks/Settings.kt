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

import androidx.lifecycle.compose.LifecycleResumeEffect

@Composable fun Settings(s:Session,b:Book){
    val p=b.prefs
    val ctx=LocalContext.current
    Head(s.page.title,s::back)
    when(s.page){
        Page.SETTINGS -> {
            Section("Workspace")
            Panel {
                MenuRow("Appearance",I.ic_palette,c.world.title+" · "+p.theme){s.go(Page.APPEARANCE)};Line(52)
                MenuRow("Planning",I.ic_sliders_horizontal,"Today, time zone and rollover"){s.go(Page.PLANNING)};Line(52)
                MenuRow("Reminders",I.ic_timer,"Notifications and snooze"){s.go(Page.REMINDERS)};Line(52)
                MenuRow("Issue links",I.ic_link,"Open task IDs in your tracker"){s.go(Page.ISSUE_LINKS)}
            }
            Gap(20);Section("Your data")
            Panel{
                MenuRow("Google Calendar",I.ic_calendar_days,if(CalendarSettings(ctx).enabled)"Syncing with Google Tasks" else "Show dated tasks in Calendar"){s.go(Page.GOOGLE_CALENDAR)};Line(52)
                MenuRow("Google Drive backup",I.ic_cloud,DriveSettings(ctx).summary()){s.go(Page.GOOGLE_DRIVE_BACKUP)};Line(52)
                MenuRow("Data and recovery",I.ic_download,"Local copies, export and history"){s.go(Page.DATA_AND_RECOVERY)};Line(52)
                MenuRow("Archived projects",I.ic_archive,value=b.projects.count {it.archived}.toString()){s.go(Page.ARCHIVED_PROJECTS)}
            }
            Gap(20);Hint("Tasks for Android")
        }
        Page.APPEARANCE -> Appearance(s,b)
        Page.PLANNING -> {
            Section("Day and time")
            Panel{
                MenuRow("Open on",I.ic_calendar_week,value=p.start){s.sheet=Sheet.OPEN_ON};Line(52)
                MenuRow("Time zone",I.ic_globe,sub=s.zone.id){s.sheet=Sheet.TIME_ZONE};Line(52)
                MenuRow("Week starts on",I.ic_calendar_days,value=if(p.sunday)"Sunday" else "Monday"){s.sheet=Sheet.WEEK_STARTS_ON}
            }
            Gap(16);Section("At midnight")
            Panel {MenuRow("Carry unfinished tasks",I.ic_repeat,"Move past plans to today",switch=p.carry){s.preferences(then=s::rollover) { copy(carry=!carry) }}}
            Hint("Deadlines never move automatically. Tasks without a plan stay in All tasks unless a deadline brings them into Today.")
        }
        Page.REMINDERS -> {
            var allowed by remember {mutableStateOf(notificationsAllowed(ctx))}
            LifecycleResumeEffect(Unit){allowed=notificationsAllowed(ctx);onPauseOrDispose{}}
            Panel{
                MenuRow("Task notifications",I.ic_bell,if(allowed)"Allowed on this phone" else "Off in Android settings",
                    switch=p.notifications&&allowed){
                    if(!allowed){ if(!p.notifications)s.preferences { copy(notifications=true) };openNotificationSettings(ctx) }
                    else s.preferences { copy(notifications=!notifications) }
                }
                Line(52);MenuRow("Snooze for",I.ic_alarm_clock,value="${p.snooze} minutes"){s.sheet=Sheet.SNOOZE_FOR};Line(52)
                MenuRow("Sound and vibration",I.ic_volume_2,"Open Android settings"){openNotificationSettings(ctx)}
            }
            Gap(20);Section("Notification preview")
            Panel{
                Column(Modifier.padding(18.dp)){
                    Meta(I.ic_bell,"Tasks  ·  Now");Gap(16)
                    Txt("Water the plants",19,600);Txt("Home  ·  Today at 20:00",14,400,c.mut);Gap()
                    Txt("Done       Snooze ${p.snooze} min       Dismiss",14,600,c.action)
                }
            }
            Hint("Dismiss silences the alert. Only Done completes a task. Android may delay reminders to conserve battery.")
        }
        Page.ISSUE_LINKS -> {
            var template by rememberSaveable {mutableStateOf(p.tracker)}
            Field("Link address",template,{template=it.trim()},hint="https://tracker.example.com/{key}",keyboard=KeyboardType.Uri)
            Hint("Use {key} where the issue ID belongs. Tap a key in task details to open it in your browser.")
            val valid=validTracker(template)
            if(template!=""&&!valid)Hint("Enter an HTTPS link containing {key}.")
            if(valid){Section("Preview");Panel {MenuRow("APP-1234",I.ic_external_link,template.replace("{key}","APP-1234"))}}
            Gap(20);Action("Save address",enabled=valid||template==""){s.preferences(then=s::back) { copy(tracker=template) }}
        }
        else -> error("Unexpected settings page")
    }
}
internal val scaleOptions=mapOf("Device default" to 1f,"Medium" to 1.12f,"Large" to 1.25f,"Extra large" to 1.45f)
@Composable fun SettingsSheet(s:Session,b:Book){
    val p=b.prefs
    when(s.sheet){
        Sheet.TEXT_SIZE -> Choices(scaleOptions.keys.toList(),scaleOptions.entries.find { it.value==p.scale }?.key?:"Device default"){
            s.preferences { copy(scale=scaleOptions.getValue(it)) }
        }
        Sheet.OPEN_ON -> Choices(Page.starts.map { it.title },Page.start(p.start).title){ label ->
            val key = Page.starts.first { it.title == label }.startId!!
            s.preferences { copy(start=key) }
        }
        Sheet.WEEK_STARTS_ON -> Choices(listOf("Monday","Sunday"),if(p.sunday)"Sunday" else "Monday"){s.preferences { copy(sunday=it=="Sunday") }}
        Sheet.SNOOZE_FOR -> Choices(listOf(5,10,15,30,60).map { "$it minutes" },"${p.snooze} minutes"){
            s.preferences { copy(snooze=it.substringBefore(" ").toInt()) }
        }
        Sheet.TIME_ZONE -> {
            var q by rememberSaveable {mutableStateOf("")}
            Field("Search cities",q,{q=it})
            Link("Use device time zone"){s.preferences { copy(zone="") }}
            val zones=remember(q){ZoneId.getAvailableZoneIds().filter {it.replace('_',' ').contains(q,true)}.sorted()}
            if(zones.isEmpty())Hint("No matches")
            else Choices(zones.take(35),p.zone){s.preferences { copy(zone=it) }}
            if(zones.size>35)Hint("Type a city to narrow the list.")
        }
        else -> error("Unexpected settings sheet")
    }
}

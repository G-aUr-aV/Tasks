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

fun Session.preferences(p:Preferences,then:()->Unit={}) {
    save(after={sheet="";then()}) { it.copy(prefs=p) }
}
val settingsPages=setOf("Settings","Appearance","Planning","Reminders","Issue links")
@Composable fun Settings(s:Session,b:Book){
    val p=b.prefs
    val ctx=LocalContext.current
    if(s.page=="Google Calendar") { CalendarScreen(s,b);return }
    if(s.page !in settingsPages) { DataPages(s,b);return }
    Head(s.page,s::back)
    when(s.page){
        "Settings" -> {
            Section("Workspace")
            Panel {
                MenuRow("Appearance",I.ic_sun,p.theme+" theme, text and motion"){s.go("Appearance")};Line(52)
                MenuRow("Planning",I.ic_calendar_week,"Today, time zone and rollover"){s.go("Planning")};Line(52)
                MenuRow("Reminders",I.ic_bell,"Notifications and snooze"){s.go("Reminders")};Line(52)
                MenuRow("Issue links",I.ic_link,"Open task IDs in your tracker"){s.go("Issue links")}
            }
            Gap(20);Section("Your data")
            Panel{
                MenuRow("Google Calendar",I.ic_calendar_days,if(CalendarSettings(ctx).enabled)"Syncing with Google Tasks" else "Show dated tasks in Calendar"){s.go("Google Calendar")};Line(52)
                MenuRow("Google Drive backup",I.ic_cloud,DriveSettings(ctx).summary()){s.go("Google Drive backup")};Line(52)
                MenuRow("Data and recovery",I.ic_download,"Local copies, export and history"){s.go("Data and recovery")};Line(52)
                MenuRow("Archived projects",I.ic_archive,value=b.projects.count {it.archived}.toString()){s.go("Archived projects")}
            }
            Gap(20);Hint("Tasks for Android")
        }
        "Appearance" -> {
            Section("Theme")
            Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
                listOf("System","Light","Dark").forEachIndexed { i,theme ->
                    val active=p.theme==theme
                    val col=if(i==2)Color.White else rgb(0x18142F)
                    val shape=RoundedCornerShape(18.dp)
                    Column(Modifier.weight(1f).clip(shape).sky(if(i==0)6.0 else 9.0,i==2)
                        .border(if(active)2.dp else 1.dp,if(active)c.action else col.copy(.14f),shape)
                        .semantics { selected=active }.clickable {s.preferences(p.copy(theme=theme))}
                        .padding(horizontal=if(compact)8.dp else 13.dp,vertical=15.dp)){
                        IconPic(listOf(I.ic_monitor_smartphone,I.ic_sun,I.ic_moon)[i],23,col)
                        Gap(13)
                        Row(Modifier.fillMaxWidth().background(Color.White.copy(if(i==2).12f else .75f),RoundedCornerShape(10.dp))
                            .padding(horizontal=9.dp,vertical=13.dp),verticalAlignment=Alignment.CenterVertically){
                            Box(Modifier.size(10.dp).border(1.5.dp,if(i==2)rgb(0x78CBA1)else rgb(0x318455),CircleShape))
                            Space()
                            Column { Box(Modifier.fillMaxWidth(.8f).height(4.dp).background(col.copy(.7f),CircleShape))
                                Gap(7);Box(Modifier.fillMaxWidth(.58f).height(4.dp).background(col.copy(.35f),CircleShape)) }
                        }
                        Gap(18)
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Txt(theme,if(compact)13 else 15,600,col,Modifier.weight(1f))
                            if(active&&!compact)IconPic(I.ic_circle_check,20,col)
                        }
                    }
                }
            }
            Gap(20);Section("Preview")
            Panel {
                Row(Modifier.padding(18.dp)){
                    Box(Modifier.padding(top=3.dp).size(22.dp).border(1.6.dp,c.projects[1],CircleShape)); Space(12)
                    Column {
                        Txt("Draft the hero copy for the landing page",19,500,lh=25)
                        Gap(8);Row(verticalAlignment=Alignment.CenterVertically){Dot(c.projects[1]);Space(7);Txt("Website relaunch",14,400,c.mut)}
                    }
                }
            }
            Gap(24)
            Panel{
                MenuRow("Text size",I.ic_type,value=scaleOptions.entries.firstOrNull{it.value==p.scale}?.key?:"Device default"){s.sheet="Text size"};Line(52)
                MenuRow("Reduce motion",I.ic_wind,"Instant progress changes",switch=p.reduced){s.preferences(p.copy(reduced=!p.reduced))}
            }
            Hint("The sky follows the time of day. With reduced motion, progress changes instantly.")
            Gap(20);Action("View Today",soft=true){s.home()}
        }
        "Planning" -> {
            Section("Day and time")
            Panel{
                MenuRow("Open on",I.ic_calendar_week,value=p.start){s.sheet="Open on"};Line(52)
                MenuRow("Time zone",I.ic_globe,sub=s.zone.id){s.sheet="Time zone"};Line(52)
                MenuRow("Week starts on",I.ic_calendar_days,value=if(p.sunday)"Sunday" else "Monday"){s.sheet="Week starts on"}
            }
            Gap(16);Section("At midnight")
            Panel {MenuRow("Carry unfinished tasks",I.ic_repeat,"Move past plans to today",switch=p.carry){s.preferences(p.copy(carry=!p.carry)){s.rollover()}}}
            Hint("Deadlines never move automatically. Tasks without a plan stay in All tasks unless a deadline brings them into Today.")
        }
        "Reminders" -> {
            var allowed by remember {mutableStateOf(notificationsAllowed(ctx))}
            LifecycleResumeEffect(Unit){allowed=notificationsAllowed(ctx);onPauseOrDispose{}}
            Panel{
                MenuRow("Task notifications",I.ic_bell,if(allowed)"Allowed on this phone" else "Off in Android settings",
                    switch=p.notifications&&allowed){
                    if(!allowed){ if(!p.notifications)s.preferences(p.copy(notifications=true));openNotificationSettings(ctx) }
                    else s.preferences(p.copy(notifications=!p.notifications))
                }
                Line(52);MenuRow("Snooze for",I.ic_alarm_clock,value="${p.snooze} minutes"){s.sheet="Snooze for"};Line(52)
                MenuRow("Sound and vibration",I.ic_volume_2,"Open Android settings"){openNotificationSettings(ctx)}
            }
            Gap(20);Section("Notification preview")
            Panel(high=true){
                Column(Modifier.padding(18.dp)){
                    Meta(I.ic_bell,"Tasks  ·  Now");Gap(16)
                    Txt("Water the plants",19,600);Txt("Home  ·  Today at 20:00",14,400,c.mut);Gap()
                    Txt("Done       Snooze ${p.snooze} min       Dismiss",14,600,c.action)
                }
            }
            Hint("Dismiss silences the alert. Only Done completes a task. Android may delay reminders to conserve battery.")
        }
        "Issue links" -> {
            var template by rememberSaveable {mutableStateOf(p.tracker)}
            Field("Link address",template,{template=it.trim()},hint="https://tracker.example.com/{key}",keyboard=KeyboardType.Uri)
            Hint("Use {key} where the issue ID belongs. Tap a key in task details to open it in your browser.")
            val valid=validTracker(template)
            if(template!=""&&!valid)Hint("Enter an HTTPS link containing {key}.")
            if(valid){Section("Preview");Panel {MenuRow("APP-1234",I.ic_external_link,template.replace("{key}","APP-1234"))}}
            Gap(20);Action("Save address",enabled=valid||template==""){s.preferences(p.copy(tracker=template)){s.back()}}
        }
    }
}
private val scaleOptions=mapOf("Device default" to 1f,"Medium" to 1.12f,"Large" to 1.25f,"Extra large" to 1.45f)
@Composable fun SettingsSheet(s:Session,b:Book){
    val p=b.prefs
    when(s.sheet){
        "Text size" -> Choices(scaleOptions.keys.toList(),scaleOptions.entries.find { it.value==p.scale }?.key?:"Device default"){
            s.preferences(p.copy(scale=scaleOptions.getValue(it)))
        }
        "Open on" -> Choices(tabs+"All tasks",p.start){s.preferences(p.copy(start=it))}
        "Week starts on" -> Choices(listOf("Monday","Sunday"),if(p.sunday)"Sunday" else "Monday"){s.preferences(p.copy(sunday=it=="Sunday"))}
        "Snooze for" -> Choices(listOf(5,10,15,30,60).map { "$it minutes" },"${p.snooze} minutes"){
            s.preferences(p.copy(snooze=it.substringBefore(" ").toInt()))
        }
        "Time zone" -> {
            var q by rememberSaveable {mutableStateOf("")}
            Field("Search cities",q,{q=it})
            Link("Use device time zone"){s.preferences(p.copy(zone=""))}
            val zones=remember(q){ZoneId.getAvailableZoneIds().filter {it.replace('_',' ').contains(q,true)}.sorted()}
            if(zones.isEmpty())Hint("No matches")
            else Choices(zones.take(35),p.zone){s.preferences(p.copy(zone=it))}
            if(zones.size>35)Hint("Type a city to narrow the list.")
        }
    }
}

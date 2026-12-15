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

val Geist = FontFamily(Font(R.font.geist400),Font(R.font.geist500,FontWeight.Medium),
    Font(R.font.geist600,FontWeight.SemiBold), Font(R.font.geist700,FontWeight.Bold))
val gradient = Brush.linearGradient(listOf(Color(0xFFEF89B9),Color(0xFF9577FF)))
fun rgb(n: Int) = Color(n or 0xff000000.toInt())
class Palette(val dark: Boolean) {
    private fun choose(light: Int, night: Int) = rgb(if (dark) night else light)
    val ink=choose(0x191C2B,0xF4F3FF)
    val mut=choose(0x545970,0xB6B8D1)
    val line=choose(0xDEDDE9,0x39364E)
    val glass=choose(0xffffff,0x201F37)
    val sheet=choose(0xFAF9FF,0x222238)
    val strong=choose(0xffffff,0x34314F)
    val action=choose(0x5340AF,0xC6BBFF)
    val accent=choose(0x833887,0xFFA6D0)
    val btn=choose(0x5F48C7,0xBEB1FF)
    val on=choose(0xffffff,0x251750)
    val soft=choose(0xEDE8FF,0x41375C)
    val success=choose(0x146646,0x84E5B8)
    val warn=choose(0xA44027,0xFFAFA6)
    val danger=choose(0xB32742,0xFFACAB)
    val projects=listOf(choose(0xBA6D08,0xF3AF4E),choose(0x248755,0x6AD49A),choose(0x83851D,0xD5DB6A),
        choose(0xC64577,0xFF89B3),choose(0x7C53C9,0xB7A1FC),choose(0x3269B1,0x77C6F2))
}
val LocalPalette = staticCompositionLocalOf { Palette(false) }
val c: Palette @Composable get()=LocalPalette.current
val compact: Boolean @Composable get()=LocalWindowInfo.current.containerSize.width < with(LocalDensity.current) { 360.dp.roundToPx() } || LocalDensity.current.fontScale > 1.22f

private val hours = listOf(0.0,6.0,9.0,13.0,17.5,19.5,22.0,24.0)
private val lightSky = listOf(
    listOf(0xE9E6F7,0xF3F1FB,0xA8B6EE,0xC9C2F2,0xE4DCF6),
    listOf(0xF9EDEB,0xF6F2F9,0xC2C9FF,0xFFA1B9,0xFFCE8D),
    listOf(0xE6EFFF,0xF3F6FC,0x93CCFF,0xFFE0A0,0xF9ECD6),
    listOf(0xF6F9FD,0xEEF4FB,0xA6D1FF,0xCFE9FF,0xE8F3FF),
    listOf(0xFFF4E8,0xFBEFE6,0xFFAD9C,0xFFC785,0xFFE1C0),
    listOf(0xEFE9F8,0xEBE7F5,0xA598FA,0xEC95BE,0xFFCEB6),
    listOf(0xE9E6F7,0xF3F1FB,0xA8B6EE,0xC9C2F2,0xE4DCF6))
private val darkSky = listOf(
    listOf(0x0B0D1B,0x0A0B14,0x332C82,0x492451,0x524064),
    listOf(0x151325,0x0E0E18,0x46306C,0x873F60,0x633747),
    listOf(0x0F1422,0x0B0E18,0x175A89,0x805523,0x473568),
    listOf(0x0D1424,0x0A0F1B,0x154C83,0x1D3F7A,0x13406A),
    listOf(0x16110F,0x0E0C0B,0x7A273F,0x804335,0x533139),
    listOf(0x151125,0x0D0B17,0x443689,0x702750,0x592C36),
    listOf(0x0B0D1B,0x0A0B14,0x332C82,0x492451,0x524064))

fun Modifier.sky(hour: Double, dark: Boolean) = drawWithCache {
    val list = if (dark) darkSky else lightSky
    val i = hours.indexOfLast { hour>=it }.coerceIn(0,6)
    val f = ((hour-hours[i])/(hours[i+1]-hours[i])).toFloat()
    val colors = list[i].mapIndexed { index, value ->
        lerp(rgb(value),rgb(list[(i+1)%7][index]),f)
    }
    val base=Brush.verticalGradient(colors.take(2))
    val w=size.width
    val h=size.height
    fun bloom(n:Int,x:Float,y:Float,r:Float,a:Float)=Brush.radialGradient(
        0f to colors[n].copy(alpha=a), .42f to colors[n].copy(alpha=a*.72f), 1f to colors[n].copy(alpha=0f),
        center=Offset(x*w,y*h),radius=r*w)
    val left=bloom(2,-.035f,.06f,.7f,if(dark) .58f else .8f)
    val right=bloom(3,.94f,-.02f,.62f,if(dark) .5f else .65f)
    val bottom=bloom(4,.62f,1.06f,.65f,if(dark) .3f else .62f)
    onDrawBehind { drawRect(base); drawRect(left); drawRect(right); drawRect(bottom) }
}

@Composable fun style(z:Int=16,w:Int=500,color:Color=c.ink,lh:Int=(z*1.37).toInt()) = TextStyle(
    fontFamily=Geist, fontWeight=FontWeight(w), fontSize=z.sp, lineHeight=lh.sp, color=color,
    letterSpacing=when { z>29 -> -1.4; z>19 -> -.65; z>=15 -> -.22; else -> 0.0 }.sp,
    platformStyle=PlatformTextStyle(includeFontPadding=false))
@Composable fun Txt(s:String,z:Int,w:Int,modifier:Modifier=Modifier,
    lh:Int=(z*1.37).toInt(),lines:Int=Int.MAX_VALUE,center:Boolean=false,strike:Boolean=false) =
    Txt(s,z,w,c.ink,modifier,lh,lines,center,strike)
@Composable fun Txt(s:String,z:Int,w:Int,color:Color,modifier:Modifier=Modifier,
    lh:Int=(z*1.37).toInt(),lines:Int=Int.MAX_VALUE,center:Boolean=false,strike:Boolean=false) {
    Text(s,modifier,style=style(z,w,color,lh),maxLines=lines,overflow=TextOverflow.Ellipsis,
        textAlign=if(center) TextAlign.Center else TextAlign.Start,
        textDecoration=if(strike) TextDecoration.LineThrough else null)
}
@Composable fun IconPic(icon:Int,size:Int=22,color:Color=c.mut,label:String?=null) =
    Icon(painterResource(icon),label,Modifier.size(size.dp),tint=color)
@Composable fun Hit(icon:Int,label:String,color:Color=c.mut,click:()->Unit) {
    Box(Modifier.size(48.dp).clip(CircleShape).clickable(role=Role.Button,onClick=click),
        contentAlignment=Alignment.Center) { IconPic(icon,22,color,label) }
}
@Composable fun Gap(h:Int=16) = Spacer(Modifier.height(h.dp))
@Composable fun Space(w:Int=8) = Spacer(Modifier.width(w.dp))
@Composable fun Line(left:Int=16) = HorizontalDivider(Modifier.padding(start=left.dp,end=16.dp),color=c.line)
@Composable fun Panel(modifier:Modifier=Modifier,high:Boolean=false,focus:Boolean=false,r:Int=21,body:@Composable ColumnScope.()->Unit) {
    val shape=RoundedCornerShape(r.dp)
    val edge=if (focus) c.action else Color.White.copy(alpha=if(c.dark) .105f else .88f)
    Column(modifier.fillMaxWidth().shadow(if(high) 10.dp else 7.dp,shape,
        ambientColor=rgb(0x554582).copy(.28f),spotColor=rgb(0x584D77).copy(.25f))
        .background(c.glass.copy(alpha=if(high) .91f else .71f)).border(if(focus) 1.5.dp else 1.dp,edge,shape),content=body)
}
@Composable fun Action(label:String,soft:Boolean=false,icon:Int?=null,
    enabled:Boolean=true,danger:Boolean=false,sun:Boolean=false,click:()->Unit) =
    Action(label,Modifier.fillMaxWidth(),soft,icon,enabled,danger,sun,click)
@Composable fun Action(label:String, modifier:Modifier,soft:Boolean=false,icon:Int?=null,
    enabled:Boolean=true,danger:Boolean=false,sun:Boolean=false,click:()->Unit) {
    val bg=when { !enabled -> c.mut.copy(.1f); danger -> c.danger; soft -> c.soft; else -> c.btn }
    val fg=when { !enabled -> c.mut; sun -> rgb(0x231435); soft -> c.action; else -> c.on }
    Row(modifier.heightIn(min=48.dp).clip(RoundedCornerShape(16.dp))
        .then(if(sun&&enabled) Modifier.background(gradient) else Modifier.background(bg))
        .clickable(enabled=enabled,role=Role.Button,onClick=click).padding(horizontal=16.dp,vertical=10.dp),
        horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically) {
        if (icon!=null) { IconPic(icon,20,fg); Space() }
        Txt(label,15,600,fg,center=true)
    }
}
@Composable fun Link(label:String,color:Color=c.action,click:()->Unit) {
    Box(Modifier.heightIn(min=48.dp).clip(RoundedCornerShape(10.dp)).clickable(role=Role.Button,onClick=click)
        .padding(horizontal=6.dp),contentAlignment=Alignment.Center) { Txt(label,14,600,color) }
}
@Composable fun Chip(label:String,icon:Int?=null,on:Boolean=false,click:()->Unit) {
    val shape=RoundedCornerShape(11.dp)
    Box(Modifier.heightIn(min=48.dp).clickable(role=Role.Button,onClick=click),contentAlignment=Alignment.Center){
        Row(Modifier.widthIn(max=240.dp).heightIn(min=34.dp).background(if(on)c.soft else c.strong.copy(.72f),shape)
            .border(1.dp,(if(on)c.action else c.mut).copy(.22f),shape).padding(horizontal=10.dp,vertical=6.dp),
            verticalAlignment=Alignment.CenterVertically) {
            if(icon!=null){ IconPic(icon,18,if(on)c.action else c.mut);Space(4) }
            Txt(label,13,500,if(on)c.action else c.ink,lines=1)
        }
    }
}
@Composable fun Section(title:String,action:String?=null,click:()->Unit={}) {
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically) {
        Txt(title,14,600,c.mut,Modifier.weight(1f).padding(start=6.dp))
        if(action!=null) Link(action,click=click)
    }
}
@Composable fun MenuRow(title:String,icon:Int?=null,sub:String="",value:String="",dot:Color?=null,
    danger:Boolean=false,switch:Boolean?=null,click:(()->Unit)?=null) {
    Row(Modifier.fillMaxWidth().heightIn(min=if(sub.isEmpty())56.dp else 70.dp)
        .then(if(click!=null) Modifier.clickable(role=Role.Button,onClick=click) else Modifier)
        .padding(horizontal=16.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically) {
        if(dot!=null) { Box(Modifier.size(22.dp),Alignment.Center){ Dot(dot,12) };Space(14) }
        else if(icon!=null) { IconPic(icon,22,if(danger)c.danger else c.action);Space(14) }
        Column(Modifier.weight(1f)) {
            Txt(title,16,500,if(danger)c.danger else c.ink)
            if(sub.isNotBlank()) { Gap(3); Txt(sub,13,400,c.mut,lh=19) }
        }
        if(value.isNotEmpty()) { Space();Txt(value,14,500,c.mut,Modifier.widthIn(max=115.dp)) }
        if(switch!=null) Switch(switch,null)
        else if(click!=null){ Space(4);IconPic(I.ic_chevron_right,18) }
    }
}
@Composable fun Dot(color:Color,size:Int=9) = Box(Modifier.size(size.dp).background(color,CircleShape))
@Composable fun Info(title:String,body:String,icon:Int=I.ic_alert_triangle,warning:Boolean=true) {
    val color=if(warning)c.warn else c.action
    Row(Modifier.fillMaxWidth().background(color.copy(.09f),RoundedCornerShape(18.dp)).padding(16.dp)){
        IconPic(icon,22,color);Space(12)
        Column { Txt(title,16,600,color);Gap(4);Txt(body,14,400,c.ink,lh=21) }
    }
}
@Composable fun Empty(title:String,body:String,icon:Int=I.ic_sun,action:String?=null,click:()->Unit={}) {
    Column(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=28.dp),horizontalAlignment=Alignment.CenterHorizontally){
        Box(Modifier.size(166.dp,104.dp).background(Brush.radialGradient(
            listOf(c.accent.copy(.14f),rgb(0xA998FA).copy(.26f),Color.Transparent))),Alignment.Center){
            IconPic(icon,52,c.accent)
        }
        Gap(10);Txt(title,24,600,center=true);Gap(11);Txt(body,15,400,c.mut,lh=22,center=true)
        if(action!=null){Gap(22);Action(action,Modifier.widthIn(min=224.dp),true,click=click)}
    }
}
@Composable fun Head(title:String,back:(()->Unit)?=null,end:@Composable RowScope.()->Unit={}) {
    Row(Modifier.fillMaxWidth().heightIn(min=if(back!=null) 72.dp else 83.dp).padding(bottom=12.dp),
        verticalAlignment=Alignment.CenterVertically) {
        if (back!=null) Hit(I.ic_arrow_left,"Back",c.ink,back)
        Txt(title,if(back==null)37 else 23,700,c.ink,Modifier.padding(start=3.dp).weight(1f),lh=if(back==null)45 else 31)
        end()
    }
}
@Composable fun DayHead(day:LocalDate,done:Int,total:Int,reduced:Boolean) {
    val f=done.toFloat()/total.coerceAtLeast(1)
    val progress by animateFloatAsState(f,if(reduced)snap() else tween(510),label="Sun")
    val small=compact
    Row(Modifier.fillMaxWidth().heightIn(min=94.dp).padding(start=4.dp,bottom=8.dp),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Txt(day.label(if (small)"EEE d MMM" else "EEEE d MMMM"),13,500,c.mut)
            Txt("Today",37,700,lh=45)
            if(small)Txt("$done of $total done",14,500,c.mut)
        }
        val dark=c.dark
        if(!small) Box(Modifier.size(148.dp,76.dp).padding(horizontal=6.dp).clearAndSetSemantics {
            contentDescription="$done of $total done"; liveRegion=LiveRegionMode.Polite
        }) {
            Canvas(Modifier.fillMaxSize()) {
                val s=size.width/236
                val origin=Offset(118*s,112*s)
                val start=Offset(18*s,12*s)
                val diameter=Size(200*s,200*s)
                val trace=rgb(if(dark)0x726885 else 0xAEA2BD)
                drawLine(trace.copy(.6f),Offset(0f,112*s),Offset(size.width,112*s),1.dp.toPx())
                drawArc(trace,180f,180f,false,start,diameter,style=Stroke(s*2))
                drawArc(rgb(if(dark)0xD6ACFF else 0x9575F4),180f,180*progress,false,start,diameter,style=Stroke(4*s))
                val angle=progress*Math.PI
                val center=origin-Offset(kotlin.math.cos(angle).toFloat(),kotlin.math.sin(angle).toFloat())*100f*s
                drawCircle(Brush.radialGradient(listOf(rgb(0xDE60A3).copy(.6f),Color.Transparent),center,15.dp.toPx()),15.dp.toPx(),center)
                drawCircle(Color.White,5.dp.toPx(),center)
            }
            Column(Modifier.align(Alignment.BottomCenter).padding(bottom=15.dp),horizontalAlignment=Alignment.CenterHorizontally){
                Txt("$done",20,700,lh=23);Txt("of $total done",10,500,c.mut,lh=12)
            }
        }
    }
}


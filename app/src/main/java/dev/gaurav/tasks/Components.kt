package dev.gaurav.tasks

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.dp
import dev.gaurav.tasks.R.drawable as I

@Composable
fun Txt(
    s: String,
    z: Int,
    w: Int,
    modifier: Modifier = Modifier,
    lh: Int = (z * 1.37).toInt(),
    lines: Int = Int.MAX_VALUE,
    center: Boolean = false,
    strike: Boolean = false,
) = Txt(s, z, w, c.ink, modifier, lh, lines, center, strike)

@Composable
fun Txt(
    s: String,
    z: Int,
    w: Int,
    color: Color,
    modifier: Modifier = Modifier,
    lh: Int = (z * 1.37).toInt(),
    lines: Int = Int.MAX_VALUE,
    center: Boolean = false,
    strike: Boolean = false,
) {
    Text(
        s,
        modifier,
        style = style(z, w, color, lh),
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
        textAlign = if (center) TextAlign.Center else TextAlign.Start,
        textDecoration = if (strike) TextDecoration.LineThrough else null,
    )
}

@Composable
fun IconPic(icon: Int, size: Int = 22, color: Color = c.muted, label: String? = null) =
    Icon(painterResource(icon), label, Modifier.size(size.dp), tint = color)

@Composable
fun Hit(icon: Int, label: String, color: Color = c.muted, click: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = click),
        contentAlignment = Alignment.Center,
    ) {
        IconPic(icon, 22, color, label)
    }
}

@Composable fun Gap(h: Int = 16) = Spacer(Modifier.height(h.dp))

@Composable fun Space(w: Int = 8) = Spacer(Modifier.width(w.dp))

@Composable
fun Line(left: Int = 16) =
    HorizontalDivider(Modifier.padding(start = left.dp, end = 16.dp), color = c.line)

@Composable
fun Panel(
    modifier: Modifier = Modifier,
    focus: Boolean = false,
    r: Int = 18,
    body: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(r.dp)
    val edge = if (focus) Modifier.border(1.5.dp, c.action, shape) else Modifier
    Column(modifier.fillMaxWidth().clip(shape).background(c.panel).then(edge), content = body)
}

@Composable
fun Action(
    label: String,
    soft: Boolean = false,
    icon: Int? = null,
    enabled: Boolean = true,
    danger: Boolean = false,
    click: () -> Unit,
) = Action(label, Modifier.fillMaxWidth(), soft, icon, enabled, danger, click)

@Composable
fun Action(
    label: String,
    modifier: Modifier,
    soft: Boolean = false,
    icon: Int? = null,
    enabled: Boolean = true,
    danger: Boolean = false,
    click: () -> Unit,
) {
    val bg =
        when {
            !enabled -> c.strong
            danger -> c.danger
            soft -> c.soft
            else -> c.primary
        }
    val fg =
        when {
            !enabled -> c.muted
            danger -> c.onDanger
            soft -> c.action
            else -> c.onPrimary
        }
    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .clickable(enabled = enabled, role = Role.Button, onClick = click)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            IconPic(icon, 20, fg)
            Space()
        }
        Txt(label, 15, 600, fg, center = true)
    }
}

@Composable
fun Link(label: String, color: Color = c.action, click: () -> Unit) {
    Box(
        Modifier.sizeIn(minHeight = 48.dp, minWidth = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = click)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Txt(label, 14, 600, color)
    }
}

@Composable
fun Chip(label: String, icon: Int? = null, on: Boolean = false, click: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier.sizeIn(minHeight = 48.dp, minWidth = 48.dp)
            .clickable(role = Role.Button, onClick = click),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.widthIn(max = 240.dp)
                .heightIn(min = 34.dp)
                .background(if (on) c.soft else c.strong, shape)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                IconPic(icon, 18, if (on) c.action else c.muted)
                Space(4)
            }
            Txt(label, 13, 500, if (on) c.action else c.ink, lines = 1)
        }
    }
}

@Composable
fun Section(title: String, action: String? = null, click: () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(
            title,
            16,
            600,
            c.ink,
            Modifier.weight(1f).padding(start = 4.dp).semantics { heading() },
        )
        if (action != null) Link(action, click = click)
    }
}

@Composable
fun MenuRow(
    title: String,
    icon: Int? = null,
    sub: String = "",
    value: String = "",
    dot: Color? = null,
    danger: Boolean = false,
    switch: Boolean? = null,
    iconColor: Color? = null,
    selectedChoice: Boolean? = null,
    click: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = if (sub.isEmpty()) 60.dp else 74.dp)
            .then(
                if (click != null && selectedChoice != null) {
                    Modifier.selectable(selectedChoice, role = Role.RadioButton, onClick = click)
                } else if (click != null)
                    Modifier.semantics {
                            if (switch != null)
                                toggleableState = androidx.compose.ui.state.ToggleableState(switch)
                        }
                        .clickable(
                            role = if (switch != null) Role.Switch else Role.Button,
                            onClick = click,
                        )
                else Modifier
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot != null) {
            Box(Modifier.size(22.dp), Alignment.Center) { Dot(dot, 12) }
            Space(14)
        } else if (icon != null) {
            IconPic(icon, 22, iconColor ?: if (danger) c.danger else c.action)
            Space(14)
        }
        Column(Modifier.weight(1f)) {
            Txt(title, 16, 600, if (danger) c.danger else c.ink)
            if (sub.isNotBlank()) {
                Gap(3)
                Txt(sub, 13, 400, c.muted, lh = 19)
            }
            if (value.isNotEmpty() && (compact && value.length > 3 || value.length > 16)) {
                Gap(3)
                Txt(value, 14, 500, c.muted)
            }
        }
        if (value.isNotEmpty() && (!compact || value.length <= 3) && value.length <= 16) {
            Space()
            Txt(value, 14, 500, c.muted, Modifier.widthIn(max = 115.dp))
        }
        if (selectedChoice != null) {
            Space(4)
            if (selectedChoice) IconPic(I.ic_check, 22, c.action) else Spacer(Modifier.size(22.dp))
        } else if (switch != null) Switch(switch, null)
        else if (click != null) {
            Space(4)
            IconPic(I.ic_chevron_right, 18)
        }
    }
}

@Composable
fun Dot(color: Color, size: Int = 9) = Box(Modifier.size(size.dp).background(color, CircleShape))

@Composable
fun Info(title: String, body: String, icon: Int = I.ic_alert_triangle, warning: Boolean = true) {
    val color = if (warning) c.warning else c.action
    Row(
        Modifier.fillMaxWidth()
            .background(color.copy(.09f), RoundedCornerShape(18.dp))
            .padding(16.dp)
    ) {
        IconPic(icon, 22, color)
        Space(12)
        Column {
            Txt(title, 16, 600, color)
            Gap(4)
            Txt(body, 14, 400, c.ink, lh = 21)
        }
    }
}

@Composable
fun Empty(
    title: String,
    body: String,
    icon: Int = I.ic_sun,
    action: String? = null,
    click: () -> Unit = {},
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(88.dp).background(c.soft, CircleShape), Alignment.Center) {
            IconPic(icon, 38, c.action)
        }
        Gap(10)
        Txt(title, 24, 600, center = true)
        Gap(11)
        Txt(body, 15, 400, c.muted, lh = 22, center = true)
        if (action != null) {
            Gap(22)
            Action(action, Modifier.widthIn(min = 224.dp), true, click = click)
        }
    }
}

@Composable
fun Head(title: String, back: (() -> Unit)? = null, end: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = if (back != null) 72.dp else 83.dp)
            .padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (back != null) Hit(I.ic_arrow_left, "Back", c.ink, back)
        Txt(
            title,
            if (back == null) 37 else 23,
            700,
            c.ink,
            Modifier.padding(start = 3.dp).weight(1f).semantics { heading() },
            lh = if (back == null) 45 else 31,
        )
        end()
    }
}

@Composable
fun ProgressRail(fraction: Float, color: Color) {
    Box(
        Modifier.fillMaxWidth()
            .height(5.dp)
            .progressSemantics(fraction)
            .background(c.line, CircleShape)
    ) {
        Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(color, CircleShape))
    }
}

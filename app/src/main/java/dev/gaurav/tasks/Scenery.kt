package dev.gaurav.tasks

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.gaurav.tasks.R.drawable as I
import java.time.LocalDate
import kotlin.math.*

// Reserve enough space for a wide date and a normal count. Longer counts and
// accessibility text extend the scrim without tinting the rest of the painting.
internal fun labelSpace(scale: Float, digits: Int = 4): Dp =
    ((150f + 10f * (digits - 4).coerceAtLeast(0)) * scale.coerceAtLeast(1f)).dp

@Composable
fun Panorama(palette: Palette, modifier: Modifier = Modifier, textWidth: Dp = 0.dp) {
    val base = palette.base
    val shade =
        if (textWidth > 0.dp) {
            val edge = with(LocalDensity.current) { textWidth.toPx() }
            Brush.horizontalGradient(
                0f to base.copy(if (palette.dark) .72f else .87f),
                .35f to base.copy(if (palette.dark) .52f else .65f),
                1f to base.copy(0f),
                startX = edge,
                endX = edge * 1.5f,
            )
        } else {
            Brush.horizontalGradient(
                0f to base.copy(alpha = if (palette.dark) .48f else .65f),
                .32f to base.copy(alpha = .36f),
                .58f to base.copy(0f),
            )
        }
    Box(modifier.background(base)) {
        SceneImage(palette.art, Modifier.matchParentSize())
        Box(
            Modifier.matchParentSize()
                .background(
                    Brush.verticalGradient(0f to base.copy(0f), .66f to base.copy(0f), 1f to base)
                )
                .background(shade)
        )
    }
}

@Composable
fun DayHead(
    day: LocalDate,
    done: Int,
    total: Int,
    prefs: Preferences,
    onPlan: () -> Unit,
    onProgress: () -> Unit,
    onAppearance: (() -> Unit)? = null,
) {
    val palette = c
    val textScale = LocalDensity.current.fontScale
    val reduced = prefs.reduced
    // Reserve clear space for large type instead of painting it across the subject.
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val tight = maxWidth < 360.dp || textScale > 1.2f
        val window = LocalWindowInfo.current.containerSize
        val landscape = window.height < with(LocalDensity.current) { 470.dp.roundToPx() }
        val insetArt = landscape && maxWidth >= 490.dp && textScale <= 1.18f
        val scenery = prefs.scenery && textScale <= 1.45f && (!landscape || insetArt)
        val height =
            if (scenery && !landscape) (maxWidth / SCENE_ASPECT).coerceIn(156.dp, 258.dp)
            else 108.dp
        val short = !scenery || tight || landscape
        val progress = remember(day) { Animatable(1f) }
        var lastDone by remember(day) { mutableIntStateOf(done) }
        var lastArt by remember(day) { mutableIntStateOf(palette.art) }
        LaunchedEffect(day, done, reduced, scenery, palette.art) {
            val celebrate = (done > lastDone || palette.art != lastArt) && scenery && !reduced
            lastDone = done
            lastArt = palette.art
            if (celebrate) {
                progress.snapTo(0f)
                progress.animateTo(1f, tween(1140, easing = FastOutSlowInEasing))
            } else progress.snapTo(1f)
        }
        Box(Modifier.fillMaxWidth().heightIn(min = height)) {
            if (scenery) {
                if (insetArt) {
                    Box(Modifier.align(Alignment.CenterEnd).size(226.dp, 108.dp)) {
                        Panorama(palette, Modifier.matchParentSize())
                        Box(
                            Modifier.matchParentSize()
                                .background(
                                    Brush.horizontalGradient(
                                        0f to palette.base,
                                        .3f to Color.Transparent,
                                    )
                                )
                        )
                    }
                } else
                    Panorama(
                        palette,
                        Modifier.matchParentSize(),
                        labelSpace(textScale, done.toString().length + total.toString().length),
                    )
                if (!reduced) SceneEffect(palette, Modifier.matchParentSize()) { progress.value }
            }
            Column(
                Modifier.padding(start = if (tight) 16.dp else 22.dp, end = 12.dp)
                    .align(Alignment.CenterStart)
            ) {
                if ((!scenery || landscape) && textScale < 1.4f) {
                    Row(
                        Modifier.fillMaxWidth()
                            .padding(end = if (scenery && insetArt) 205.dp else 52.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Txt(
                            "Today",
                            32,
                            700,
                            modifier = Modifier.weight(1f).semantics { heading() },
                        )
                        ProgressLabel(done, total, onProgress)
                    }
                    DayLink(day, onPlan)
                } else {
                    Txt(
                        "Today",
                        if (short) 32 else 44,
                        700,
                        modifier = Modifier.semantics { heading() },
                        lh = if (short) 39 else 52,
                    )
                    DayLink(day, onPlan)
                    Column(
                        Modifier.clip(RoundedCornerShape(10.dp))
                            .heightIn(min = 48.dp)
                            .clickable(
                                role = Role.Button,
                                onClickLabel = "Review progress",
                                onClick = onProgress,
                            )
                            .padding(bottom = if (total == 0) 16.dp else 0.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        ProgressText(done, total)
                        if (!short && total > 0) Constellation(done, total, reduced)
                    }
                }
            }
            if (onAppearance != null) {
                Box(
                    Modifier.align(Alignment.TopEnd)
                        .padding(top = 10.dp, end = 12.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onAppearance),
                    Alignment.Center,
                ) {
                    Box(
                        Modifier.size(40.dp).background(c.base.copy(.84f), CircleShape),
                        Alignment.Center,
                    ) {
                        IconPic(I.ic_palette, 21, c.ink, "Appearance")
                    }
                }
            }
        }
    }
}

@Composable
private fun DayLink(day: LocalDate, onClick: () -> Unit) {
    Row(
        Modifier.heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClickLabel = "Open planner", onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.padding(bottom = if (compact) 4.dp else 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Txt(day.label("EEE, d MMM"), 16, 600)
            Space(5)
            IconPic(I.ic_chevron_down, 16, c.ink)
        }
    }
}

@Composable
private fun ProgressLabel(done: Int, total: Int, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick),
        Alignment.Center,
    ) {
        ProgressText(done, total)
    }
}

@Composable
private fun ProgressText(done: Int, total: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (total == 0) {
            IconPic(I.ic_chart_no_axes_column, 17, c.primary)
            Space(6)
        }
        Txt(
            if (total == 0) "My week" else "$done of $total done",
            15,
            600,
            c.primary,
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            lh = 22,
        )
        Space(3)
        IconPic(I.ic_chevron_right, 16, c.primary)
    }
}

// On long lists use the same bounded path, advancing a fraction of a segment per task.
@Composable
private fun Constellation(done: Int, total: Int, reduced: Boolean) {
    val palette = c
    val fraction by
        animateFloatAsState(
            done.toFloat() / total,
            if (reduced) snap() else tween(440, easing = FastOutSlowInEasing),
            label = "Completed fraction",
        )
    Canvas(Modifier.size(156.dp, 32.dp)) { drawConstellation(palette, fraction, total) }
}

internal fun DrawScope.drawConstellation(palette: Palette, fraction: Float, total: Int) {
    val count = total.coerceIn(6, 10)
    val levels = floatArrayOf(14f, 11f, 16f, 12f, 8f, 11f, 6f, 10f, 6f, 3f)
    val points =
        List(count) { i ->
            val t = i / (count - 1f)
            Offset(4.dp.toPx() + 147.dp.toPx() * t, (6f + levels[(t * 9).roundToInt()]).dp.toPx())
        }
    val pos =
        if (total in 6..10) (fraction * count - 1f).coerceAtLeast(0f) else fraction * (count - 1)
    val tail = pos.toInt().coerceAtMost(count - 2)
    val head = androidx.compose.ui.geometry.lerp(points[tail], points[tail + 1], pos - tail)
    points.zipWithNext().forEachIndexed { i, (a, b) ->
        drawLine(palette.ink.copy(.50f), a, b, 1.2.dp.toPx())
        if (i <= tail && fraction > 0f)
            drawLine(palette.primary, a, if (i < tail) b else head, 1.8.dp.toPx())
    }
    points.forEachIndexed { i, p ->
        if (i < pos) drawCircle(palette.primary, 3.5.dp.toPx(), p)
        else drawCircle(palette.muted, 2.2.dp.toPx(), p)
    }
    if (fraction > 0f) star(head, 9.dp.toPx(), palette.primary)
}

private fun DrawScope.star(p: Offset, r: Float, color: Color) {
    drawPath(
        Path().apply {
            moveTo(p.x, p.y - r)
            quadraticTo(p.x + r * .15f, p.y - r * .15f, p.x + r, p.y)
            quadraticTo(p.x + r * .15f, p.y + r * .15f, p.x, p.y + r)
            quadraticTo(p.x - r * .15f, p.y + r * .15f, p.x - r, p.y)
            quadraticTo(p.x - r * .15f, p.y - r * .15f, p.x, p.y - r)
            close()
        },
        color,
    )
}

@Composable
private fun SceneEffect(palette: Palette, modifier: Modifier, phase: () -> Float) {
    Canvas(modifier) {
        val t = phase()
        if (t >= 1f) return@Canvas
        // A single finite burst, driven by progress. Nothing runs while the list is idle.
        val effect = palette.world.scene.effect
        repeat(16) { n ->
            val f = (t * 1.38f - n * .025f).coerceIn(0f, 1f)
            if (f == 0f || f == 1f) return@repeat
            val intensity = sin(f * PI.toFloat())
            val x = size.width * (.46f + ((n * 7) % 16) * .032f + sin(n + 6f * f) * .024f)
            val y = size.height * (.84f - f * (.48f + n % 5 * .065f))
            val r = (3 + n % 5).dp.toPx() * intensity
            val color = palette.primary.copy(alpha = intensity)
            when (effect) {
                Effect.STARS ->
                    star(
                        Offset(
                            size.width * (.46f + .45f * f + sin(n * 4f) * .06f),
                            size.height * (.71f - .43f * intensity + cos(n * 7f) * .14f),
                        ),
                        r,
                        color,
                    )
                Effect.SNOW -> {
                    val point = Offset(x, size.height - y)
                    drawCircle(Color.White.copy(intensity), r * .48f, point)
                    if (n % 4 == 0) star(point, r * 1.4f, Color.White.copy(intensity))
                }
                Effect.BUBBLES -> {
                    val point = Offset(x, y)
                    drawCircle(
                        Color.White.copy(.9f * intensity),
                        r,
                        point,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(1.2.dp.toPx()),
                    )
                    drawCircle(
                        Color.White.copy(intensity),
                        r * .18f,
                        point - Offset(r * .34f, r * .34f),
                    )
                }
                Effect.FIREFLIES,
                Effect.EMBERS -> {
                    val point = Offset(x, y + sin(n + 7 * f) * size.height * .05f)
                    drawCircle(color.copy(.3f * intensity), r * 1.5f, point)
                    drawCircle(Color.White.copy(intensity), r * .44f, point)
                }
                Effect.PETALS -> {
                    val point = Offset(x, size.height - y)
                    rotate(degrees = n * 20f + 230f * f, pivot = point) {
                        drawOval(
                            color,
                            point - Offset(r, r * .5f),
                            androidx.compose.ui.geometry.Size(2 * r, r),
                        )
                    }
                }
            }
        }
    }
}

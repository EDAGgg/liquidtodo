package com.liquidtodo.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

fun niceTop(v: Int): Int {
    if (v <= 4) return 4
    val step = when { v <= 10 -> 2; v <= 20 -> 5; v <= 50 -> 10; v <= 100 -> 20; else -> 50 }
    return ((v + step - 1) / step) * step
}

@Composable
fun TimelineChart(buckets: List<Bucket>, sections: List<Section>, line: Boolean, modifier: Modifier = Modifier) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(buckets, line) {
        anim.snapTo(0f)
        anim.animateTo(1f, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessVeryLow))
    }
    val colors = sections.associate { it.id to Color(it.color) }
    Canvas(modifier.fillMaxWidth().height(200.dp)) {
        val d = density
        val left = 30f * d
        val bottom = 24f * d
        val top = 8f * d
        val right = 4f * d
        val pw = size.width - left - right
        val ph = size.height - top - bottom
        val maxV = niceTop(buckets.maxOfOrNull { it.total } ?: 0)
        val av = anim.value.coerceIn(0f, 1.08f)
        val paint = android.graphics.Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.argb(170, 255, 255, 255)
            textSize = 10f * d
        }
        for (i in 0..4) {
            val y = top + ph - ph * i / 4f
            drawLine(Color.White.copy(alpha = .12f), Offset(left, y), Offset(size.width - right, y), 1f)
            paint.textAlign = android.graphics.Paint.Align.RIGHT
            drawContext.canvas.nativeCanvas.drawText("${maxV * i / 4}", left - 6f * d, y + 3f * d, paint)
        }
        val n = buckets.size
        if (n == 0) return@Canvas
        val slot = pw / n
        val k = (n + 6) / 7
        paint.textAlign = android.graphics.Paint.Align.CENTER
        buckets.forEachIndexed { i, b ->
            if (i % k == 0) drawContext.canvas.nativeCanvas.drawText(b.label, left + slot * i + slot / 2f, size.height - 6f * d, paint)
        }
        if (!line) {
            val bw = minOf(slot * .66f, 30f * d)
            buckets.forEachIndexed { i, b ->
                val x = left + slot * i + (slot - bw) / 2f
                val totalH = ph * b.total / maxV * av
                if (totalH > 0.5f) {
                    val path = Path().apply {
                        addRoundRect(RoundRect(x, top + ph - totalH, x + bw, top + ph, CornerRadius(bw / 3f, bw / 3f)))
                    }
                    clipPath(path) {
                        var y = top + ph
                        sections.forEach { s ->
                            val c = b.by[s.id] ?: 0
                            if (c > 0) {
                                val h = ph * c / maxV * av
                                drawRect(colors[s.id] ?: Color.White, Offset(x, y - h), Size(bw, h))
                                y -= h
                            }
                        }
                    }
                }
            }
        } else {
            val pts = buckets.mapIndexed { i, b -> Offset(left + slot * i + slot / 2f, top + ph - ph * b.total / maxV * av) }
            if (pts.size >= 2) {
                val ln = Path().apply {
                    moveTo(pts[0].x, pts[0].y)
                    for (i in 1 until pts.size) {
                        val p0 = pts[i - 1]
                        val p1 = pts[i]
                        val mx = (p0.x + p1.x) / 2f
                        cubicTo(mx, p0.y, mx, p1.y, p1.x, p1.y)
                    }
                }
                val fill = Path().apply {
                    addPath(ln)
                    lineTo(pts.last().x, top + ph)
                    lineTo(pts.first().x, top + ph)
                    close()
                }
                drawPath(fill, Brush.verticalGradient(listOf(Color(0xFF60A5FA).copy(alpha = .5f), Color.Transparent), startY = top, endY = top + ph))
                drawPath(ln, Color.White, style = Stroke(3f * d, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            pts.forEach { drawCircle(Color.White, 3.5f * d, it) }
        }
    }
}

@Composable
fun Donut(parts: List<Pair<Color, Int>>, center: String, modifier: Modifier = Modifier) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(parts) {
        anim.snapTo(0f)
        anim.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessVeryLow))
    }
    val total = parts.sumOf { it.second }
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = size.minDimension * .18f
            val tl = Offset(sw / 2, sw / 2)
            val sz = Size(size.width - sw, size.height - sw)
            if (total == 0) {
                drawArc(Color.White.copy(alpha = .12f), 0f, 360f, false, tl, sz, style = Stroke(sw))
            } else {
                var start = -90f
                parts.forEach { (c, v) ->
                    val sweep = 360f * v / total
                    drawArc(c, start + 1.5f, (sweep - 3f).coerceAtLeast(0.5f) * anim.value.coerceAtMost(1.05f), false, tl, sz, style = Stroke(sw))
                    start += sweep
                }
            }
        }
        Text(center, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
    }
}

@Composable
fun Heatmap(heat: List<Pair<LocalDate, Int>>, accent: Color) {
    if (heat.isEmpty()) return
    val maxV = maxOf(1, heat.maxOf { it.second })
    val offset = heat.first().first.dayOfWeek.value - 1
    val cols = (offset + heat.size + 6) / 7
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = if (cols > 30) 2.dp else 3.dp
        val cell = minOf((maxWidth - gap * (cols - 1)) / cols, 26.dp)
        Canvas(Modifier.size(cell * cols + gap * (cols - 1), cell * 7 + gap * 6)) {
            val c = cell.toPx()
            val g = gap.toPx()
            heat.forEachIndexed { i, (_, v) ->
                val idx = i + offset
                val col = idx / 7
                val row = idx % 7
                val lvl = v / maxV.toFloat()
                val color = if (v == 0) Color.White.copy(alpha = .08f) else accent.copy(alpha = .30f + .70f * lvl)
                drawRoundRect(color, Offset(col * (c + g), row * (c + g)), Size(c, c), CornerRadius(c * .28f, c * .28f))
            }
        }
    }
}

@Composable
fun MiniBars(values: List<Int>, labels: List<String>, color: Color) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(values) {
        anim.snapTo(0f)
        anim.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
    }
    val mx = maxOf(1, values.maxOrNull() ?: 1)
    Canvas(Modifier.fillMaxWidth().height(110.dp)) {
        val d = density
        val n = values.size
        val slot = size.width / n
        val bw = slot * .5f
        val ph = size.height - 18f * d
        val paint = android.graphics.Paint().apply {
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = 10f * d
            this.color = android.graphics.Color.argb(170, 255, 255, 255)
        }
        values.forEachIndexed { i, v ->
            val h = ph * v / mx * anim.value.coerceAtMost(1.05f)
            val x = slot * i + (slot - bw) / 2f
            drawRoundRect(color.copy(alpha = .25f), Offset(x, 0f), Size(bw, ph), CornerRadius(bw / 3f))
            drawRoundRect(color, Offset(x, ph - h), Size(bw, h), CornerRadius(bw / 3f))
            drawContext.canvas.nativeCanvas.drawText(labels[i], slot * i + slot / 2f, size.height - 3f * d, paint)
        }
    }
}

package com.liquidtodo.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min

// ---------- Config per-widget ----------

data class WTheme(val name: String, val tint: Int, val dark: Boolean)

val WTHEMES = listOf(
    WTheme("Cristallo", 0xFFFFFFFF.toInt(), false),
    WTheme("Ghiaccio", 0xFF8FD3FF.toInt(), false),
    WTheme("Tramonto", 0xFFFF8A5B.toInt(), false),
    WTheme("Menta", 0xFF5EEAD4.toInt(), false),
    WTheme("Rosa", 0xFFFF7EB6.toInt(), false),
    WTheme("Viola", 0xFFA78BFA.toInt(), false),
    WTheme("Notte", 0xFF0B1020.toInt(), true),
    WTheme("Grafite", 0xFF2A2F3A.toInt(), true)
)

data class WCfg(
    val theme: Int = 0,
    val opacity: Float = .35f,
    val radius: Int = 28,
    val textScale: Float = 1f,
    val textMode: Int = 0, // 0 auto, 1 chiaro, 2 scuro
    val sections: Set<String> = emptySet(),
    val showDone: Boolean = true,
    val showRepeat: Boolean = true,
    val showHeader: Boolean = true
) {
    fun lightText(): Boolean = when (textMode) {
        1 -> true
        2 -> false
        else -> WTHEMES[theme.coerceIn(0, WTHEMES.lastIndex)].dark || opacity < .55f
    }
}

object WidgetPrefs {
    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("widgets", Context.MODE_PRIVATE)

    fun get(ctx: Context, id: Int): WCfg {
        val s = sp(ctx).getString("w$id", null) ?: return WCfg()
        return try {
            val o = JSONObject(s)
            WCfg(
                o.optInt("theme", 0), o.optDouble("opacity", .35).toFloat(), o.optInt("radius", 28),
                o.optDouble("ts", 1.0).toFloat(), o.optInt("tm", 0),
                o.optJSONArray("sec")?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } ?: emptySet(),
                o.optBoolean("done", true), o.optBoolean("rep", true), o.optBoolean("hdr", true)
            )
        } catch (e: Exception) { WCfg() }
    }

    fun put(ctx: Context, id: Int, c: WCfg) {
        val o = JSONObject().put("theme", c.theme).put("opacity", c.opacity.toDouble()).put("radius", c.radius)
            .put("ts", c.textScale.toDouble()).put("tm", c.textMode)
            .put("sec", JSONArray(c.sections.toList()))
            .put("done", c.showDone).put("rep", c.showRepeat).put("hdr", c.showHeader)
        sp(ctx).edit().putString("w$id", o.toString()).apply()
    }
}

// ---------- Vetro liquido (bitmap) ----------

object GlassRenderer {
    private fun al(color: Int, a: Float): Int = (color and 0x00FFFFFF) or ((a.coerceIn(0f, 1f) * 255).toInt() shl 24)

    fun render(wDp: Float, hDp: Float, cfg: WCfg): Bitmap {
        val maxDim = max(wDp, hDp).coerceAtLeast(1f)
        val s = (560f / maxDim).coerceIn(0.5f, 3f)
        val w = (wDp * s).toInt().coerceAtLeast(8)
        val h = (hDp * s).toInt().coerceAtLeast(8)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val wf = w.toFloat()
        val hf = h.toFloat()
        val stroke = 1.6f * s
        val body = RectF(stroke / 2, stroke / 2, wf - stroke / 2, hf - stroke / 2)
        val r = min(cfg.radius * s, min(wf, hf) / 2f - stroke)
        val tint = WTHEMES[cfg.theme.coerceIn(0, WTHEMES.lastIndex)].tint
        val a = 0.05f + 0.75f * cfg.opacity
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        p.style = Paint.Style.FILL
        p.shader = LinearGradient(0f, 0f, 0f, hf, al(tint, a * 1.25f), al(tint, a * 0.8f), Shader.TileMode.CLAMP)
        c.drawRoundRect(body, r, r, p)

        p.shader = LinearGradient(
            0f, 0f, wf * .75f, hf * .75f,
            intArrayOf(al(-1, .30f), al(-1, .05f), al(-1, 0f)), floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP
        )
        c.drawRoundRect(body, r, r, p)

        p.style = Paint.Style.STROKE
        p.strokeWidth = stroke
        p.shader = LinearGradient(
            0f, 0f, wf, hf,
            intArrayOf(al(-1, .85f), al(-1, .10f), al(-1, .45f)), floatArrayOf(0f, .5f, 1f), Shader.TileMode.CLAMP
        )
        c.drawRoundRect(body, r, r, p)

        p.shader = null
        p.strokeWidth = stroke * .6f
        p.color = al(-1, .10f)
        val inner = RectF(body.left + stroke * 1.4f, body.top + stroke * 1.4f, body.right - stroke * 1.4f, body.bottom - stroke * 1.4f)
        c.drawRoundRect(inner, max(r - stroke * 1.4f, 2f), max(r - stroke * 1.4f, 2f), p)
        return bmp
    }
}

// ---------- Widget Glance ----------

val TaskKey = ActionParameters.Key<String>("taskId")

class ToggleCb : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[TaskKey] ?: return
        Store.reload(context)
        Store.toggle(context, id, LocalDate.now())
        TodoWidget().updateAll(context)
    }
}

class TodoWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val wid = GlanceAppWidgetManager(context).getAppWidgetId(id)
        Store.reload(context)
        val cfg = WidgetPrefs.get(context, wid)
        val data = Store.state.value
        provideContent { WidgetBody(cfg, data) }
    }
}

class WidgetList : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = TodoWidget() }
class WidgetMini : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = TodoWidget() }
class WidgetSmall : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = TodoWidget() }
class WidgetWide : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = TodoWidget() }
class WidgetBig : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = TodoWidget() }

private sealed class WRow {
    data class H(val name: String, val icon: String, val color: Color, val done: Int, val total: Int) : WRow()
    data class T(val r: TRow) : WRow()
}

@Composable
fun WidgetBody(cfg: WCfg, d: Data) {
    val size = LocalSize.current
    val today = LocalDate.now()
    val groups = buildToday(d, today, false).filter { cfg.sections.isEmpty() || it.first.id in cfg.sections }
    val allRows = groups.flatMap { it.second }
    val total = allRows.size
    val done = allRows.count { it.done }
    val frac = if (total == 0) 0f else done / total.toFloat()
    val pct = (frac * 100).toInt()
    val fg = if (cfg.lightText()) Color.White else Color(0xFF111827)
    val dim = fg.copy(alpha = .62f)
    val ts = cfg.textScale
    val bmp = remember(size, cfg) { GlassRenderer.render(size.width.value, size.height.value, cfg) }

    val rows = mutableListOf<WRow>()
    groups.forEach { (s, list) ->
        val shown = if (cfg.showDone) list else list.filter { !it.done }
        if (shown.isNotEmpty()) {
            rows.add(WRow.H(s.name, s.icon, Color(s.color), list.count { it.done }, list.size))
            shown.forEach { rows.add(WRow.T(it)) }
        }
    }
    val firstPending = allRows.firstOrNull { !it.done }
    val open = actionStartActivity(Intent(LocalContext.current, MainActivity::class.java))
    val tiny = size.height < 96.dp || size.width < 120.dp

    Box(GlanceModifier.fillMaxSize()) {
        Image(ImageProvider(bmp), null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        if (tiny) {
            if (size.width >= 150.dp && size.height < 96.dp) {
                Row(
                    GlanceModifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(GlanceModifier.clickable(open).padding(end = 8.dp)) {
                        Text("$pct%", style = TextStyle(color = ColorProvider(fg), fontSize = (18 * ts).sp, fontWeight = FontWeight.Bold))
                        Text("$done/$total", style = TextStyle(color = ColorProvider(dim), fontSize = (10 * ts).sp))
                    }
                    if (firstPending != null) {
                        Box(GlanceModifier.defaultWeight()) { TaskItem(firstPending, cfg, fg, dim) }
                    } else {
                        Text("Tutto fatto ✨", style = TextStyle(color = ColorProvider(fg), fontSize = (13 * ts).sp))
                    }
                }
            } else {
                Column(
                    GlanceModifier.fillMaxSize().padding(6.dp).clickable(open),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("$pct%", style = TextStyle(color = ColorProvider(fg), fontSize = (20 * ts).sp, fontWeight = FontWeight.Bold))
                    Text("$done/$total", style = TextStyle(color = ColorProvider(dim), fontSize = (11 * ts).sp))
                }
            }
        } else {
            Column(GlanceModifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp)) {
                if (cfg.showHeader) {
                    Row(GlanceModifier.fillMaxWidth().clickable(open), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (size.width > 200.dp) "Oggi · ${DAYS_SHORT[today.dayOfWeek.value - 1]} ${today.dayOfMonth} ${MONTHS[today.monthValue - 1]}" else "Oggi",
                            style = TextStyle(color = ColorProvider(fg), fontSize = (15 * ts).sp, fontWeight = FontWeight.Bold),
                            modifier = GlanceModifier.defaultWeight(), maxLines = 1
                        )
                        Text("$done/$total · $pct%", style = TextStyle(color = ColorProvider(dim), fontSize = (11 * ts).sp))
                    }
                    Spacer(GlanceModifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = frac,
                        modifier = GlanceModifier.fillMaxWidth().height(4.dp),
                        color = ColorProvider(fg.copy(alpha = .9f)),
                        backgroundColor = ColorProvider(fg.copy(alpha = .2f))
                    )
                    Spacer(GlanceModifier.height(2.dp))
                }
                if (rows.isEmpty()) {
                    Text("Niente da fare 🎉", modifier = GlanceModifier.padding(top = 8.dp), style = TextStyle(color = ColorProvider(fg), fontSize = (13 * ts).sp))
                } else {
                    LazyColumn(GlanceModifier.fillMaxSize()) {
                        items(rows) { row ->
                            when (row) {
                                is WRow.H -> Row(
                                    GlanceModifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(GlanceModifier.size(8.dp).cornerRadius(4.dp).background(ColorProvider(row.color))) {}
                                    Spacer(GlanceModifier.width(6.dp))
                                    Text(
                                        row.name.uppercase(), maxLines = 1, modifier = GlanceModifier.defaultWeight(),
                                        style = TextStyle(color = ColorProvider(dim), fontSize = (10 * ts).sp, fontWeight = FontWeight.Bold)
                                    )
                                    Text("${row.done}/${row.total}", style = TextStyle(color = ColorProvider(dim), fontSize = (10 * ts).sp))
                                }
                                is WRow.T -> TaskItem(row.r, cfg, fg, dim)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskItem(r: TRow, cfg: WCfg, fg: Color, dim: Color) {
    val col = Color(r.section.color)
    val ts = cfg.textScale
    Row(
        GlanceModifier.fillMaxWidth().padding(vertical = 3.dp)
            .clickable(actionRunCallback<ToggleCb>(actionParametersOf(TaskKey to r.task.id))),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            GlanceModifier.size((24 * ts).dp).cornerRadius((12 * ts).dp)
                .background(ColorProvider(if (r.done) col.copy(alpha = .95f) else col.copy(alpha = .30f))),
            contentAlignment = Alignment.Center
        ) {
            Text(if (r.done) "✓" else "", style = TextStyle(color = ColorProvider(Color.White), fontSize = (14 * ts).sp, fontWeight = FontWeight.Bold))
        }
        Spacer(GlanceModifier.width(8.dp))
        Box(
            GlanceModifier.size((24 * ts).dp).cornerRadius((8 * ts).dp).background(ColorProvider(col.copy(alpha = .32f))),
            contentAlignment = Alignment.Center
        ) {
            Text(r.section.icon, style = TextStyle(color = ColorProvider(fg), fontSize = (13 * ts).sp))
        }
        Spacer(GlanceModifier.width(8.dp))
        Column(GlanceModifier.defaultWeight()) {
            Text(
                r.task.title, maxLines = 1,
                style = TextStyle(
                    color = ColorProvider(if (r.done) dim else fg), fontSize = (13 * ts).sp, fontWeight = FontWeight.Medium,
                    textDecoration = if (r.done) TextDecoration.LineThrough else TextDecoration.None
                )
            )
            if (cfg.showRepeat) {
                val sub = r.task.subtitle(r.progress)
                if (sub.isNotEmpty()) Text(sub, maxLines = 1, style = TextStyle(color = ColorProvider(dim), fontSize = (10 * ts).sp))
            }
        }
    }
}

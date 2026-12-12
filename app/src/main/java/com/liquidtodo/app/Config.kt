@file:OptIn(ExperimentalLayoutApi::class)

package com.liquidtodo.app

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

class WidgetConfigActivity : ComponentActivity() {
    private val scope = MainScope()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setResult(Activity.RESULT_CANCELED)
        val wid = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (wid == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        Store.init(this)
        val start = WidgetPrefs.get(this, wid)
        setContent {
            ConfigScreen(start) { cfg ->
                WidgetPrefs.put(this, wid, cfg)
                scope.launch {
                    try { TodoWidget().updateAll(applicationContext) } catch (_: Exception) {}
                    setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid))
                    finish()
                }
            }
        }
    }
}

@Composable
fun ConfigScreen(init: WCfg, onSave: (WCfg) -> Unit) {
    val d by Store.state.collectAsState()
    var cfg by remember { mutableStateOf(init) }
    val sp = Arrangement.spacedBy(8.dp)
    val sliderColors = SliderDefaults.colors(
        thumbColor = Color.White, activeTrackColor = Color.White.copy(alpha = .85f), inactiveTrackColor = Color.White.copy(alpha = .25f)
    )
    MaterialTheme(colorScheme = darkColorScheme()) {
        LiquidBackground(APP_THEMES[d.themeIdx.coerceIn(0, APP_THEMES.lastIndex)]) {
            Column(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                    .verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Personalizza widget", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)

                Box(
                    Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(24.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFFFF9A8B), Color(0xFF6A82FB), Color(0xFF38EF7D)))),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = remember(cfg) { GlassRenderer.render(300f, 150f, cfg).asImageBitmap() }
                    Image(bmp, null, Modifier.width(300.dp).height(150.dp))
                    val fg = if (cfg.lightText()) Color.White else Color(0xFF111827)
                    Column(Modifier.width(300.dp).padding(16.dp)) {
                        Text("Oggi · 2/4 · 50%", color = fg, fontWeight = FontWeight.Bold, fontSize = (15 * cfg.textScale).sp)
                        Text("🏋️ Allenamento", color = fg, fontSize = (13 * cfg.textScale).sp, modifier = Modifier.padding(top = 8.dp))
                        if (cfg.showRepeat) Text("↻ ogni martedì · ⏰ 18:00", color = fg.copy(alpha = .65f), fontSize = (10 * cfg.textScale).sp)
                        Text("💧 Bere acqua", color = fg.copy(alpha = .6f), fontSize = (13 * cfg.textScale).sp, modifier = Modifier.padding(top = 6.dp))
                    }
                }

                Lbl("TEMA VETRO")
                FlowRow(horizontalArrangement = sp, verticalArrangement = sp) {
                    WTHEMES.forEachIndexed { i, t -> GChip(t.name, cfg.theme == i, Color(t.tint)) { cfg = cfg.copy(theme = i) } }
                }
                Lbl("OPACITÀ DEL VETRO (${(cfg.opacity * 100).toInt()}%)")
                Slider(cfg.opacity, { cfg = cfg.copy(opacity = it) }, valueRange = 0f..1f, colors = sliderColors)
                Lbl("ANGOLI ARROTONDATI (${cfg.radius} dp)")
                Slider(cfg.radius.toFloat(), { cfg = cfg.copy(radius = it.toInt()) }, valueRange = 8f..48f, colors = sliderColors)
                Lbl("DIMENSIONE TESTO (${(cfg.textScale * 100).toInt()}%)")
                Slider(cfg.textScale, { cfg = cfg.copy(textScale = it) }, valueRange = 0.8f..1.4f, colors = sliderColors)

                Lbl("COLORE TESTO")
                Row(horizontalArrangement = sp) {
                    GChip("Auto", cfg.textMode == 0) { cfg = cfg.copy(textMode = 0) }
                    GChip("Chiaro", cfg.textMode == 1) { cfg = cfg.copy(textMode = 1) }
                    GChip("Scuro", cfg.textMode == 2) { cfg = cfg.copy(textMode = 2) }
                }

                Lbl("SEZIONI MOSTRATE")
                FlowRow(horizontalArrangement = sp, verticalArrangement = sp) {
                    GChip("Tutte", cfg.sections.isEmpty()) { cfg = cfg.copy(sections = emptySet()) }
                    d.sections.forEach { s ->
                        GChip("${s.icon} ${s.name}", s.id in cfg.sections, Color(s.color)) {
                            cfg = cfg.copy(sections = if (s.id in cfg.sections) cfg.sections - s.id else cfg.sections + s.id)
                        }
                    }
                }

                SwitchRow("Mostra intestazione e progresso", cfg.showHeader) { cfg = cfg.copy(showHeader = it) }
                SwitchRow("Mostra ricorrenza (↻ ogni martedì…)", cfg.showRepeat) { cfg = cfg.copy(showRepeat = it) }
                SwitchRow("Mostra le attività già fatte", cfg.showDone) { cfg = cfg.copy(showDone = it) }

                GButton("Salva widget", Modifier.fillMaxWidth()) { onSave(cfg) }
                Text(
                    "Per cambiare la dimensione, tieni premuto il widget e trascina i bordi. Per riaprire queste impostazioni, tieni premuto e scegli Personalizza.",
                    color = Color.White.copy(alpha = .6f), fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(checked = value, onCheckedChange = onChange)
    }
}

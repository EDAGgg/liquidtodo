@file:OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.liquidtodo.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.util.UUID

@Composable
fun App() {
    val ctx = LocalContext.current
    val d by Store.state.collectAsState()
    val theme = APP_THEMES[d.themeIdx.coerceIn(0, APP_THEMES.lastIndex)]
    var tab by remember { mutableIntStateOf(0) }
    var taskDlg by remember { mutableStateOf<Task?>(null) }
    var newTask by remember { mutableStateOf(false) }
    var secDlg by remember { mutableStateOf<Section?>(null) }
    var newSec by remember { mutableStateOf(false) }
    var themeDlg by remember { mutableStateOf(false) }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) perm.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    MaterialTheme(colorScheme = darkColorScheme()) {
        LiquidBackground(theme) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                Box(Modifier.weight(1f)) {
                    Crossfade(targetState = tab, label = "tab") { t ->
                        when (t) {
                            0 -> TodayScreen(d, onEdit = { taskDlg = it }, onTheme = { themeDlg = true })
                            1 -> SectionsScreen(d, onEdit = { secDlg = it })
                            else -> StatsScreen(d)
                        }
                    }
                    if (tab < 2) {
                        Box(
                            Modifier.align(Alignment.BottomEnd).padding(18.dp).size(60.dp)
                                .bouncyClick { if (tab == 0) newTask = true else newSec = true }
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(Color(0xDD60A5FA), Color(0xDDA78BFA))))
                                .border(1.2.dp, Color.White.copy(alpha = .7f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) { Text("+", fontSize = 32.sp, color = Color.White) }
                    }
                }
                BottomBar(tab) { tab = it }
            }

            if (newTask || taskDlg != null) {
                TaskEditor(
                    initial = taskDlg, sections = d.sections,
                    onSave = { Store.upsertTask(ctx, it); newTask = false; taskDlg = null },
                    onDelete = { Store.deleteTask(ctx, it.id); newTask = false; taskDlg = null },
                    onDismiss = { newTask = false; taskDlg = null }
                )
            }
            if (newSec || secDlg != null) {
                SectionEditor(
                    initial = secDlg, canDelete = d.sections.size > 1,
                    onSave = { Store.upsertSection(ctx, it); newSec = false; secDlg = null },
                    onDelete = { Store.deleteSection(ctx, it.id); newSec = false; secDlg = null },
                    onDismiss = { newSec = false; secDlg = null }
                )
            }
            if (themeDlg) {
                DialogCard({ themeDlg = false }) {
                    Text("Tema dell'app", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        APP_THEMES.forEachIndexed { i, t ->
                            GChip(t.name, d.themeIdx == i, t.blobs[0]) { Store.setTheme(ctx, i) }
                        }
                    }
                    GButton("Chiudi", Modifier.fillMaxWidth()) { themeDlg = false }
                }
            }
        }
    }
}

private fun Modifier.clip(CircleShape): Modifier = this.then(Modifier.graphicsLayer { clip = true; shape = CircleShape })

@Composable
fun BottomBar(tab: Int, onTab: (Int) -> Unit) {
    val items = listOf("✅" to "Oggi", "🗂️" to "Sezioni", "📊" to "Statistiche")
    Glass(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).navigationBarsPadding(), radius = 30.dp) {
        Row(Modifier.fillMaxWidth().padding(6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            items.forEachIndexed { i, (ic, label) ->
                val sel = tab == i
                val bg by animateColorAsState(if (sel) Color.White.copy(alpha = .26f) else Color.Transparent, label = "nb")
                val sc by animateFloatAsState(if (sel) 1.06f else 1f, spring(Spring.DampingRatioHighBouncy), label = "ns")
                Column(
                    Modifier.weight(1f).graphicsLayer { scaleX = sc; scaleY = sc }
                        .clip(RoundedCornerShape(22.dp)).background(bg).bouncyClick { onTab(i) }.padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(ic, fontSize = 20.sp)
                    Text(label, fontSize = 11.sp, color = Color.White)
                }
            }
        }
    }
}

@Composable
fun TodayScreen(d: Data, onEdit: (Task) -> Unit, onTheme: () -> Unit) {
    val ctx = LocalContext.current
    val today = LocalDate.now()
    var all by remember { mutableStateOf(false) }
    val groups = buildToday(d, today, all)
    val todayRows = buildToday(d, today, false).flatMap { it.second }
    val total = todayRows.size
    val doneN = todayRows.count { it.done }
    val frac = if (total == 0) 0f else doneN / total.toFloat()
    val place = spring<IntOffset>(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "head") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "${DAYS_LONG[today.dayOfWeek.value - 1]} ${today.dayOfMonth} ${MONTHS[today.monthValue - 1]}",
                        color = Color.White.copy(alpha = .7f), fontSize = 14.sp
                    )
                    Text("Oggi", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                    Text("$doneN di $total completate", color = Color.White.copy(alpha = .8f), fontSize = 13.sp)
                }
                Ring(frac, 84.dp, "${(frac * 100).toInt()}%")
                Spacer(Modifier.width(10.dp))
                Box(Modifier.bouncyClick(onTheme)) { IconChip("🎨", Color.White, 44.dp) }
            }
        }
        item(key = "filter") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GChip("Oggi", !all) { all = false }
                GChip("Tutte le attività", all) { all = true }
            }
        }
        if (!Reminders.canExact(ctx)) {
            item(key = "exact") {
                Glass(Modifier.fillMaxWidth().clickable {
                    if (Build.VERSION.SDK_INT >= 31) ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).setData(android.net.Uri.parse("package:" + ctx.packageName)))
                }, radius = 18.dp) {
                    Text("⏰ Tocca per attivare i promemoria precisi", Modifier.padding(12.dp), color = Color.White, fontSize = 13.sp)
                }
            }
        }
        if (groups.isEmpty()) {
            item(key = "empty") {
                Glass(Modifier.fillMaxWidth()) {
                    Text("Niente da fare oggi ✨\nTocca + per aggiungere un'attività.", Modifier.padding(20.dp), color = Color.White)
                }
            }
        }
        groups.forEach { (s, rows) ->
            item(key = "h:" + s.id) {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconChip(s.icon, Color(s.color), 30.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(s.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    Text("${rows.count { it.done }}/${rows.size}", color = Color.White.copy(alpha = .7f), fontSize = 13.sp)
                }
            }
            items(rows, key = { "t:" + it.task.id }) { r ->
                TaskRow(r, Modifier.animateItemPlacement(place), onEdit)
            }
        }
    }
}

@Composable
fun TaskRow(r: TRow, modifier: Modifier, onEdit: (Task) -> Unit) {
    val ctx = LocalContext.current
    val col = Color(r.section.color)
    val alpha by animateFloatAsState(if (r.done) .55f else 1f, label = "alpha")
    Glass(modifier.fillMaxWidth(), radius = 22.dp, tint = col) {
        Row(
            Modifier.fillMaxWidth().clickable { onEdit(r.task) }.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconChip(r.section.icon, col, 42.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).graphicsLayer { this.alpha = alpha }) {
                Text(
                    r.task.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
                    textDecoration = if (r.done) TextDecoration.LineThrough else TextDecoration.None
                )
                val sub = r.task.subtitle(r.progress)
                if (sub.isNotEmpty()) Text(sub, color = Color.White.copy(alpha = .75f), fontSize = 12.sp)
            }
            CheckCircle(r.done, col) { Store.toggle(ctx, r.task.id) }
        }
    }
}

@Composable
fun SectionsScreen(d: Data, onEdit: (Section) -> Unit) {
    val place = spring<IntOffset>(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "head") {
            Column {
                Text("Sezioni", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                Text("I diversi tipi di to-do list. Tocca per modificare.", color = Color.White.copy(alpha = .7f), fontSize = 13.sp)
            }
        }
        items(d.sections, key = { it.id }) { s ->
            val n = d.tasks.count { it.sectionId == s.id }
            Glass(Modifier.fillMaxWidth().animateItemPlacement(place), tint = Color(s.color)) {
                Row(Modifier.fillMaxWidth().clickable { onEdit(s) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconChip(s.icon, Color(s.color), 50.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("$n attività", color = Color.White.copy(alpha = .75f), fontSize = 13.sp)
                    }
                    Text("›", color = Color.White, fontSize = 26.sp)
                }
            }
        }
    }
}

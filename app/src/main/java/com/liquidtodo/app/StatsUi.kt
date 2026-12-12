@file:OptIn(ExperimentalLayoutApi::class)

package com.liquidtodo.app

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

@Composable
private fun StatCard(emoji: String, value: String, label: String, modifier: Modifier) {
    Glass(modifier, radius = 22.dp) {
        Column(Modifier.padding(14.dp)) {
            Text(emoji, fontSize = 20.sp)
            Text(value, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(label, color = Color.White.copy(alpha = .7f), fontSize = 12.sp)
        }
    }
}

@Composable
private fun Card(title: String, content: @Composable () -> Unit) {
    Glass(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            content()
        }
    }
}

@Composable
fun StatsScreen(d: Data) {
    val ranges = listOf("7 giorni" to 7, "30 giorni" to 30, "3 mesi" to 90, "6 mesi" to 180, "1 anno" to 365)
    var sel by remember { mutableIntStateOf(1) }
    var line by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val st = remember(d, sel) { computeStats(d, ranges[sel].second, today) }
    val sp = Arrangement.spacedBy(8.dp)

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Statistiche", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = sp, verticalArrangement = sp) {
            ranges.forEachIndexed { i, (l, _) -> GChip(l, sel == i) { sel = i } }
        }

        val bestDay = st.weekday.indices.maxByOrNull { st.weekday[it] }?.takeIf { st.weekday[it] > 0 }
        val cards = listOf(
            Triple("✅", "${st.total}", "attività completate"),
            Triple("🎯", "${st.rate}%", "tasso di completamento"),
            Triple("🔥", "${st.streak}", "giorni di fila (serie)"),
            Triple("🏆", "${st.best}", "serie migliore"),
            Triple("📈", "%.1f".format(st.avg), "completate al giorno"),
            Triple("📅", "${100 * st.activeDays / st.days}%", "giorni attivi (${st.activeDays}/${st.days})"),
            Triple("⭐", bestDay?.let { DAYS_LONG[it] } ?: "–", "giorno più produttivo"),
            Triple("🥇", st.topSection ?: "–", "sezione più attiva")
        )
        cards.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { (e, v, l) -> StatCard(e, v, l, Modifier.weight(1f)) }
            }
        }

        Card("Andamento") {
            Row(horizontalArrangement = sp) {
                GChip("📊 Barre", !line) { line = false }
                GChip("📈 Linea", line) { line = true }
            }
            TimelineChart(st.buckets, d.sections, line)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                d.sections.forEach { s ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(Color(s.color)))
                        Spacer(Modifier.width(5.dp))
                        Text(s.name, color = Color.White.copy(alpha = .8f), fontSize = 12.sp)
                    }
                }
            }
        }

        Card("Ripartizione per sezione") {
            val parts = d.sections.map { s -> s to st.buckets.sumOf { it.by[s.id] ?: 0 } }
            val tot = parts.sumOf { it.second }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Donut(parts.map { Color(it.first.color) to it.second }, "$tot", Modifier.size(150.dp))
                Spacer(Modifier.width(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    parts.forEach { (s, v) ->
                        val pct = if (tot == 0) 0 else 100 * v / tot
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(Color(s.color)))
                            Spacer(Modifier.width(6.dp))
                            Text("${s.icon} ${s.name}  $pct%", color = Color.White, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        Card("Continuità") {
            Heatmap(st.heat, Color(0xFF34D399))
            Text("Ogni quadratino è un giorno: più è acceso, più attività hai completato.", color = Color.White.copy(alpha = .6f), fontSize = 11.sp)
        }

        Card("Completamento per sezione") {
            st.sec.forEach { ss ->
                val f by animateFloatAsState(ss.rate / 100f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow), label = "r")
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row {
                        Text("${ss.section.icon} ${ss.section.name}", color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text("${ss.rate}%  (${ss.done}/${ss.expected})", color = Color.White.copy(alpha = .8f), fontSize = 12.sp)
                    }
                    Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(Color.White.copy(alpha = .12f))) {
                        Box(Modifier.fillMaxWidth(f.coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(5.dp)).background(Color(ss.section.color)))
                    }
                }
            }
        }

        Card("Giorni della settimana") {
            MiniBars(st.weekday, DAYS_SHORT, Color(0xFF60A5FA))
        }

        Card("Ultimi 14 giorni per attività") {
            val last = (13 downTo 0).map { today.minusDays(it.toLong()) }
            d.tasks.forEach { t ->
                val sc = Color(d.sections.find { it.id == t.sectionId }?.color ?: 0xFFFFFFFF.toInt())
                val days = d.comps.filter { it.taskId == t.id }.map { it.day }.toSet()
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(t.title, color = Color.White, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        last.forEach { dt ->
                            val done = dt.toEpochDay() in days
                            val sched = t.scheduledOn(dt) && dt.toEpochDay() >= t.createdDay
                            Box(
                                Modifier.weight(1f).height(14.dp).clip(RoundedCornerShape(4.dp)).background(
                                    when {
                                        done -> sc
                                        sched -> Color.White.copy(alpha = .14f)
                                        else -> Color.White.copy(alpha = .04f)
                                    }
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@file:OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)

package com.liquidtodo.app

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.util.UUID

@Composable
fun TaskEditor(
    initial: Task?, sections: List<Section>,
    onSave: (Task) -> Unit, onDelete: (Task) -> Unit, onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var sec by remember { mutableStateOf(initial?.sectionId ?: sections.first().id) }
    var rep by remember { mutableStateOf(initial?.repeat ?: Repeat.DAILY) }
    var mask by remember { mutableIntStateOf(initial?.daysMask ?: 0) }
    var target by remember { mutableIntStateOf(initial?.target ?: 1) }
    var due by remember { mutableStateOf(initial?.dueDay) }
    var time by remember { mutableStateOf(initial?.timeMin) }
    var remind by remember { mutableIntStateOf(initial?.remindBefore ?: -1) }
    val sp = Arrangement.spacedBy(8.dp)

    DialogCard(onDismiss) {
        Text(if (initial == null) "Nuova attività" else "Modifica attività", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        GField(title, { title = it }, "Cosa devi fare?")
        Lbl("SEZIONE")
        FlowRow(horizontalArrangement = sp, verticalArrangement = sp) {
            sections.forEach { s -> GChip("${s.icon} ${s.name}", sec == s.id, Color(s.color)) { sec = s.id } }
        }
        Lbl("SI RIPETE")
        FlowRow(horizontalArrangement = sp, verticalArrangement = sp) {
            listOf(
                Repeat.ONCE to "Una volta", Repeat.DAILY to "Ogni giorno", Repeat.WEEKDAYS to "Giorni scelti",
                Repeat.WEEKLY to "Ogni settimana", Repeat.MONTHLY to "Ogni mese"
            ).forEach { (r, l) -> GChip(l, rep == r) { rep = r } }
        }
        when (rep) {
            Repeat.WEEKDAYS -> FlowRow(horizontalArrangement = sp, verticalArrangement = sp) {
                (0..6).forEach { i -> GChip(DAYS_SHORT[i], (mask and (1 shl i)) != 0) { mask = mask xor (1 shl i) } }
            }
            Repeat.WEEKLY, Repeat.MONTHLY -> Row(horizontalArrangement = sp, verticalAlignment = Alignment.CenterVertically) {
                GChip("−", false) { target = (target - 1).coerceAtLeast(1) }
                Text(
                    "$target ${if (target == 1) "volta" else "volte"} ${if (rep == Repeat.WEEKLY) "a settimana" else "al mese"}",
                    color = Color.White
                )
                GChip("+", false) { target = (target + 1).coerceAtMost(31) }
            }
            Repeat.ONCE -> Row(horizontalArrangement = sp) {
                val label = due?.let { val x = LocalDate.ofEpochDay(it); "📅 ${x.dayOfMonth} ${MONTHS[x.monthValue - 1]} ${x.year}" } ?: "📅 Scegli una data"
                GChip(label, due != null) {
                    val base = due?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now()
                    android.app.DatePickerDialog(
                        ctx, { _, y, m, dd -> due = LocalDate.of(y, m + 1, dd).toEpochDay() },
                        base.year, base.monthValue - 1, base.dayOfMonth
                    ).show()
                }
                if (due != null) GChip("✕", false) { due = null }
            }
            else -> {}
        }
        Lbl("ORARIO")
        Row(horizontalArrangement = sp) {
            GChip(time?.let { "⏰ %02d:%02d".format(it / 60, it % 60) } ?: "⏰ Nessun orario", time != null) {
                val t0 = time ?: (9 * 60)
                android.app.TimePickerDialog(ctx, { _, h, m -> time = h * 60 + m }, t0 / 60, t0 % 60, true).show()
            }
            if (time != null) GChip("✕", false) { time = null; remind = -1 }
        }
        if (time != null) {
            Lbl("PROMEMORIA")
            FlowRow(horizontalArrangement = sp, verticalArrangement = sp) {
                listOf(-1 to "Nessuno", 0 to "All'ora", 5 to "5 min prima", 15 to "15 min prima", 30 to "30 min prima", 60 to "1 ora prima", 1440 to "1 giorno prima")
                    .forEach { (m, l) -> GChip(l, remind == m) { remind = m } }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GButton("Annulla", Modifier.weight(1f), primary = false) { onDismiss() }
            if (initial != null) GButton("Elimina", Modifier.weight(1f), primary = false) { onDelete(initial) }
            GButton("Salva", Modifier.weight(1f)) {
                if (title.isNotBlank()) {
                    val m = if (rep == Repeat.WEEKDAYS && mask == 0) (1 shl (LocalDate.now().dayOfWeek.value - 1)) else mask
                    onSave(
                        Task(
                            id = initial?.id ?: UUID.randomUUID().toString(),
                            title = title.trim(), sectionId = sec, repeat = rep, daysMask = m,
                            target = if (rep == Repeat.WEEKLY || rep == Repeat.MONTHLY) target else 1,
                            dueDay = if (rep == Repeat.ONCE) due else null,
                            timeMin = time, remindBefore = if (time != null) remind else -1,
                            createdDay = initial?.createdDay ?: LocalDate.now().toEpochDay()
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun SectionEditor(
    initial: Section?, canDelete: Boolean,
    onSave: (Section) -> Unit, onDelete: (Section) -> Unit, onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var icon by remember { mutableStateOf(initial?.icon ?: ICONS[0]) }
    var color by remember { mutableIntStateOf(initial?.color ?: PALETTE[0]) }
    val sp = Arrangement.spacedBy(8.dp)
    DialogCard(onDismiss) {
        Text(if (initial == null) "Nuova sezione" else "Modifica sezione", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        GField(name, { name = it }, "Nome (es. Allenamento)")
        Lbl("ICONA")
        FlowRow(horizontalArrangement = sp, verticalArrangement = sp) {
            ICONS.forEach { ic ->
                val shape = RoundedCornerShape(14.dp)
                Box(
                    Modifier.size(46.dp).bouncyClick { icon = ic }.clip(shape)
                        .background(if (icon == ic) Color(color).copy(alpha = .55f) else Color.White.copy(alpha = .08f))
                        .border(1.dp, Color.White.copy(alpha = if (icon == ic) .8f else .2f), shape),
                    contentAlignment = Alignment.Center
                ) { Text(ic, fontSize = 22.sp) }
            }
        }
        Lbl("COLORE")
        FlowRow(horizontalArrangement = sp, verticalArrangement = sp) {
            PALETTE.forEach { c ->
                Box(
                    Modifier.size(38.dp).bouncyClick { color = c }.clip(CircleShape).background(Color(c))
                        .border(if (color == c) 3.dp else 1.dp, Color.White.copy(alpha = if (color == c) 1f else .4f), CircleShape)
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GButton("Annulla", Modifier.weight(1f), primary = false) { onDismiss() }
            if (initial != null && canDelete) GButton("Elimina", Modifier.weight(1f), primary = false) { onDelete(initial) }
            GButton("Salva", Modifier.weight(1f)) {
                if (name.isNotBlank()) onSave(Section(initial?.id ?: UUID.randomUUID().toString(), name.trim(), icon, color))
            }
        }
        if (initial != null && canDelete) {
            Text("Eliminando la sezione verranno eliminate anche le sue attività.", color = Color.White.copy(alpha = .55f), fontSize = 11.sp)
        }
    }
}

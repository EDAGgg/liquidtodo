package com.liquidtodo.app

import java.time.LocalDate

enum class Repeat { ONCE, DAILY, WEEKDAYS, WEEKLY, MONTHLY }

data class Section(val id: String, val name: String, val icon: String, val color: Int)

data class Task(
    val id: String,
    val title: String,
    val sectionId: String,
    val repeat: Repeat = Repeat.DAILY,
    val daysMask: Int = 0,
    val target: Int = 1,
    val dueDay: Long? = null,
    val timeMin: Int? = null,
    val remindBefore: Int = -1,
    val createdDay: Long = LocalDate.now().toEpochDay()
)

data class Completion(val taskId: String, val day: Long, val ts: Long)

data class Data(
    val sections: List<Section>,
    val tasks: List<Task>,
    val comps: List<Completion>,
    val themeIdx: Int = 0
)

val DAYS_SHORT = listOf("lun", "mar", "mer", "gio", "ven", "sab", "dom")
val DAYS_LONG = listOf("lunedì", "martedì", "mercoledì", "giovedì", "venerdì", "sabato", "domenica")
val MONTHS = listOf("gen", "feb", "mar", "apr", "mag", "giu", "lug", "ago", "set", "ott", "nov", "dic")

val PALETTE: List<Int> = listOf(
    0xFF34D399, 0xFFFB923C, 0xFF60A5FA, 0xFFA78BFA, 0xFFF472B6,
    0xFFFACC15, 0xFF2DD4BF, 0xFFF87171, 0xFF818CF8, 0xFF94A3B8
).map { it.toInt() }

val ICONS = listOf(
    "🏋️", "🏃", "🧘", "🚴", "🏊", "🥗", "💧", "💊", "😴", "🦷",
    "📚", "🎓", "💻", "💼", "📞", "✉️", "📅", "📝", "🧠", "💰",
    "🛒", "🏠", "🧹", "🧺", "🍳", "🗑️", "🛠️", "🚗", "✈️", "🐶",
    "🌱", "☕", "🎵", "🎮", "🎨", "📷", "🎬", "❤️", "⭐", "🧴"
)

fun weekStart(d: LocalDate): LocalDate = d.minusDays((d.dayOfWeek.value - 1).toLong())

fun Task.needed(): Int = if (repeat == Repeat.WEEKLY || repeat == Repeat.MONTHLY) target.coerceAtLeast(1) else 1

fun Task.periodRange(d: LocalDate): Pair<Long, Long> = when (repeat) {
    Repeat.WEEKLY -> weekStart(d).let { it.toEpochDay() to it.plusDays(6).toEpochDay() }
    Repeat.MONTHLY -> d.withDayOfMonth(1).let { it.toEpochDay() to it.withDayOfMonth(it.lengthOfMonth()).toEpochDay() }
    Repeat.ONCE -> Long.MIN_VALUE to Long.MAX_VALUE
    else -> d.toEpochDay() to d.toEpochDay()
}

fun Task.doneCount(d: LocalDate, comps: List<Completion>): Int {
    val (a, b) = periodRange(d)
    return comps.count { it.taskId == id && it.day in a..b }
}

fun Task.isDone(d: LocalDate, comps: List<Completion>): Boolean = doneCount(d, comps) >= needed()

fun Task.visibleOn(d: LocalDate, comps: List<Completion>): Boolean {
    val day = d.toEpochDay()
    if (repeat != Repeat.ONCE && day < createdDay) return false
    return when (repeat) {
        Repeat.ONCE -> {
            val c = comps.filter { it.taskId == id }
            if (c.isNotEmpty()) c.any { it.day == day } else (dueDay == null || dueDay <= day)
        }
        Repeat.WEEKDAYS -> (daysMask and (1 shl (d.dayOfWeek.value - 1))) != 0
        else -> true
    }
}

fun Task.scheduledOn(d: LocalDate): Boolean = when (repeat) {
    Repeat.ONCE -> dueDay == null || dueDay == d.toEpochDay()
    Repeat.WEEKDAYS -> (daysMask and (1 shl (d.dayOfWeek.value - 1))) != 0
    else -> true
}

fun Task.subtitle(progress: String?): String {
    val parts = mutableListOf<String>()
    when (repeat) {
        Repeat.ONCE -> dueDay?.let {
            val d = LocalDate.ofEpochDay(it)
            parts.add("📅 ${d.dayOfMonth} ${MONTHS[d.monthValue - 1]}")
        }
        Repeat.DAILY -> parts.add("↻ ogni giorno")
        Repeat.WEEKDAYS -> {
            val idx = (0..6).filter { (daysMask and (1 shl it)) != 0 }
            parts.add(
                when {
                    idx.size == 7 -> "↻ ogni giorno"
                    idx.size == 1 -> "↻ ogni ${DAYS_LONG[idx[0]]}"
                    else -> "↻ " + idx.joinToString(", ") { DAYS_SHORT[it] }
                }
            )
        }
        Repeat.WEEKLY -> parts.add(if (target > 1) "↻ $target volte a settimana" else "↻ ogni settimana")
        Repeat.MONTHLY -> parts.add(if (target > 1) "↻ $target volte al mese" else "↻ ogni mese")
    }
    timeMin?.let { parts.add("⏰ %02d:%02d".format(it / 60, it % 60)) }
    progress?.let { parts.add(it) }
    return parts.joinToString("  ·  ")
}

data class TRow(val task: Task, val section: Section, val done: Boolean, val progress: String?)

fun buildToday(d: Data, day: LocalDate, all: Boolean = false): List<Pair<Section, List<TRow>>> {
    val res = mutableListOf<Pair<Section, List<TRow>>>()
    for (s in d.sections) {
        val rows = d.tasks
            .filter { it.sectionId == s.id && (all || it.visibleOn(day, d.comps)) }
            .map { t ->
                val cnt = t.doneCount(day, d.comps)
                TRow(t, s, cnt >= t.needed(), if (t.needed() > 1) "$cnt/${t.needed()}" else null)
            }
            .sortedWith(compareBy<TRow>({ it.done }, { it.task.timeMin ?: Int.MAX_VALUE }, { it.task.createdDay }))
        if (rows.isNotEmpty()) res.add(s to rows)
    }
    return res
}

package com.liquidtodo.app

import java.time.DayOfWeek
import java.time.LocalDate

data class Bucket(val label: String, val by: Map<String, Int>) { val total: Int get() = by.values.sum() }

data class SecStat(val section: Section, val done: Int, val expected: Int) {
    val rate: Int get() = if (expected == 0) 0 else (100 * done / expected)
}

class StatsResult(
    val buckets: List<Bucket>, val total: Int, val rate: Int, val sec: List<SecStat>,
    val weekday: List<Int>, val heat: List<Pair<LocalDate, Int>>, val streak: Int, val best: Int,
    val avg: Float, val activeDays: Int, val days: Int, val topSection: String?
)

fun computeStats(d: Data, days: Int, today: LocalDate): StatsResult {
    val start = today.minusDays((days - 1).toLong())
    val s = start.toEpochDay()
    val e = today.toEpochDay()
    val byId = d.tasks.associateBy { it.id }
    val comps = d.comps.filter { it.day in s..e && byId.containsKey(it.taskId) }
    val step = when { days <= 31 -> 1; days <= 100 -> 7; else -> 30 }
    val n = (days + step - 1) / step
    val buckets = (0 until n).map { i ->
        val a = s + i * step
        val b = minOf(e, a + step - 1)
        val by = comps.filter { it.day in a..b }.groupingBy { byId[it.taskId]!!.sectionId }.eachCount()
        val ds = LocalDate.ofEpochDay(a)
        val label = if (step == 1) {
            if (days <= 7) DAYS_SHORT[ds.dayOfWeek.value - 1] else "${ds.dayOfMonth}"
        } else "${ds.dayOfMonth}/${ds.monthValue}"
        Bucket(label, by)
    }

    val secExp = mutableMapOf<String, Int>()
    val secDone = mutableMapOf<String, Int>()
    var expAll = 0
    var doneAll = 0
    for (t in d.tasks) {
        var exp = 0
        for (day in maxOf(s, t.createdDay)..e) {
            val dt = LocalDate.ofEpochDay(day)
            exp += when (t.repeat) {
                Repeat.DAILY -> 1
                Repeat.WEEKDAYS -> if ((t.daysMask and (1 shl (dt.dayOfWeek.value - 1))) != 0) 1 else 0
                Repeat.ONCE -> if (day == (t.dueDay ?: t.createdDay)) 1 else 0
                Repeat.WEEKLY -> if (dt.dayOfWeek == DayOfWeek.SUNDAY || day == e) t.target else 0
                Repeat.MONTHLY -> if (dt.dayOfMonth == dt.lengthOfMonth() || day == e) t.target else 0
            }
        }
        val dn = minOf(exp, comps.count { it.taskId == t.id })
        expAll += exp
        doneAll += dn
        secExp[t.sectionId] = (secExp[t.sectionId] ?: 0) + exp
        secDone[t.sectionId] = (secDone[t.sectionId] ?: 0) + dn
    }
    val sec = d.sections.map { SecStat(it, secDone[it.id] ?: 0, secExp[it.id] ?: 0) }

    val perDay = comps.groupingBy { it.day }.eachCount()
    val heat = (0 until days).map { i -> val dt = start.plusDays(i.toLong()); dt to (perDay[dt.toEpochDay()] ?: 0) }
    val weekday = MutableList(7) { 0 }
    heat.forEach { (dt, c) -> weekday[dt.dayOfWeek.value - 1] += c }

    val allDays = d.comps.filter { byId.containsKey(it.taskId) }.map { it.day }.toSortedSet()
    var streak = 0
    var cur = e
    if (!allDays.contains(cur)) cur -= 1
    while (allDays.contains(cur)) { streak++; cur -= 1 }
    var best = 0
    var run = 0
    var prev = Long.MIN_VALUE
    for (x in allDays) { run = if (x == prev + 1) run + 1 else 1; best = maxOf(best, run); prev = x }

    val totalDone = comps.size
    val rate = if (expAll == 0) 0 else (100 * doneAll / expAll)
    val topSec = d.sections.maxByOrNull { sc -> comps.count { byId[it.taskId]?.sectionId == sc.id } }
        ?.takeIf { sc -> comps.any { byId[it.taskId]?.sectionId == sc.id } }?.name
    return StatsResult(
        buckets, totalDone, rate, sec, weekday, heat, streak, best,
        totalDone / days.toFloat(), heat.count { it.second > 0 }, days, topSec
    )
}

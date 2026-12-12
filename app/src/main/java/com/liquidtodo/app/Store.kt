package com.liquidtodo.app

import android.content.Context
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

object Store {
    val state = MutableStateFlow(Data(emptyList(), emptyList(), emptyList()))
    private var loaded = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private fun file(ctx: Context) = File(ctx.applicationContext.filesDir, "data.json")

    @Synchronized
    fun reload(ctx: Context) {
        val f = file(ctx)
        state.value = if (f.exists()) {
            try { parse(f.readText()) } catch (e: Exception) { seed() }
        } else {
            seed().also { write(ctx, it) }
        }
        loaded = true
    }

    fun init(ctx: Context) { if (!loaded) reload(ctx) }

    @Synchronized
    private fun write(ctx: Context, d: Data) {
        val f = file(ctx)
        val tmp = File(f.path + ".tmp")
        tmp.writeText(toJson(d))
        if (!tmp.renameTo(f)) { f.writeText(tmp.readText()); tmp.delete() }
    }

    @Synchronized
    private fun commit(ctx: Context, d: Data) {
        state.value = d
        write(ctx, d)
        val app = ctx.applicationContext
        scope.launch {
            try { TodoWidget().updateAll(app) } catch (_: Exception) {}
            try { Reminders.scheduleAll(app) } catch (_: Exception) {}
        }
    }

    fun toggle(ctx: Context, taskId: String, day: LocalDate = LocalDate.now()) {
        val d = state.value
        val t = d.tasks.find { it.id == taskId } ?: return
        val (a, b) = t.periodRange(day)
        val inP = d.comps.filter { it.taskId == taskId && it.day in a..b }
        val newComps = if (inP.size >= t.needed()) {
            if (t.needed() == 1) d.comps.filterNot { it in inP }
            else { val last = inP.maxByOrNull { it.ts }; d.comps.filterNot { it === last } }
        } else {
            d.comps + Completion(taskId, day.toEpochDay(), System.currentTimeMillis())
        }
        commit(ctx, d.copy(comps = newComps))
    }

    fun upsertTask(ctx: Context, t: Task) {
        val d = state.value
        val list = if (d.tasks.any { it.id == t.id }) d.tasks.map { if (it.id == t.id) t else it } else d.tasks + t
        commit(ctx, d.copy(tasks = list))
    }

    fun deleteTask(ctx: Context, id: String) {
        val d = state.value
        d.tasks.find { it.id == id }?.let { Reminders.cancel(ctx.applicationContext, it) }
        commit(ctx, d.copy(tasks = d.tasks.filter { it.id != id }, comps = d.comps.filter { it.taskId != id }))
    }

    fun upsertSection(ctx: Context, s: Section) {
        val d = state.value
        val list = if (d.sections.any { it.id == s.id }) d.sections.map { if (it.id == s.id) s else it } else d.sections + s
        commit(ctx, d.copy(sections = list))
    }

    fun deleteSection(ctx: Context, id: String) {
        val d = state.value
        if (d.sections.size <= 1) return
        val gone = d.tasks.filter { it.sectionId == id }
        gone.forEach { Reminders.cancel(ctx.applicationContext, it) }
        val ids = gone.map { it.id }.toSet()
        commit(ctx, d.copy(
            sections = d.sections.filter { it.id != id },
            tasks = d.tasks.filter { it.sectionId != id },
            comps = d.comps.filter { it.taskId !in ids }
        ))
    }

    fun setTheme(ctx: Context, idx: Int) = commit(ctx, state.value.copy(themeIdx = idx))

    private fun seed(): Data {
        val s = listOf(
            Section("s1", "Salute", "🏋️", PALETTE[0]),
            Section("s2", "Casa", "🏠", PALETTE[1]),
            Section("s3", "Studio", "📚", PALETTE[2]),
            Section("s4", "Lavoro", "💼", PALETTE[3])
        )
        val tasks = listOf(
            Task("t1", "Allenamento", "s1", Repeat.WEEKDAYS, daysMask = (1 shl 1) or (1 shl 3) or (1 shl 5), timeMin = 18 * 60, remindBefore = 15),
            Task("t2", "Bere 2 litri d'acqua", "s1", Repeat.DAILY),
            Task("t3", "Pulizie di casa", "s2", Repeat.WEEKLY),
            Task("t4", "Pagare le bollette", "s2", Repeat.MONTHLY),
            Task("t5", "Ripassare 30 minuti", "s3", Repeat.DAILY, timeMin = 20 * 60),
            Task("t6", "Preparare la riunione", "s4", Repeat.ONCE, dueDay = LocalDate.now().toEpochDay(), timeMin = 9 * 60 + 30)
        )
        return Data(s, tasks, emptyList())
    }

    private fun toJson(d: Data): String {
        val o = JSONObject()
        o.put("theme", d.themeIdx)
        o.put("sections", JSONArray().also { a ->
            d.sections.forEach { a.put(JSONObject().put("id", it.id).put("name", it.name).put("icon", it.icon).put("color", it.color)) }
        })
        o.put("tasks", JSONArray().also { a ->
            d.tasks.forEach {
                a.put(JSONObject().put("id", it.id).put("title", it.title).put("sec", it.sectionId)
                    .put("rep", it.repeat.name).put("mask", it.daysMask).put("target", it.target)
                    .put("due", it.dueDay ?: JSONObject.NULL).put("time", it.timeMin ?: JSONObject.NULL)
                    .put("remind", it.remindBefore).put("created", it.createdDay))
            }
        })
        o.put("comps", JSONArray().also { a ->
            d.comps.forEach { a.put(JSONObject().put("t", it.taskId).put("d", it.day).put("ts", it.ts)) }
        })
        return o.toString()
    }

    private fun parse(s: String): Data {
        val o = JSONObject(s)
        val sa = o.getJSONArray("sections")
        val sections = (0 until sa.length()).map {
            val j = sa.getJSONObject(it)
            Section(j.getString("id"), j.getString("name"), j.getString("icon"), j.getInt("color"))
        }
        val ta = o.getJSONArray("tasks")
        val tasks = (0 until ta.length()).map {
            val j = ta.getJSONObject(it)
            Task(
                j.getString("id"), j.getString("title"), j.getString("sec"),
                Repeat.valueOf(j.getString("rep")), j.getInt("mask"), j.getInt("target"),
                if (j.isNull("due")) null else j.getLong("due"),
                if (j.isNull("time")) null else j.getInt("time"),
                j.getInt("remind"), j.getLong("created")
            )
        }
        val ca = o.getJSONArray("comps")
        val comps = (0 until ca.length()).map {
            val j = ca.getJSONObject(it)
            Completion(j.getString("t"), j.getLong("d"), j.getLong("ts"))
        }
        return Data(sections, tasks, comps, o.optInt("theme", 0))
    }
}

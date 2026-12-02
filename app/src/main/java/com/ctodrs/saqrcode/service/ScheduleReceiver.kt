package com.ctodrs.saqrcode.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.core.agent.ScheduleStore
import com.ctodrs.saqrcode.core.agent.ScheduledTask
import com.ctodrs.saqrcode.core.agent.Schedules
import com.ctodrs.saqrcode.features.ide.presentation.Workspace
import java.io.File

/**
 * v0.1.92 · Fires one scheduled task: sends its prompt to the project's chat (queued behind a turn
 * that is already running), marks the run and books the next alarm. Not exported: only our own
 * PendingIntents reach it.
 */
class ScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        val app = context.applicationContext as? SaqrApp ?: return
        val store = store(app)
        val t = store.get(id) ?: return
        val now = System.currentTimeMillis()
        if (!t.enabled) return
        val ran = t.copy(lastRunAt = now)
        store.put(ran)
        arm(context, ran)
        val agent = runCatching { Workspace.get(t.project)?.agent }.getOrNull() ?: return
        if (agent.running) agent.enqueue(t.prompt) else agent.send(t.prompt)
        if (!AgentRuntime.appVisible) Notifs.scheduled(context, t.project, t.prompt, AgentRuntime.lang())
    }

    companion object {
        const val EXTRA_ID = "schedule_id"

        fun store(ctx: Context) = ScheduleStore(File(ctx.filesDir, "agent/schedules.json"))

        private fun pending(ctx: Context, id: String) = PendingIntent.getBroadcast(
            ctx, 7300 + (id.hashCode() and 0xFFFF), Intent(ctx, ScheduleReceiver::class.java).putExtra(EXTRA_ID, id).setAction("saqr.schedule.$id"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        /** Books the next fire of [t], or cancels its alarm when it never fires again. */
        fun arm(ctx: Context, t: ScheduledTask) {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val next = Schedules.nextFire(t, System.currentTimeMillis())
            if (next == null) { am.cancel(pending(ctx, t.id)); return }
            runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pending(ctx, t.id)) }
        }

        /** After a reboot or an app update: re-book every live task and drop old finished ones. */
        fun rearmAll(ctx: Context) {
            val s = store(ctx)
            runCatching { s.prune(System.currentTimeMillis()) }
            s.all().forEach { arm(ctx, it) }
        }
    }
}

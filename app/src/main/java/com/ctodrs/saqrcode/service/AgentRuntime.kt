package com.ctodrs.saqrcode.service

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.core.agent.ActiveRuns
import com.ctodrs.saqrcode.core.agent.AgentRuns
import com.ctodrs.saqrcode.core.agent.RunActivity
import com.ctodrs.saqrcode.core.agent.RunEffect
import com.ctodrs.saqrcode.core.agent.RunHooks
import com.ctodrs.saqrcode.core.agent.RunInfo
import com.ctodrs.saqrcode.core.agent.RunOutcome
import com.ctodrs.saqrcode.core.agent.RunWait
import java.io.File
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The process-wide owner of running agent turns. Agent sessions report to it ([RunHooks]); it runs
 * the [AgentRuns] state machine, starts/stops [AgentService] (which keeps the process alive with a
 * foreground notification and wake/Wi-Fi locks) and posts the attention / finished notifications.
 * The UI observes [state]; since sessions live in the process (not in an Activity), reopening the
 * app simply re-attaches to them.
 */
object AgentRuntime : RunHooks {
    private val machine = AgentRuns()
    private val main = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow<List<RunInfo>>(emptyList())
    /** Every project with a live turn (running or waiting for the user). */
    val state: StateFlow<List<RunInfo>> = _state

    /** SAQR AI phase 1: the unified event log and the board the chat reads (folded on the main thread). */
    val events = com.ctodrs.saqrcode.core.agent.orchestra.SaqrEventLog()
    private val _board = MutableStateFlow(com.ctodrs.saqrcode.core.agent.orchestra.Board())
    val board: StateFlow<com.ctodrs.saqrcode.core.agent.orchestra.Board> = _board

    /** Started activities; > 0 means the user is looking at the app. */
    @Volatile var visibleActivities = 0
    val appVisible get() = visibleActivities > 0

    private val app: SaqrApp get() = SaqrApp.instance
    val active: ActiveRuns by lazy { ActiveRuns(File(app.filesDir, "agent/active.json")) }

    fun lang(): String = AppCompatDelegate.getApplicationLocales()[0]?.language ?: Locale.getDefault().language

    fun runs(): List<RunInfo> = machine.all
    fun headline(): RunInfo? = machine.headline()
    val locksNeeded get() = machine.locksNeeded

    private fun onMain(block: () -> Unit) { if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block) }

    override fun onTurnStart(project: String) = onMain { apply(machine.start(project, System.currentTimeMillis())) }
    override fun onActivity(project: String, step: Int, activity: RunActivity) = onMain { apply(machine.activity(project, step, activity)) }
    override fun onWaiting(project: String, wait: RunWait) = onMain { apply(machine.waiting(project, wait)) }
    override fun onResumed(project: String) = onMain { apply(machine.resumed(project)) }
    override fun onTurnEnd(project: String, outcome: RunOutcome) = onMain { apply(machine.finish(project, outcome)) }
    override fun onTask(project: String, taskId: String, goal: String, resumed: Boolean) =
        onMain { apply(machine.task(project, taskId, goal, resumed, System.currentTimeMillis())) }
    override fun onAgent(project: String, agent: String, subtaskId: String, title: String) =
        onMain { apply(machine.agent(project, agent, subtaskId, title, System.currentTimeMillis())) }
    override fun onGraph(project: String, graph: com.ctodrs.saqrcode.core.agent.TaskGraph) =
        onMain { apply(machine.graph(project, graph, System.currentTimeMillis())) }

    // v0.1.92 scheduled tasks
    override val schedules: com.ctodrs.saqrcode.core.agent.ScheduleStore get() = ScheduleReceiver.store(app)
    override suspend fun browse(args: org.json.JSONObject): String = com.ctodrs.saqrcode.services.web.AgentBrowser.act(app, args)
    private val appControl by lazy { AppControlTarget(app) }
    override val appTarget: com.ctodrs.saqrcode.core.agent.AppControl.Target get() = appControl
    override suspend fun printPdf(html: String, out: java.io.File): String = com.ctodrs.saqrcode.services.web.DocumentMaker.pdf(app, html, out)
    override fun armSchedule(task: com.ctodrs.saqrcode.core.agent.ScheduledTask) = ScheduleReceiver.arm(app, task)

    private fun apply(effects: List<RunEffect>) {
        _state.value = machine.all
        val ctx: Context = app
        AgentWidget.refreshAll(ctx)
        for (e in effects) when (e) {
            RunEffect.StartService -> startService(ctx)
            RunEffect.StopService -> AgentService.instance?.syncWithRuntime()
            RunEffect.AcquireLocks, RunEffect.ReleaseLocks, RunEffect.UpdateOngoing -> AgentService.instance?.syncWithRuntime()
            RunEffect.RenewLocks -> AgentService.instance?.renewLocks()
            is RunEffect.PersistActive -> active.write(e.projects)
            is RunEffect.PostAttention -> Notifs.attention(ctx, e.project, e.wait, lang())
            is RunEffect.ClearAttention -> Notifs.cancelAttention(ctx, e.project)
            is RunEffect.PostFinished -> if (!appVisible) Notifs.finished(ctx, e.project, e.outcome, lang())
            is RunEffect.Emit -> { events.append(e.event); _board.value = com.ctodrs.saqrcode.core.agent.orchestra.AgentBoard.reduce(_board.value, e.event) }
        }
    }

    private fun startService(ctx: Context) {
        if (!app.settings.keepInBackground) return
        runCatching {
            ContextCompat.startForegroundService(ctx, Intent(ctx, AgentService::class.java).setAction(AgentService.ACTION_RUN))
        }.onFailure {
            // Android 12+ refuses to start a foreground service from the background; the turn still
            // runs while the process lives, and the next turn started from the app gets the service.
        }
    }
}

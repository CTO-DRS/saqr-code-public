package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.AppControl
import com.ctodrs.saqrcode.core.agent.delegation.Delegation
import com.ctodrs.saqrcode.core.agent.delegation.TaskLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The central task log: filters, counts, default filter and Arabic-aware search. */
class TaskLogTest {
    private fun d(id: String, s: Delegation.Status, at: Long, project: String = "app", goal: String = "goal $id") =
        Delegation(id = id, project = project, goal = goal, status = s, dedupeKey = "$project|$id", createdAt = 1, updatedAt = at)

    private val all = listOf(
        d("a", Delegation.Status.RUNNING, 5), d("b", Delegation.Status.FAILED, 9), d("c", Delegation.Status.COMPLETED, 7),
        d("e", Delegation.Status.INTERRUPTED, 3), d("f", Delegation.Status.QUEUED, 4, "site", "أضف صفحة الإعدادات"),
        d("g", Delegation.Status.CANCELLED, 2),
    )

    @Test fun `filters and counts`() {
        val n = TaskLog.counts(all)
        assertEquals(2, n[TaskLog.Filter.ATTENTION]); assertEquals(2, n[TaskLog.Filter.ACTIVE])
        assertEquals(2, n[TaskLog.Filter.DONE]); assertEquals(6, n[TaskLog.Filter.ALL])
        assertEquals(listOf("b", "e"), TaskLog.query(all, TaskLog.Filter.ATTENTION).map { it.id })
        assertEquals(listOf("b", "c", "a", "f", "e", "g"), TaskLog.query(all, TaskLog.Filter.ALL).map { it.id })
    }

    @Test fun `default filter puts what needs the user first`() {
        assertEquals(TaskLog.Filter.ATTENTION, TaskLog.defaultFilter(all))
        assertEquals(TaskLog.Filter.ACTIVE, TaskLog.defaultFilter(all.filter { it.status == Delegation.Status.RUNNING }))
        assertEquals(TaskLog.Filter.ALL, TaskLog.defaultFilter(emptyList()))
    }

    @Test fun `search ignores hamza forms and case`() {
        assertEquals(listOf("f"), TaskLog.query(all, TaskLog.Filter.ALL, "اضف صفحه").map { it.id })
        assertEquals(listOf("f"), TaskLog.query(all, TaskLog.Filter.ALL, "SITE").map { it.id })
        assertTrue(TaskLog.query(all, TaskLog.Filter.DONE, "site").isEmpty())
    }

    @Test fun `the agent can open the task log`() {
        assertTrue("tasks" in AppControl.SCREENS)
    }
}

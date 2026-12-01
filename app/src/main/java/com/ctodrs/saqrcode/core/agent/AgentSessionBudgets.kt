package com.ctodrs.saqrcode.core.agent

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Run budgets and spend caps: whether a run must stop, and the notice it stops with.
// Extension functions over [AgentSession]: the session owns the state, this file owns the behaviour.

/** The whole run's budget (all roles share it). */
internal fun AgentSession.budgetHit(): Budgets.Hit =
    if (spendCapHit() != SpendCap.Hit.NONE) Budgets.Hit.COST // v0.17: the spend cap stops the team like a cost budget (its own notice)
    else Budgets.check(settings.budgets(), runSteps, activeMs(), runCost())

internal fun AgentSession.stopKind(hit: Budgets.Hit): RunOutcome.Kind = when (hit) {
    Budgets.Hit.STEPS -> {
        items += ChatItem.Notice("Step limit reached ($maxSteps). Send a message to continue.", kind = ChatItem.Notice.Kind.STEP_LIMIT)
        RunOutcome.Kind.STEP_LIMIT
    }
    else -> {
        val text = if (capHit != SpendCap.Hit.NONE) SpendCap.noticeText(capHit) else if (hit == Budgets.Hit.TIME) "time" else "cost"
        items += ChatItem.Notice(text, kind = ChatItem.Notice.Kind.BUDGET)
        RunOutcome.Kind.BUDGET
    }
}

internal suspend fun AgentSession.loadCapBase() {
    if (settings.dailySpendCap <= 0.0 && settings.monthlySpendCap <= 0.0) { capDayBase = null; capMonthBase = null; return }
    val prices = settings.prices()
    // the ledger already holds this run's earlier calls; subtract them so they are not counted twice
    val run = if (turnUsage.isEmpty()) 0.0 else PriceTable.cost(turnUsage.toMap(), prices) ?: 0.0
    val (d, m) = withContext(Dispatchers.IO) {
        runCatching { PriceTable.cost(ledger.day(), prices) to PriceTable.cost(ledger.month(), prices) }.getOrDefault(null to null)
    }
    capDayBase = d?.minus(run)?.coerceAtLeast(0.0); capMonthBase = m?.minus(run)?.coerceAtLeast(0.0)
}

/** Today's / this month's priced spend including this run, checked against the caps. */
internal fun AgentSession.spendCapHit(): SpendCap.Hit {
    if (settings.dailySpendCap <= 0.0 && settings.monthlySpendCap <= 0.0) return SpendCap.Hit.NONE
    val run = if (turnUsage.isEmpty()) null else PriceTable.cost(turnUsage.toMap(), settings.prices())
    fun plus(a: Double?, b: Double?) = if (a == null && b == null) null else (a ?: 0.0) + (b ?: 0.0)
    val hit = SpendCap.check(plus(capDayBase, run), plus(capMonthBase, run), settings.dailySpendCap, settings.monthlySpendCap)
    if (hit != SpendCap.Hit.NONE) capHit = hit
    return hit
}

internal fun AgentSession.capStop(summary: String): RunOutcome {
    items += ChatItem.Notice(SpendCap.noticeText(capHit), kind = ChatItem.Notice.Kind.BUDGET)
    markDirty()
    return RunOutcome(RunOutcome.Kind.BUDGET, summary, verification)
}

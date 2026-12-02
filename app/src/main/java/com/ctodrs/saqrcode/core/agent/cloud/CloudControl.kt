package com.ctodrs.saqrcode.core.agent.cloud

import com.ctodrs.saqrcode.core.agent.AgentRole
import com.ctodrs.saqrcode.core.agent.AgentRoles
import com.ctodrs.saqrcode.core.agent.Tools

/**
 * SAQR AI phase 5 (v0.2.3) · who controls a cloud computer, one controller at a time.
 *
 * Each resource (one cloud computer, keyed by project) has at most one [Lease]. A lease carries an
 * ever-rising [Lease.epoch]: every grant, take-over, hand-over and revoke moves the epoch on, so a
 * lease from before — an old command still in flight, a run from before a disconnect, an expired
 * holder — can never act again ([valid] compares the epoch). Rules:
 *  - the user can always take control at once ([takeByUser]); an agent holding it is pre-empted and
 *    stops at its next safe point (its next cloud call is refused, a running command may be stopped);
 *  - an agent gets control only when its role may run cloud tools ([mayControl]: the classic loop and
 *    the Developer; read-only roles, the Designer and the Analyst never), and only when nobody else
 *    holds a live lease;
 *  - leases expire after their timeout unless renewed; renew, release and hand-over need a valid lease;
 *  - every take, renew, hand-over, release, pre-emption, expiry, revoke and refusal is logged.
 *
 * Pure Kotlin, thread-safe (synchronized), clock injected; unit-tested in SaqrAiPhase5Test.
 */
class CloudControl(
    private val clock: () -> Long = System::currentTimeMillis,
    val agentTtlMs: Long = 120_000,
    val userTtlMs: Long = 600_000,
    private val logCap: Int = 200,
) {
    enum class Kind { USER, AGENT }

    data class Lease(val resource: String, val holder: String, val kind: Kind, val role: String, val epoch: Long, val expiresAt: Long)

    enum class Deny { ROLE, USER_HAS_CONTROL, BUSY, STALE }

    sealed class Grant {
        data class Ok(val lease: Lease) : Grant()
        data class Denied(val reason: Deny, val holder: Lease? = null) : Grant()
    }

    data class Entry(val at: Long, val resource: String, val action: String, val who: String, val epoch: Long, val note: String = "")

    private class Slot { var lease: Lease? = null; var epoch = 0L }

    private val slots = HashMap<String, Slot>()
    private val entries = ArrayDeque<Entry>()

    private fun slot(r: String) = slots.getOrPut(r) { Slot() }

    private fun log(r: String, action: String, who: String, epoch: Long, note: String = "") {
        entries.addLast(Entry(clock(), r, action, who, epoch, note.take(120)))
        while (entries.size > logCap) entries.removeFirst()
    }

    /** The live lease on [resource], or null (an expired lease is dropped and logged here). */
    @Synchronized fun holder(resource: String): Lease? {
        val s = slot(resource)
        val l = s.lease ?: return null
        if (clock() >= l.expiresAt) {
            s.lease = null; s.epoch++
            log(resource, EXPIRED, l.holder, l.epoch)
            return null
        }
        return l
    }

    @Synchronized fun valid(lease: Lease): Boolean {
        val cur = holder(lease.resource) ?: return false
        return cur.epoch == lease.epoch && cur.holder == lease.holder && cur.kind == lease.kind
    }

    /** An agent asks for control (or keeps it: the same holder renews its own live lease). */
    @Synchronized fun acquireAgent(resource: String, who: String, role: AgentRole?): Grant {
        val roleId = role?.id ?: "saqr"
        if (!mayControl(role)) { log(resource, DENIED, who, slot(resource).epoch, "role $roleId"); return Grant.Denied(Deny.ROLE) }
        val cur = holder(resource)
        when {
            cur == null -> {}
            cur.kind == Kind.USER -> { log(resource, DENIED, who, cur.epoch, "user has control"); return Grant.Denied(Deny.USER_HAS_CONTROL, cur) }
            cur.holder != who -> { log(resource, DENIED, who, cur.epoch, "held by ${cur.holder}"); return Grant.Denied(Deny.BUSY, cur) }
            else -> {
                val l = cur.copy(role = roleId, expiresAt = clock() + agentTtlMs)
                slot(resource).lease = l
                return Grant.Ok(l)
            }
        }
        val s = slot(resource)
        s.epoch++
        val l = Lease(resource, who, Kind.AGENT, roleId, s.epoch, clock() + agentTtlMs)
        s.lease = l
        log(resource, ACQUIRED, who, l.epoch, roleId)
        return Grant.Ok(l)
    }

    /** The user takes control now, whoever holds it. */
    @Synchronized fun takeByUser(resource: String): Lease {
        val cur = holder(resource)
        if (cur?.kind == Kind.USER) return renewUnchecked(cur, userTtlMs)
        val s = slot(resource)
        if (cur != null) log(resource, PREEMPTED, cur.holder, cur.epoch, "user took control")
        s.epoch++
        val l = Lease(resource, USER, Kind.USER, USER, s.epoch, clock() + userTtlMs)
        s.lease = l
        log(resource, ACQUIRED, USER, l.epoch)
        return l
    }

    @Synchronized fun renew(lease: Lease): Grant {
        if (!valid(lease)) { log(lease.resource, DENIED, lease.holder, lease.epoch, "stale renew"); return Grant.Denied(Deny.STALE, holder(lease.resource)) }
        val l = renewUnchecked(lease, if (lease.kind == Kind.USER) userTtlMs else agentTtlMs)
        log(lease.resource, RENEWED, lease.holder, l.epoch)
        return Grant.Ok(l)
    }

    private fun renewUnchecked(l: Lease, ttl: Long): Lease = l.copy(expiresAt = clock() + ttl).also { slot(l.resource).lease = it }

    /** Gives control back; a stale lease releases nothing. */
    @Synchronized fun release(lease: Lease): Boolean {
        if (!valid(lease)) return false
        val s = slot(lease.resource)
        s.lease = null; s.epoch++
        log(lease.resource, RELEASED, lease.holder, lease.epoch)
        return true
    }

    /** Hands a valid lease to another holder (the user, or an agent whose role may control). */
    @Synchronized fun handOver(lease: Lease, to: String, kind: Kind, role: AgentRole? = null): Grant {
        if (!valid(lease)) return Grant.Denied(Deny.STALE, holder(lease.resource))
        if (kind == Kind.AGENT && !mayControl(role)) { log(lease.resource, DENIED, to, lease.epoch, "hand-over to role ${role?.id}"); return Grant.Denied(Deny.ROLE) }
        val s = slot(lease.resource)
        s.epoch++
        val l = Lease(lease.resource, to, kind, if (kind == Kind.USER) USER else role?.id ?: "saqr", s.epoch,
            clock() + if (kind == Kind.USER) userTtlMs else agentTtlMs)
        s.lease = l
        log(lease.resource, HANDED_OVER, lease.holder, l.epoch, "to $to")
        return Grant.Ok(l)
    }

    /** Cancels whatever lease is on [resource] (disconnect, machine closed, cancel): every old lease turns stale. */
    @Synchronized fun revoke(resource: String, why: String) {
        val s = slot(resource)
        val cur = s.lease
        s.lease = null; s.epoch++
        log(resource, REVOKED, cur?.holder ?: "-", s.epoch, why)
    }

    /** Logs an action that is not a lease move (a stopped command, a refused user command). */
    @Synchronized fun record(resource: String, action: String, who: String, note: String = "") = log(resource, action, who, slot(resource).epoch, note)

    @Synchronized fun history(resource: String? = null): List<Entry> = entries.filter { resource == null || it.resource == resource }

    companion object {
        const val USER = "user"
        const val ACQUIRED = "acquired"; const val RENEWED = "renewed"; const val RELEASED = "released"
        const val HANDED_OVER = "handed_over"; const val PREEMPTED = "preempted"; const val EXPIRED = "expired"
        const val REVOKED = "revoked"; const val DENIED = "denied"

        /** The classic loop (no role) and roles that hold cloud tools; never a read-only role, the Designer or the Analyst. */
        fun mayControl(role: AgentRole?): Boolean =
            role == null || (!role.readOnly && Tools.CLOUD.any { AgentRoles.allows(role, it) })

        /** The refusal an agent's model gets. */
        fun refusal(d: Grant.Denied): String = when (d.reason) {
            Deny.ROLE -> "Error: your role may not control the cloud computer. Report what should run there and which role should do it."
            Deny.USER_HAS_CONTROL -> "Error: the user has taken control of the cloud computer. Do not use cloud tools until they hand it back; continue on the phone or report where you stopped."
            Deny.BUSY -> "Error: another agent is using the cloud computer right now. Wait for it to finish or continue on the phone."
            Deny.STALE -> "Error: your control of the cloud computer has ended. Ask for it again with a new cloud call."
        }
    }
}
